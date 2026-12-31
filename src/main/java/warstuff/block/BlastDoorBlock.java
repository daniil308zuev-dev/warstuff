package warstuff.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Двухблочная бронированная гермодверь подземного комплекса.
 *
 * <p>{@link #FACING} направлен наружу (в коридор). При отключённом питании дверь
 * заперта со стороны коридора, но изнутри помещения всегда срабатывает аварийная
 * механическая разблокировка, чтобы игрок не оказался в ловушке.</p>
 */
public final class BlastDoorBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final IntegerProperty SECTION = IntegerProperty.create("section", 3, 4);

    private static final VoxelShape CLOSED_NS = Block.box(0, 0, 4, 16, 16, 12);
    private static final VoxelShape CLOSED_EW = Block.box(4, 0, 0, 12, 16, 16);
    private static final VoxelShape OPEN_FRAME_NS = Shapes.or(
            Block.box(0, 0, 4, 2, 16, 12), Block.box(14, 0, 4, 16, 16, 12));
    private static final VoxelShape OPEN_FRAME_EW = Shapes.or(
            Block.box(4, 0, 0, 12, 16, 2), Block.box(4, 0, 14, 12, 16, 16));

    public BlastDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(OPEN, false)
                .setValue(POWERED, false)
                .setValue(SECTION, 3));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, OPEN, POWERED, SECTION);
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
        Direction dir = state.getValue(FACING);
        boolean ew = dir == Direction.EAST || dir == Direction.WEST;
        if (state.getValue(OPEN)) {
            return ew ? OPEN_FRAME_EW : OPEN_FRAME_NS;
        }
        return ew ? CLOSED_EW : CLOSED_NS;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(OPEN)) {
            return Shapes.empty();
        }
        return getShape(state, level, pos, context);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!player.isCreative() && !state.getValue(POWERED) && !state.getValue(OPEN)) {
            return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    /** Переключить питание и автоматическое открытие/закрытие обеих половин гермодвери. */
    public static void setPowered(ServerLevel level, BlockPos anyHalf, boolean powered) {
        BlockState state = level.getBlockState(anyHalf);
        if (!(state.getBlock() instanceof BlastDoorBlock)) return;
        BlockPos lowerPos = state.getValue(HALF) == DoubleBlockHalf.LOWER ? anyHalf : anyHalf.below();
        BlockPos upperPos = lowerPos.above();
        BlockState lower = level.getBlockState(lowerPos);
        BlockState upper = level.getBlockState(upperPos);
        boolean changed = false;
        if (lower.getBlock() instanceof BlastDoorBlock) {
            BlockState next = lower.setValue(POWERED, powered).setValue(OPEN, powered);
            if (!next.equals(lower)) {
                level.setBlock(lowerPos, next, Block.UPDATE_ALL);
                changed = true;
            }
        }
        if (upper.getBlock() instanceof BlastDoorBlock) {
            BlockState next = upper.setValue(POWERED, powered).setValue(OPEN, powered);
            if (!next.equals(upper)) {
                level.setBlock(upperPos, next, Block.UPDATE_ALL);
                changed = true;
            }
        }
        if (changed) {
            level.playSound(null, lowerPos,
                    powered ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT,
                    SoundSource.BLOCKS, 0.9F, powered ? 0.75F : 0.65F);
            level.playSound(null, lowerPos,
                    powered ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                    SoundSource.BLOCKS, 0.85F, 0.8F);
        }
    }

    public static void setOpen(ServerLevel level, BlockPos anyHalf, boolean open) {
        BlockState state = level.getBlockState(anyHalf);
        if (!(state.getBlock() instanceof BlastDoorBlock)) return;
        BlockPos lowerPos = state.getValue(HALF) == DoubleBlockHalf.LOWER ? anyHalf : anyHalf.below();
        BlockPos upperPos = lowerPos.above();
        BlockState lower = level.getBlockState(lowerPos);
        BlockState upper = level.getBlockState(upperPos);
        if (lower.getBlock() instanceof BlastDoorBlock) {
            level.setBlock(lowerPos, lower.setValue(OPEN, open), Block.UPDATE_ALL);
        }
        if (upper.getBlock() instanceof BlastDoorBlock) {
            level.setBlock(upperPos, upper.setValue(OPEN, open), Block.UPDATE_ALL);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        if (sp.isSpectator()) return InteractionResult.PASS;
        boolean powered = state.getValue(POWERED);
        boolean open = state.getValue(OPEN);
        if (powered) {
            setOpen(server, pos, !open);
            server.playSound(null, pos, open ? SoundEvents.IRON_DOOR_CLOSE : SoundEvents.IRON_DOOR_OPEN,
                    SoundSource.BLOCKS, 0.85F, 0.85F);
            return InteractionResult.CONSUME;
        }
        if (open) {
            setOpen(server, pos, false);
            server.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.85F, 0.8F);
            return InteractionResult.CONSUME;
        }
        // Аварийный механический выход: если игрок внутри (с обратной стороны FACING), дверь открывается.
        Direction outward = state.getValue(FACING);
        Vec3 offset = sp.position().subtract(Vec3.atCenterOf(pos));
        double dot = offset.x * outward.getStepX() + offset.z * outward.getStepZ();
        if (dot < -0.15) {
            setOpen(server, pos, true);
            server.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.9F, 0.75F);
            sp.displayClientMessage(Component.translatable("message.warstuff.blast_door.override")
                    .withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.CONSUME;
        }
        server.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 0.6F);
        sp.displayClientMessage(Component.translatable("message.warstuff.blast_door.unpowered")
                .withStyle(ChatFormatting.RED), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            BlockPos other = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
            BlockState otherState = level.getBlockState(other);
            if (otherState.getBlock() instanceof BlastDoorBlock) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_ALL);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
