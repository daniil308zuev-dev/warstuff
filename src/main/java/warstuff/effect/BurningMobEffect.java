package warstuff.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Свой эффект мода - «Горение».
 *
 * <p>Раз в секунду наносит огненный урон, растущий со ступенью эффекта, и поддерживает
 * остаточное горение на сущности. В отличие от ванильного поджога эффект виден в HUD,
 * складывается по ступеням и не снимается водой мгновенно.</p>
 */
public class BurningMobEffect extends MobEffect {
    /** Оранжевый цвет иконки в HUD. */
    public static final int COLOR = 0xFF6A00;

    private static final int EXTRA_FIRE_TICKS = 60;

    public BurningMobEffect() {
        // Третьим аргументом задаём частицу эффекта: на горящей сущности видно пламя.
        super(MobEffectCategory.HARMFUL, COLOR, ParticleTypes.SMALL_FLAME);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        // раз в секунду, как ванильное горение
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        entity.hurt(entity.damageSources().onFire(), 1.0F + amplifier);
        entity.setRemainingFireTicks(Math.max(entity.getRemainingFireTicks(), EXTRA_FIRE_TICKS));
        return true;
    }
}
