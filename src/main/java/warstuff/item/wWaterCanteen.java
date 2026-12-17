package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import warstuff.registry.WItems;
import warstuff.registry.WTriggers;

/**
 * Полная фляга 1.7.10: 32 тика питья, снимает все эффекты и превращается в пустую флягу.
 *
 * <p>{@code curePotionEffects} оригинала снимал эффекты независимо от знака, как молоко, — здесь
 * это {@link Player#removeAllEffects()}.</p>
 */
public class wWaterCanteen extends Item {
    public wWaterCanteen(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof Player player) {
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }

            player.removeAllEffects();
            if (player instanceof ServerPlayer serverPlayer) {
                WTriggers.fire(serverPlayer, "drank_canteen");
            }
        }

        return stack.isEmpty() ? new ItemStack(WItems.WATER_CANTEEN_EMPTY.get()) : stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.stat("tooltip.warstuff.cures"));
        tooltip.add(WTooltip.hint("tooltip.warstuff.drink"));
    }
}
