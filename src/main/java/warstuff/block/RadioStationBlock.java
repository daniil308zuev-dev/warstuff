package warstuff.block;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import warstuff.item.ReconIntel;
import warstuff.item.ReconNotes;
import warstuff.registry.WItems;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;
import warstuff.worldgen.BunkerLocator;
import warstuff.worldgen.ReconSites;

/** Ремонт общий для вышки. Полученные сигналы принадлежат конкретной карте. */
public final class RadioStationBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);

    public RadioStationBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STAGE);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (sp.isSpectator()) return InteractionResult.PASS;
        int stage = state.getValue(STAGE);
        if (stage < 2) {
            var part = stage == 0 ? Items.COPPER_INGOT : Items.REDSTONE;
            int count = stage == 0 ? 2 : 1;
            ItemStack stack = sp.getMainHandItem();
            if (!stack.is(part) || stack.getCount() < count) stack = sp.getOffhandItem();
            if (!stack.is(part) || stack.getCount() < count) return tell(sp, stage == 0 ? "copper" : "redstone");
            if (server.setBlockAndUpdate(pos, state.setValue(STAGE, stage + 1))) {
                stack.consume(count, sp);
                server.playSound(null, pos, stage == 0 ? SoundEvents.COPPER_PLACE : SoundEvents.LEVER_CLICK,
                        SoundSource.BLOCKS, .8F, 1F);
                return tell(sp, stage == 0 ? "wired" : "online");
            }
            return InteractionResult.FAIL;
        }
        if (!sp.getMainHandItem().is(WItems.FIELD_RADIO.get()) && !sp.getOffhandItem().is(WItems.FIELD_RADIO.get())) {
            return tell(sp, "radio");
        }
        var map = ReconNotes.find(sp);
        if (map.isEmpty()) return tell(sp, "map");
        if (ReconIntel.received(map, pos)) return tell(sp, "received");
        var lead = ReconSites.intercept(sp, map, pos);
        if (lead == null) {
            sp.playNotifySound(WSounds.RADIO_STATIC.get(), SoundSource.BLOCKS, .55F, 1F);
            return tell(sp, "silent");
        }
        WTriggers.fire(sp, "recon_intercept");
        sp.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, .65F, 1.2F);
        // Указываем только район с карты, даже если цель за краем листа.
        var label = Component.translatable("gui.warstuff.map." + lead.kind().name().toLowerCase(Locale.ROOT));
        var center = new BlockPos(lead.x(), pos.getY(), lead.z());
        double distance = Math.hypot(center.getX() - pos.getX(), center.getZ() - pos.getZ());
        if (distance < 50) return tell(sp, "nearby", label);
        var direction = Component.translatable("command.warstuff.bunker.dir." + BunkerLocator.directionKey(pos, center));
        return tell(sp, "found", label, direction, 50 * Math.round(distance / 50));
    }

    private static InteractionResult tell(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("message.warstuff.station." + key, args), true);
        return InteractionResult.CONSUME;
    }
}
