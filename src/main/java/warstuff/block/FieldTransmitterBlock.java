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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import warstuff.registry.WItems;

/**
 * Штабной радиопередатчик (4.2.0): ставится на полевой стол, перехватывает зацепки
 * на разведкарту и транслирует отряду выбранную цель с ближайшей настенной разведкарты.
 */
public final class FieldTransmitterBlock extends BaseEntityBlock {
    public static final MapCodec<FieldTransmitterBlock> CODEC = simpleCodec(FieldTransmitterBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final VoxelShape SHAPE = Block.box(1.5, 0.0, 3.0, 14.5, 11.0, 13.5);

    public FieldTransmitterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ACTIVE, false));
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
                .setValue(ACTIVE, false);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FieldTransmitterBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(WItems.RECON_MAP.get()) || stack.is(WItems.FIELD_RADIO.get())) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (level instanceof ServerLevel server && player instanceof ServerPlayer sp
                    && level.getBlockEntity(pos) instanceof FieldTransmitterBlockEntity tx) {
                if (!state.getValue(ACTIVE)) {
                    server.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
                }
                if (stack.is(WItems.RECON_MAP.get())) {
                    tx.scanForMap(server, sp, stack);
                } else {
                    tx.broadcastObjective(server, sp);
                }
                return ItemInteractionResult.CONSUME;
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        boolean active = state.getValue(ACTIVE);
        if (sp.isShiftKeyDown() || !active) {
            boolean next = !active;
            server.setBlock(pos, state.setValue(ACTIVE, next), Block.UPDATE_ALL);
            server.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.7F, next ? 1.25F : 0.85F);
            sp.displayClientMessage(Component.translatable(next
                    ? "message.warstuff.transmitter.on" : "message.warstuff.transmitter.off")
                    .withStyle(next ? ChatFormatting.GREEN : ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        if (level.getBlockEntity(pos) instanceof FieldTransmitterBlockEntity tx) {
            tx.broadcastObjective(server, sp);
        }
        return InteractionResult.CONSUME;
    }
}
