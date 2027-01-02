package warstuff.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.registry.WItems;

/**
 * Сменный угольный фильтр для противогаза (4.1.0).
 * ПКМ заменяет фильтр на надетом противогазе или противогазе во второй руке.
 */
public final class GasFilterItem extends Item {
    public static final String TOOLTIP_KEY = "tooltip.warstuff.gas_filter";

    public GasFilterItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack filter = player.getItemInHand(hand);
        ItemStack mask = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!mask.is(WItems.GAS_MASK.get())) {
            InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            mask = player.getItemInHand(other);
        }
        if (!mask.is(WItems.GAS_MASK.get())) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.warstuff.gasmask.no_mask")
                        .withStyle(ChatFormatting.YELLOW), true);
            }
            return InteractionResultHolder.pass(filter);
        }
        if (!level.isClientSide) {
            wGasMaskItem.replaceFilter(player, mask, filter);
        }
        return InteractionResultHolder.sidedSuccess(filter, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.hint(TOOLTIP_KEY));
    }
}
