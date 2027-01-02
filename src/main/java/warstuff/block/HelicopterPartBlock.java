package warstuff.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import warstuff.registry.WBlockEntities;

/**
 * Кусок сбитого вертолёта размером с блок. Модель целиком рисует tools/helicopter_model.py
 * и режет её на клетки {@link HelicopterShape}, поэтому соседние куски сходятся без швов.
 */
public class HelicopterPartBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<HelicopterPartBlock> CODEC = simpleCodec(HelicopterPartBlock::new);
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, HelicopterShape.CELLS.length - 1);

    private static final VoxelShape[][] SHAPES = new VoxelShape[HelicopterShape.BOXES.length][];

    public HelicopterPartBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(FACING, Direction.NORTH);
        this.registerDefaultState(state.hasProperty(CELL) ? state.setValue(CELL, 0) : state);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CELL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state.getValue(CELL), state.getValue(FACING));
    }

    private static VoxelShape shape(int cell, Direction facing) {
        VoxelShape[] turned = SHAPES[cell];
        if (turned == null) {
            // Коробки записаны по шесть цифр в четвертях блока.
            VoxelShape north = Shapes.empty();
            String boxes = HelicopterShape.BOXES[cell];
            for (int i = 0; i < boxes.length(); i += 6) {
                north = Shapes.or(north, Shapes.box(at(boxes, i), at(boxes, i + 1), at(boxes, i + 2),
                        at(boxes, i + 3), at(boxes, i + 4), at(boxes, i + 5)));
            }
            turned = TruckPartBlock.bakeRotations(north);
            SHAPES[cell] = turned;
        }
        return turned[facing.get2DDataValue()];
    }

    private static double at(String boxes, int index) {
        return (boxes.charAt(index) - '0') / 4.0;
    }

    /** Двигатель. Отдельный блок, потому что только он хранит источник дыма. */
    public static final class Engine extends HelicopterPartBlock implements EntityBlock {
        public static final MapCodec<Engine> CODEC = simpleCodec(Engine::new);

        public Engine(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return shape(HelicopterShape.ENGINE, state.getValue(FACING));
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Smoke(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide && type == WBlockEntities.HELICOPTER_SMOKE.get()
                    ? (world, pos, at, entity) -> warstuff.client.WreckSmoke.tick(world, pos) : null;
        }
    }

    /** Данных нет: нужен только тик на клиенте, чтобы столб дыма был виден издалека. */
    public static final class Smoke extends BlockEntity {
        public Smoke(BlockPos pos, BlockState state) {
            super(WBlockEntities.HELICOPTER_SMOKE.get(), pos, state);
        }
    }
}
