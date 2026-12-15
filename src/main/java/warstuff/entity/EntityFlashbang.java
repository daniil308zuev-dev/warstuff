package warstuff.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;
import warstuff.registry.WSounds;

/**
 * Флешбанг (светошумовая граната) - новинка 2.1, в 1.7.10 такого предмета не было.
 *
 * <p>Летит и тикает как обычная граната (фитиль 50 тиков), но вместо взрыва даёт вспышку:
 * ослепляет и мутит (тошнота) всех живых в радиусе {@link #RADIUS}. Урона и разрушений нет.
 * Сила эффекта падает с расстоянием: в центре - полные {@link #BLIND_TICKS} и
 * {@link #NAUSEA_TICKS}, у края радиуса - {@link #MIN_FACTOR} от них.</p>
 */
public class EntityFlashbang extends wFuseProjectile {
    /** Радиус вспышки в блоках. */
    public static final double RADIUS = 7.0;
    /** Максимальная слепота в центре (140 тиков = 7 с). */
    public static final int BLIND_TICKS = 140;
    /** Максимальная тошнота в центре (200 тиков = 10 с). */
    public static final int NAUSEA_TICKS = 200;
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
            this.detonate(serverLevel);
        }
        this.discard();
    }

    private void detonate(ServerLevel level) {
        Vec3 center = this.position();

        // Вспышка, белый дым и хлопок. Взрыва нет: блоки и здоровье не страдают.
        level.sendParticles(ParticleTypes.FLASH, center.x, center.y + 0.25, center.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.1, center.z,
                1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.WHITE_SMOKE, center.x, center.y + 0.25, center.z,
                24, 0.8, 0.5, 0.8, 0.02);
        level.playSound(null, center.x, center.y, center.z, WSounds.FLASHBANG_BANG.get(),
                SoundSource.PLAYERS, 1.4F, 1.0F);

        AABB box = new AABB(center.x - RADIUS, center.y - RADIUS, center.z - RADIUS,
                center.x + RADIUS, center.y + RADIUS, center.z + RADIUS);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box)) {
            double distance = victim.position().distanceTo(center);
            if (distance > RADIUS) {
                continue;
            }
            float factor = (float) (1.0 - distance / RADIUS);
            float strength = (float) MIN_FACTOR + (1.0F - (float) MIN_FACTOR) * factor;
            int blind = Math.max(20, Math.round(BLIND_TICKS * strength));
            int nausea = Math.max(20, Math.round(NAUSEA_TICKS * strength));
            // Без частиц и иконки: слепота и тошнота видны на экране и так, как в 1.7.10.
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blind, 0, false, false, true));
            victim.addEffect(new MobEffectInstance(MobEffects.CONFUSION, nausea, 0, false, false, true));
        }
    }
}
