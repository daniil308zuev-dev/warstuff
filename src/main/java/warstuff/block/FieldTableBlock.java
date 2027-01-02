package warstuff.block;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import warstuff.registry.WBlocks;
import warstuff.registry.WTriggers;

/**
 * Полевой штабной стол (4.2.0): соседние столы одного направления автоматически
 * соединяются в единый стол совещаний; ПКМ открывает встроенный полевой верстак.
 */
public final class FieldTableBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<FieldTableBlock> CODEC = simpleCodec(FieldTableBlock::new);
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.0, 12.2, 0.5, 16.0, 16.0, 15.5),
            Block.box(1.0, 0.0, 1.5, 15.0, 12.2, 14.5));

    public FieldTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LEFT, false)
                .setValue(RIGHT, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LEFT, RIGHT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    private BlockState connect(LevelAccessor level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        Direction leftDir = facing.getCounterClockWise();
        Direction rightDir = facing.getClockWise();
        BlockState ls = level.getBlockState(pos.relative(leftDir));
        BlockState rs = level.getBlockState(pos.relative(rightDir));
        boolean left = ls.is(this) && ls.getValue(FACING) == facing;
        boolean right = rs.is(this) && rs.getValue(FACING) == facing;
        return state.setValue(LEFT, left).setValue(RIGHT, right);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return connect(context.getLevel(), context.getClickedPos(), defaultBlockState().setValue(FACING, facing));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof ServerPlayer sp) {
            WTriggers.fire(sp, "field_base_hq");
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        if (dir.getAxis().isHorizontal()) {
            return connect(level, pos, state);
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    protected net.minecraft.world.MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider(
                (id, inv, p) -> new FieldWorkbenchMenu(id, inv, ContainerLevelAccess.create(level, pos)),
                Component.translatable("container.warstuff.field_table"));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        player.openMenu(getMenuProvider(state, level, pos));
        return InteractionResult.CONSUME;
    }

    private static final class FieldWorkbenchMenu extends CraftingMenu {
        private final ContainerLevelAccess access;

        FieldWorkbenchMenu(int id, net.minecraft.world.entity.player.Inventory inv, ContainerLevelAccess access) {
            super(id, inv, access);
            this.access = access;
        }

        @Override
        public boolean stillValid(Player player) {
            return stillValid(access, player, WBlocks.FIELD_TABLE.get());
        }
    }
}
