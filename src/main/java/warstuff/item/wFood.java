package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.registry.WTriggers;

/**
 * Еда с тултипом характеристик (MRE). Показывает, сколько голода и насыщения даёт,
 * потому что ваниль эти числа в тултипе не выводит.
 */
public class wFood extends Item {
    private final int nutrition;
    private final float saturation;

    public wFood(Properties properties, int nutrition, float saturation) {
        super(properties.food(new FoodProperties.Builder()
                .nutrition(nutrition)
                .saturationModifier(saturation)
                .build()));
        this.nutrition = nutrition;
        this.saturation = saturation;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (entity instanceof ServerPlayer player) {
            WTriggers.fire(player, "ate_mre");
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.stat("tooltip.warstuff.hunger", WTooltip.num(this.nutrition)));
        tooltip.add(WTooltip.stat("tooltip.warstuff.saturation", WTooltip.num(this.saturation)));
        tooltip.add(WTooltip.hint("tooltip.warstuff.eat"));
    }
}
