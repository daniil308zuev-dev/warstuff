package warstuff.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Декоративные поворотные блоки конструкции армейского грузовика M35A2 (3.9.0).
 *
 * <p>Хранятся только в мире (без предметов во вкладке и без дропа) и автоматически
 * поворачивают форму и модель по {@link HorizontalDirectionalBlock#FACING}.</p>
 */
public class TruckPartBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<TruckPartBlock> CODEC = simpleCodec(props -> new TruckPartBlock(props, Shapes.block()));

    private final VoxelShape[] shapes;

    public TruckPartBlock(BlockBehaviour.Properties properties, VoxelShape northShape) {
        super(properties);
        this.shapes = bakeRotations(northShape);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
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
        return this.shapes[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    /** Поворачивает форму из базовой ориентации NORTH (y=0) по часовой стрелке на 0/90/180/270°. */
    static VoxelShape[] bakeRotations(VoxelShape north) {
        VoxelShape[] out = new VoxelShape[4];
        VoxelShape current = north;
        Direction dir = Direction.NORTH;
        for (int i = 0; i < 4; i++) {
            out[dir.get2DDataValue()] = current;
            current = rotateClockwise(current);
            dir = dir.getClockWise();
        }
        return out;
    }

    private static VoxelShape rotateClockwise(VoxelShape shape) {
        VoxelShape[] acc = {Shapes.empty()};
        shape.forAllBoxes((x0, y0, z0, x1, y1, z1) ->
                acc[0] = Shapes.or(acc[0], Shapes.box(1.0 - z1, y0, x0, 1.0 - z0, y1, x1)));
        return acc[0];
    }

    /** Трёхсекционный блок (левая / центр / правая) для решётки, бампера, крыла, шасси, капота и крыши. */
    public static class Triple extends TruckPartBlock {
        public enum Section implements StringRepresentable {
            LEFT("left"),
            CENTER("center"),
            RIGHT("right");

            private final String name;

            Section(String name) {
                this.name = name;
            }

            @Override
            public String getSerializedName() {
                return name;
            }
        }

        public static final EnumProperty<Section> SECTION = EnumProperty.create("section", Section.class);

        public Triple(BlockBehaviour.Properties properties, VoxelShape northShape) {
            super(properties, northShape);
            this.registerDefaultState(this.defaultBlockState().setValue(SECTION, Section.CENTER));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(SECTION);
        }
    }

    /** Трёхсекционная решётка радиатора M35A2: верхний ряд с фарами и нижний ряд сетки до бампера. */
    public static final class Grille extends Triple {
        public static final BooleanProperty LOWER = BooleanProperty.create("lower");

        public Grille(BlockBehaviour.Properties properties, VoxelShape northShape) {
            super(properties, northShape);
            this.registerDefaultState(this.defaultBlockState().setValue(LOWER, Boolean.FALSE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(LOWER);
        }
    }

    /** Четырёхпрофильный брезентовый тент с опциональной белой тактической полосой ведущей машины. */
    public static final class Canopy extends TruckPartBlock {
        public enum Profile implements StringRepresentable {
            SIDE("side"),
            EDGE("edge"),
            SLOPE("slope"),
            CROWN("crown");

            private final String name;

            Profile(String name) {
                this.name = name;
            }

            @Override
            public String getSerializedName() {
                return name;
            }
        }

        public static final EnumProperty<Profile> PROFILE = EnumProperty.create("profile", Profile.class);
        public static final BooleanProperty STRIPE = BooleanProperty.create("stripe");

        public Canopy(BlockBehaviour.Properties properties, VoxelShape northShape) {
            super(properties, northShape);
            this.registerDefaultState(this.defaultBlockState()
                    .setValue(PROFILE, Profile.CROWN)
                    .setValue(STRIPE, Boolean.FALSE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(PROFILE, STRIPE);
        }
    }

    /** Двухвариантный поворотный блок (руль/консоль, левая/правая стойка кабины). */
    public static final class Variant extends TruckPartBlock {
        public static final BooleanProperty ALT = BooleanProperty.create("alt");

        public Variant(BlockBehaviour.Properties properties, VoxelShape northShape) {
            super(properties, northShape);
            this.registerDefaultState(this.defaultBlockState().setValue(ALT, Boolean.FALSE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(ALT);
        }
    }

    /** Полный блок обшивки кузова/кабины с опциональной белой полосой ведущей машины колонны. */
    public static final class Panel extends Block {
        public static final BooleanProperty STRIPE = BooleanProperty.create("stripe");

        public Panel(BlockBehaviour.Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(STRIPE, Boolean.FALSE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(STRIPE);
        }
    }
}
