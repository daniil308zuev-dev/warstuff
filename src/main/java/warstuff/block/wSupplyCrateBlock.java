package warstuff.block;

import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WItems;
import warstuff.registry.WBlocks;

/**
 * Военный ящик снабжения (3.1): контейнер на 27 слотов в виде армейского ящика. Выпадает
 * с неба на парашюте при вызове сброса ракетницей ({@code EntitySupplyDrop}), после чего
 * открывается как сундук. Можно поставить из творческой вкладки; при разрушении выпадает
 * сам ящик и его содержимое. OPEN задаёт положение анимированной крышки на клиенте.
 */
public class wSupplyCrateBlock extends BaseEntityBlock {
    public static final MapCodec<wSupplyCrateBlock> CODEC = simpleCodec(wSupplyCrateBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape CASE = Block.box(1, 0, 1, 15, 11, 15);

    public enum Style implements StringRepresentable {
        AIRDROP("airdrop"),
        RESCUE("rescue"),
        COMMAND("command"),
        CAMP("camp"),
        MEDICAL("medical"),
        CARGO("cargo"),
        CHECKPOINT("checkpoint"),
        SIGNALS("signals"),
        BARRACKS("barracks"),
        ARMORY("armory"),
        STORAGE("storage"),
        WORKSHOP("workshop"),
        BUNKER("bunker");

        private final String name;

        Style(String name) {
            this.name = name;
        }

        public BlockState facing(Direction facing) {
            return WBlocks.WSUPPLYCRATE.get().defaultBlockState().setValue(STYLE, this).setValue(FACING, facing);
        }

        public String translationKey() {
            return this == AIRDROP ? "block.warstuff.wsupplycrate" : "container.warstuff.case." + name;
        }

        public static Style fromStack(ItemStack stack) {
            return stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                    .apply(WBlocks.WSUPPLYCRATE.get().defaultBlockState()).getValue(STYLE);
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Style> STYLE = EnumProperty.create("style", Style.class);

    @Override
    public MapCodec<wSupplyCrateBlock> codec() {
        return CODEC;
    }

    public wSupplyCrateBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(OPEN, Boolean.FALSE)
                .setValue(STYLE, Style.AIRDROP));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof wSupplyCrateBlockEntity crate) {
            if (crate.locked() && !crate.tryUnlock(player)) return InteractionResult.CONSUME;
            player.openMenu(crate);
            player.awardStat(Stats.OPEN_BARREL);
            PiglinAi.angerNearbyPiglins(player, true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!player.isCreative() && level.getBlockEntity(pos) instanceof wSupplyCrateBlockEntity crate
                && crate.locked()) return 0;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        Containers.dropContentsOnDestroy(state, newState, level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof wSupplyCrateBlockEntity crate) {
            crate.recheckOpen();
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new wSupplyCrateBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? createTickerHelper(type, WBlockEntities.SUPPLY_CRATE.get(), wSupplyCrateBlockEntity::animateLid)
                : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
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
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, STYLE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STYLE) == Style.AIRDROP ? Shapes.block() : CASE;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY)
                instanceof wSupplyCrateBlockEntity crate && crate.locked()) return List.of();
        ItemStack stack = new ItemStack(WItems.WSUPPLYCRATE.get());
        Style style = state.getValue(STYLE);
        if (style != Style.AIRDROP) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(STYLE, style));
        }
        return List.of(stack);
    }
}
