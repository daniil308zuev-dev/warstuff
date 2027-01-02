package warstuff.entity;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import warstuff.network.FlashPayload;
import warstuff.network.ShakePayload;
import warstuff.registry.WEffects;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;
import warstuff.registry.WParticles;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;
import warstuff.item.wGasMaskItem;

/**
 * Флешбанг (светошумовая граната) - новинка 2.1, в 1.7.10 такого предмета не было.
 *
 * <p>Летит и тикает как обычная граната (фитиль 50 тиков), но вместо взрыва даёт световую
 * вспышку: ослепляет, мутит и оглушает всех живых в радиусе {@link #RADIUS}. Урона и
 * разрушений нет.</p>
 *
 * <p>Визуально и по эффектам это не копия дымовой гранаты: мгновенная вспышка (частица
 * FLASH, своё расходящееся световое кольцо и звезда, сноп белых искр), белая засветка
 * экрана у игроков в радиусе, короткая слепота, тошнота и собственный эффект
 * {@code warstuff:flashed} («Оглушение», удары слабее), тогда как дым - долгое облако,
 * слепота и {@code warstuff:smoked} (замедление).</p>
 */
public class EntityFlashbang extends wFuseProjectile {
    /** Радиус вспышки в блоках. */
    public static final double RADIUS = 7.0;
    /** Максимальная слепота в центре (60 тиков = 3 с); основную роль играет экранная вспышка. */
    public static final int BLIND_TICKS = 60;
    /** Максимальная тошнота в центре (120 тиков = 6 с). */
    public static final int NAUSEA_TICKS = 120;
    /** Максимальное оглушение в центре (180 тиков = 9 с): -20% урона от ударов. */
    public static final int STUN_TICKS = 180;
    /** Сколько моб в центре стоит без движения и атак (60 тиков = 3 с). */
    public static final int MOB_FREEZE_TICKS = 60;
    /** Доля длительности эффекта на краю радиуса. */
    private static final double MIN_FACTOR = 0.35;

    public EntityFlashbang(EntityType<? extends EntityFlashbang> type, Level level) {
        super(type, level);
    }

    public EntityFlashbang(Level level, Player thrower, ThrowStats stats) {
        super(WEntities.FLASHBANG.get(), level, thrower, stats.blastRadius(), stats.fuseTicks());
    }

    @Override
    protected Item getDefaultItem() {
        return WItems.FLASHBANG.get();
    }

    @Override
    protected void onFuseEnd() {
        if (this.level() instanceof ServerLevel serverLevel) {
            if (this.getOwner() instanceof ServerPlayer player) {
                WTriggers.fire(player, "flashbang");
            }
            this.detonate(serverLevel);
        }
        this.discard();
    }

    private void detonate(ServerLevel level) {
        Vec3 center = this.position();

        // Свет, а не дым: большая ванильная вспышка FLASH, своё кольцо, звезда и сноп искр.
        level.sendParticles(ParticleTypes.FLASH, center.x, center.y + 0.3, center.z, 2, 0.12, 0.12, 0.12, 0.0);
        level.sendParticles(WParticles.FLASH_RING.get(), center.x, center.y + 0.25, center.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(WParticles.FLASH_STAR.get(), center.x, center.y + 0.3, center.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y + 0.3, center.z, 36, 0.25, 0.25, 0.25, 0.85);
        level.sendParticles(ParticleTypes.FIREWORK, center.x, center.y + 0.3, center.z, 20, 0.25, 0.25, 0.25, 0.6);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y + 0.3, center.z, 16, 0.25, 0.25, 0.25, 0.5);
        level.playSound(null, center.x, center.y, center.z, WSounds.FLASHBANG_BANG.get(),
                SoundSource.PLAYERS, 1.4F, 1.0F);

        ShakePayload.send(level, center, RADIUS + 4, 0.35F);

        // Экранная засветка игрокам в радиусе: ближе и «в лицо» - сильнее.
        for (ServerPlayer player : level.players()) {
            double distance = player.position().distanceTo(center);
            if (distance > RADIUS || !Cover.clear(this, player.getEyePosition())) {
                continue;
            }
            float factor = (float) (1.0 - distance / RADIUS);
            Vec3 toFlash = center.subtract(player.getEyePosition());
            if (toFlash.lengthSqr() > 1.0E-6) {
                toFlash = toFlash.normalize();
            }
            float look = player.getViewVector(1.0F).dot(toFlash) > 0.15 ? 1.0F : 0.55F;
            float flashStrength = Math.max(0.25F, factor * look);
            if (wGasMaskItem.isWornBy(player)) {
                flashStrength *= wGasMaskItem.FLASH_SCREEN_FACTOR;
            }
            PacketDistributor.sendToPlayer(player, new FlashPayload(flashStrength));
        }

        // Короткая слепота + тошнота + своё «Оглушение»: в отличие от дымовой гранаты
        // (долгая слепота и замедление), здесь основной след - контузия.
        AABB box = new AABB(center.x - RADIUS, center.y - RADIUS, center.z - RADIUS,
                center.x + RADIUS, center.y + RADIUS, center.z + RADIUS);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box)) {
            double distance = victim.position().distanceTo(center);
            if (distance > RADIUS || !Cover.clear(this, victim.getEyePosition())) {
                continue;
            }
            float factor = (float) (1.0 - distance / RADIUS);
            float strength = (float) MIN_FACTOR + (1.0F - (float) MIN_FACTOR) * factor;
            int blind = Math.max(20, Math.round(BLIND_TICKS * strength));
            int nausea = Math.max(20, Math.round(NAUSEA_TICKS * strength));
            int stun = Math.max(20, Math.round(STUN_TICKS * strength));
            if (wGasMaskItem.isWornBy(victim)) {
                // Противогаз: без слепоты, тошнота и оглушение втрое короче.
                blind = 0;
                nausea = Math.max(10, Math.round(nausea * wGasMaskItem.FLASH_DURATION_FACTOR));
                stun = Math.max(10, Math.round(stun * wGasMaskItem.FLASH_DURATION_FACTOR));
            }
            if (blind > 0) {
                victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blind, 0, false, false, true));
            }
            victim.addEffect(new MobEffectInstance(MobEffects.CONFUSION, nausea, 0, false, false, true));
            victim.addEffect(new MobEffectInstance((Holder<MobEffect>) WEffects.FLASHED, stun, 0, false, false, true));
            if (victim instanceof Mob mob) {
                float shield = wGasMaskItem.isWornBy(mob) ? wGasMaskItem.FLASH_DURATION_FACTOR : 1;
                MobSenses.stun(mob, Math.round(MOB_FREEZE_TICKS * strength * shield));
            }
        }
    }
}
