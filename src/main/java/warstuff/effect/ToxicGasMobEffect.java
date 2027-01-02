package warstuff.effect;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import warstuff.WarStuff;
import warstuff.item.AntidoteItem;

/**
 * Токсичный газ химической лаборатории (4.1.0).
 *
 * <p>Наносит периодический химический урон (обходит обычную броню) и слегка замедляет.
 * Нейтрализуется антидотом, а полностью предотвращается связкой «Противогаз с фильтром +
 * Защитный костюм».</p>
 */
public class ToxicGasMobEffect extends MobEffect {
    public static final int COLOR = 0x78C832;

    public ToxicGasMobEffect() {
        super(MobEffectCategory.HARMFUL, COLOR);
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED,
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "toxic_gas_slow"),
                -0.12D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        int interval = amplifier > 0 ? 20 : 40;
        return duration % interval == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide && entity.isAlive() && !AntidoteItem.isImmune(entity)) {
            entity.hurt(entity.damageSources().magic(), amplifier > 0 ? 1.5F : 1.0F);
        }
        return true;
    }
}
