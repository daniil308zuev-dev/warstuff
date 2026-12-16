package warstuff.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import warstuff.WarStuff;

/**
 * Свой эффект мода - «Оглушение» (после флешбанга).
 *
 * <p>Контузия от вспышки: пока звенит в ушах, удары слабее на 20%. Это сознательно не
 * слепота и не замедление - слепота с замедлением есть у дымовой гранаты
 * ({@code warstuff:smoked}), поэтому эффекты флешбанга и дыма не дублируют друг друга.</p>
 */
public class FlashedMobEffect extends MobEffect {
    /** Тёплый жёлто-белый цвет иконки. */
    public static final int COLOR = 0xFFF0B0;

    public FlashedMobEffect() {
        super(MobEffectCategory.HARMFUL, COLOR, ParticleTypes.ELECTRIC_SPARK);
        // -20% урона от ударов: оглушённый боец бьёт слабее.
        this.addAttributeModifier(Attributes.ATTACK_DAMAGE,
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "flashed_attack"),
                -0.20D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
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
