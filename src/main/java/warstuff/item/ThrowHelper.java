package warstuff.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Один запуск при отпускании кнопки или завершении короткого замаха. */
public final class ThrowHelper {
    public static final int TICKS = 5;

    private ThrowHelper() {}

    static InteractionResultHolder<ItemStack> beginUse(Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    static ItemStack finish(Level level, LivingEntity user, ItemStack stack, Launcher launcher) {
        if (!level.isClientSide && user instanceof Player player && !stack.isEmpty()
                && player.isUsingItem() && player.getUseItem() == stack
                && player.getItemInHand(player.getUsedItemHand()) == stack) {
            launcher.launch(level, player, stack);
            player.swing(player.getUsedItemHand(), true);
        }
        return stack;
    }

    @FunctionalInterface
    interface Launcher {
        void launch(Level level, Player player, ItemStack stack);
    }
}
