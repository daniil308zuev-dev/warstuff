package warstuff.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import warstuff.registry.WEffects;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;
import warstuff.registry.WParticles;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;
import warstuff.item.wGasMaskItem;

/**
 * Дымовая граната (новинка 2.1): не взрывается, а после фитиля выпускает облако дыма.
 *
 * <p>Снаряд остаётся лежать на земле якорем облака и дымит {@value #SMOKE_TICKS} тиков
 * (12 секунд). Внутри радиуса {@value #RADIUS} блоков живые получают слепоту и собственный
 * эффект {@code warstuff:smoked} (чуть медленнее двигаются, иконка в HUD). Урона нет -
 * граната тактическая.</p>
 */
public class EntitySmokeGrenade extends wFuseProjectile {
    /** Сколько тиков держится облако (240 = 12 с). */
    public static final int SMOKE_TICKS = 240;
    /** Радиус зоны задымления. */
    public static final double RADIUS = 5.5;
    private static final int EFFECT_REFRESH = 10;

    private int smokeTicks;
    private int smokeAge;

    public EntitySmokeGrenade(EntityType<? extends EntitySmokeGrenade> type, Level level) {
        super(type, level);
    }

    public EntitySmokeGrenade(Level level, Player thrower, ThrowStats stats) {
        super(WEntities.SMOKE_GRENADE.get(), level, thrower, 0.0F, stats.fuseTicks());
    }

    @Override
    protected Item getDefaultItem() {
        return WItems.SMOKE_GRENADE.get();
    }

    /** Дымит ли снаряд прямо сейчас (используется в аудите). */
    public boolean isSmoking() {
        return this.smokeTicks > 0;
    }

    @Override
    protected void onFuseEnd() {
        // Вместо взрыва начинаем дымить на месте.
        this.smokeTicks = SMOKE_TICKS;
        this.smokeAge = 0;
        this.setDeltaMovement(Vec3.ZERO);
        if (!this.level().isClientSide) {
            if (this.getOwner() instanceof ServerPlayer player) {
                WTriggers.fire(player, "smoke_grenade");
            }
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    WSounds.SMOKE_HISS.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
        }
    }

    @Override
    public void tick() {
        if (this.smokeTicks > 0) {
            this.tickSmoke();
            return;
        }

        super.tick();
    }

    private void tickSmoke() {
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        if (this.level() instanceof ServerLevel serverLevel) {
            emitSmoke(serverLevel);
            if (this.smokeAge % EFFECT_REFRESH == 0) {
                applySmoke(serverLevel);
            }
        }

        this.smokeAge++;
        if (--this.smokeTicks <= 0) {
            this.discard();
        }
    }

    /** Плотное облако: своя частица дыма плюс ванильный белый дым для объёма. */
    private void emitSmoke(ServerLevel level) {
        // Облако стало шире (радиус 5.5), поэтому частиц больше, чтобы оно не стало редким.
        double spread = RADIUS * 0.50;
        level.sendParticles(WParticles.SMOKE.get(),
                this.getX(), this.getY() + 0.5, this.getZ(),
                12, spread, 0.85, spread, 0.010);
        level.sendParticles(ParticleTypes.WHITE_SMOKE,
                this.getX(), this.getY() + 0.4, this.getZ(),
                5, spread * 0.85, 0.65, spread * 0.85, 0.006);
        if (this.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    this.getX(), this.getY() + 0.3, this.getZ(),
                    1, spread * 0.5, 0.25, spread * 0.5, 0.003);
        }
    }

    /** Слепота и собственный эффект «в дыму» всем живым в облаке. */
    private void applySmoke(ServerLevel level) {
        AABB box = new AABB(
                this.getX() - RADIUS, this.getY() - 2.0, this.getZ() - RADIUS,
                this.getX() + RADIUS, this.getY() + 2.5, this.getZ() + RADIUS);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (wGasMaskItem.isWornBy(entity)) {
                continue;
            }
            entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, true));
            entity.addEffect(new MobEffectInstance((Holder<MobEffect>) WEffects.SMOKED, 80, 0, false, false, true));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Smoke", this.smokeTicks);
        tag.putInt("SmokeAge", this.smokeAge);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.smokeTicks = tag.getInt("Smoke");
        this.smokeAge = tag.getInt("SmokeAge");
    }
}
