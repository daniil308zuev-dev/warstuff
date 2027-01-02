package warstuff.block;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import warstuff.registry.WItems;
import warstuff.registry.WTriggers;

/**
 * Складная армейская кровать (4.2.0): полноценная двухблочная койка с точкой
 * возрождения и сном; Shift + ПКМ мгновенно складывает койку обратно в инвентарь.
 */
public final class FieldCotBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<FieldCotBlock> CODEC = simpleCodec(FieldCotBlock::new);
    public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 0.0, 15.0, 8.5, 16.0);

    public FieldCotBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(PART, BedPart.FOOT));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean isBed(BlockState state, BlockGetter level, BlockPos pos, @Nullable LivingEntity sleeper) {
        return true;
    }

    @Override
    public Direction getBedDirection(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(FACING);
    }

    public static BlockPos partnerPos(BlockPos pos, BlockState state) {
        Direction dir = state.getValue(FACING);
        return state.getValue(PART) == BedPart.FOOT ? pos.relative(dir) : pos.relative(dir.getOpposite());
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        BlockPos pos = context.getClickedPos();
        BlockPos headPos = pos.relative(facing);
        Level level = context.getLevel();
        if (level.getBlockState(headPos).canBeReplaced(context) && level.getWorldBorder().isWithinBounds(headPos)) {
            return defaultBlockState().setValue(FACING, facing).setValue(PART, BedPart.FOOT);
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            BlockPos headPos = pos.relative(state.getValue(FACING));
            level.setBlock(headPos, state.setValue(PART, BedPart.HEAD), Block.UPDATE_ALL);
            if (placer instanceof ServerPlayer sp) {
                WTriggers.fire(sp, "field_base_hq");
            }
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        Direction towardPartner = state.getValue(PART) == BedPart.FOOT
                ? state.getValue(FACING)
                : state.getValue(FACING).getOpposite();
        if (dir == towardPartner) {
            return neighbor.is(this) && neighbor.getValue(PART) != state.getValue(PART)
                    ? state : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            BlockPos other = partnerPos(pos, state);
            BlockState otherState = level.getBlockState(other);
            if (otherState.is(this) && otherState.getValue(PART) != state.getValue(PART)) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.CONSUME;
        BlockPos other = partnerPos(pos, state);
        if (player.isShiftKeyDown()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            if (level.getBlockState(other).is(this)) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
            if (!player.getAbilities().instabuild) {
                ItemStack cot = new ItemStack(WItems.FIELD_COT.get());
                if (!player.addItem(cot)) {
                    player.drop(cot, false);
                }
            }
            level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.75F, 1.15F);
            player.displayClientMessage(Component.translatable("message.warstuff.cot.folded")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.SUCCESS;
        }
        BlockPos headPos = state.getValue(PART) == BedPart.HEAD ? pos : other;
        if (player instanceof ServerPlayer sp && level.dimension() == Level.OVERWORLD) {
            sp.setRespawnPosition(level.dimension(), headPos, sp.getYRot(), false, true);
            sp.startSleepInBed(headPos).ifLeft(problem -> {
                if (problem == Player.BedSleepingProblem.NOT_POSSIBLE_NOW) {
                    sp.displayClientMessage(Component.translatable("message.warstuff.cot.spawn_set")
                            .withStyle(ChatFormatting.GREEN), true);
                } else if (problem.getMessage() != null) {
                    sp.displayClientMessage(problem.getMessage(), true);
                }
            });
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
