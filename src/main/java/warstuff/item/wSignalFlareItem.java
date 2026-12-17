package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.entity.EntitySignalFlare;
import warstuff.registry.WTriggers;

/**
 * Сигнальная ракета (2.14): ПКМ запускает вверх {@link EntitySignalFlare}. На зените ракета
 * вспыхивает, освещает место (временный блок света) и вызывает сброс припасов - сверху
 * медленно опускается ящик с лутом ({@link warstuff.entity.EntitySupplyDrop}). Событие
 * достижения "signal_flare" шлётся при запуске; открытие ящика даёт "airdrop_opened".
 */
public class wSignalFlareItem extends Item {
    public static final String INFO_KEY = "tooltip.warstuff.signal_flare";
    public static final String USE_KEY = "tooltip.warstuff.signal_flare_use";
    /** Задержка повторного запуска в тиках. */
    public static final int COOLDOWN_TICKS = 20;

    public wSignalFlareItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            EntitySignalFlare flare = new EntitySignalFlare(level, player);
            level.addFreshEntity(flare);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.0F);
            WTriggers.fire(player, "signal_flare");
            stack.shrink(1);
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat(INFO_KEY));
        tooltip.add(WTooltip.hint(USE_KEY));
    }
}
