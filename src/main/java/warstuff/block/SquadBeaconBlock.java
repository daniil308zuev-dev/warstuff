package warstuff.block;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import warstuff.coop.SquadRadioState;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WItems;
import warstuff.registry.WTriggers;

/**
 * Переносной радиомаячок отряда (4.3.0):
 * при установке автоматически привязывается к активному радиоканалу игрока и
 * передаёт живой ориентир отряду. Shift + ПКМ быстро складывает маячок обратно в рюкзак.
 */
public final class SquadBeaconBlock extends BaseEntityBlock {
    public static final MapCodec<SquadBeaconBlock> CODEC = simpleCodec(SquadBeaconBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);

    public SquadBeaconBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ACTIVE, true));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(ACTIVE, true);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof SquadBeaconBlockEntity beacon) {
            int ch = SquadRadioState.get(server).channelOf(sp.getUUID());
            beacon.bind(server, ch, sp.getUUID(), sp.getGameProfile().getName());
            if (ch > 0) {
                WTriggers.fire(sp, "coop_beacon");
                sp.displayClientMessage(Component.translatable("message.warstuff.beacon.placed",
                        SquadRadioState.fmtCh(ch)).withStyle(ChatFormatting.AQUA), true);
            } else {
                sp.displayClientMessage(Component.translatable("message.warstuff.beacon.placed_local")
                        .withStyle(ChatFormatting.YELLOW), true);
            }
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SquadBeaconBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? createTickerHelper(type, WBlockEntities.SQUAD_BEACON.get(), SquadBeaconBlockEntity::tickClient)
                : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (sp.isShiftKeyDown()) {
            SquadRadioState.get(server).removeBeacon(server, pos);
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            if (!sp.getAbilities().instabuild) {
                ItemStack stack = new ItemStack(WItems.SQUAD_BEACON.get());
                if (!sp.addItem(stack)) sp.drop(stack, false);
            }
            server.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 1.3F);
            sp.displayClientMessage(Component.translatable("message.warstuff.beacon.packed")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        boolean next = !state.getValue(ACTIVE);
        server.setBlock(pos, state.setValue(ACTIVE, next), Block.UPDATE_ALL);
        if (server.getBlockEntity(pos) instanceof SquadBeaconBlockEntity beacon) {
            if (next) {
                int ch = SquadRadioState.get(server).channelOf(sp.getUUID());
                if (ch > 0) {
                    beacon.bind(server, ch, sp.getUUID(), sp.getGameProfile().getName());
                    WTriggers.fire(sp, "coop_beacon");
                    sp.displayClientMessage(Component.translatable("message.warstuff.beacon.on",
                            SquadRadioState.fmtCh(ch)).withStyle(ChatFormatting.AQUA), true);
                } else {
                    beacon.reactivate(server);
                    sp.displayClientMessage(Component.translatable("message.warstuff.beacon.placed_local")
                            .withStyle(ChatFormatting.YELLOW), true);
                }
            } else {
                SquadRadioState.get(server).removeBeacon(server, pos);
                sp.displayClientMessage(Component.translatable("message.warstuff.beacon.off")
                        .withStyle(ChatFormatting.GRAY), true);
            }
        }
        server.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.65F, next ? 1.35F : 0.85F);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level instanceof ServerLevel server) {
                SquadRadioState.get(server).removeBeacon(server, pos);
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
        }
    }
}
