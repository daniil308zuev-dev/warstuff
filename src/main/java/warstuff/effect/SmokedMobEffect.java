package warstuff.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import warstuff.WarStuff;

/**
 * Свой эффект мода - «В дыму».
 *
 * <p>Накладывается дымовой гранатой, пока сущность стоит в облаке. Слегка замедляет
 * (потому что в дыму плохо видно дорогу) и показывает иконку клуба дыма в HUD.
 * Не наносит урона: граната тактическая.</p>
 */
public class SmokedMobEffect extends MobEffect {
    /** Серый цвет иконки. */
    public static final int COLOR = 0x9AA0A6;

    public SmokedMobEffect() {
        super(MobEffectCategory.NEUTRAL, COLOR, ParticleTypes.WHITE_SMOKE);
        // -5% от скорости. ADD_VALUE здесь отнимал бы половину: базовая скорость игрока всего 0.1.
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED,
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "smoked_slow"),
                -0.05D, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return false;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        return true;
    }
}
