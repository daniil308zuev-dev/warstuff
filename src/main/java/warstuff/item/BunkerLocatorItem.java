package warstuff.item;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.worldgen.BunkerLocator;

/**
 * «Детектор бункеров» (2.7): креативный предмет для поиска ближайшего замаскированного
 * бункера. ПКМ - найти и показать координаты/направление/расстояние; Shift+ПКМ - найти и
 * перенестись к бункеру. Не крафтится, лежит только во вкладке WarStuff.
 */
public class BunkerLocatorItem extends Item {
    private static final int COOLDOWN_TICKS = 40;

    public BunkerLocatorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (!player.isCreative()) {
            player.displayClientMessage(Component.translatable("command.warstuff.bunker.only_creative"), true);
            return InteractionResultHolder.consume(stack);
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);

        BlockPos center = player.blockPosition();
        boolean teleport = player.isSecondaryUseActive();
        BunkerLocator.Search search = BunkerLocator.findNearest(server, center, BunkerLocator.DEFAULT_RADIUS_CHUNKS);
        if (search.found() == null) {
            player.displayClientMessage(Component.translatable("command.warstuff.bunker.not_found",
                    BunkerLocator.DEFAULT_RADIUS_CHUNKS * 16, search.scannedChunks()), false);
            return InteractionResultHolder.consume(stack);
        }

        BunkerLocator.Result result = search.found();
        BlockPos origin = result.origin();
        if (teleport && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.teleportTo(server, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5,
                    serverPlayer.getYRot(), serverPlayer.getXRot());
            player.displayClientMessage(Component.translatable("command.warstuff.bunker.tp",
                    origin.getX() + ", " + origin.getY() + ", " + origin.getZ()), false);
        } else {
            player.displayClientMessage(BunkerLocator.describe(result, center), false);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.hint("tooltip.warstuff.locator_find", BunkerLocator.DEFAULT_RADIUS_CHUNKS * 16));
        tooltip.add(WTooltip.hint("tooltip.warstuff.locator_tp"));
    }
}
