package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import warstuff.item.ConvoyLog;
import warstuff.worldgen.ConvoyHistory;

public final class ConvoyCache extends Block implements EntityBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public ConvoyCache(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(OPEN); }
    @Override public ConvoyCacheEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConvoyCacheEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSpectator()) return InteractionResult.FAIL;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof ConvoyCacheEntity box) {
            if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                sp.displayClientMessage(Component.translatable("convoy.warstuff.covered"), true);
                return InteractionResult.FAIL;
            }
            if (sp.openMenu(box).isEmpty()) return InteractionResult.FAIL;
            if (!state.getValue(OPEN)) level.setBlockAndUpdate(pos, state.setValue(OPEN, true));
            if (box.route() != null) {
                ConvoyLog.record(sp, box.route(), pos);
                warstuff.registry.WTriggers.fire(sp, "convoy_found");
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof ConvoyCacheEntity box) {
            if (box.route() != null) ConvoyHistory.get(server).remove(box.route().wheel().asLong());
            Containers.dropContents(level, pos, box);
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
