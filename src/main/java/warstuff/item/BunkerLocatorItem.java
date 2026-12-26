package warstuff.item;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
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

/** В выживании указывает на сектор. Поиск с телепортацией доступен только в творческом режиме. */
public class BunkerLocatorItem extends Item {
    private static final String POSITION = "warstuff:bunker";
    private static final String DIMENSION = "warstuff:dimension";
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
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);

        BlockPos center = player.blockPosition();
        if (!player.isCreative()) {
            var target = warstuff.worldgen.ReconSites.nearest(server, ReconNotes.Kind.BUNKER, center,
                    BunkerLocator.DEFAULT_RADIUS_CHUNKS * 16);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                if (target == null) {
                    tag.remove(POSITION);
                    tag.remove(DIMENSION);
                } else {
                    tag.putLong(POSITION, BlockPos.asLong(ReconIntel.center(target.getX()), 0, ReconIntel.center(target.getZ())));
                    tag.putString(DIMENSION, level.dimension().location().toString());
                }
            });
            if (target != null && player instanceof ServerPlayer sp) {
                warstuff.worldgen.ReconSites.hint(sp, ReconNotes.find(player), ReconNotes.Kind.BUNKER, target);
            }
            player.displayClientMessage(Component.translatable(target == null
                    ? "message.warstuff.map.no_bunker" : "message.warstuff.map.bunker"), true);
            return InteractionResultHolder.consume(stack);
        }
        boolean teleport = player.isSecondaryUseActive();
        BunkerLocator.Search search = BunkerLocator.findNearest(server, center, BunkerLocator.DEFAULT_RADIUS_CHUNKS);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (search.found() == null) {
                tag.remove(POSITION);
                tag.remove(DIMENSION);
            } else {
                tag.putLong(POSITION, search.found().origin().asLong());
                tag.putString(DIMENSION, level.dimension().location().toString());
            }
        });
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

    @javax.annotation.Nullable
    public static BlockPos lastTarget(ItemStack stack, Level level) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(POSITION) && level.dimension().location().toString().equals(tag.getString(DIMENSION))
                ? BlockPos.of(tag.getLong(POSITION)) : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.hint("tooltip.warstuff.locator_find", BunkerLocator.DEFAULT_RADIUS_CHUNKS * 16));
        tooltip.add(WTooltip.hint("tooltip.warstuff.locator_tp"));
    }
}
