package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Скат палатки: ступенчатый клин из ткани (4 ступени по 4 px на блок).
 *
 * <p>Свойства: {@code side} - в какую сторону скат поднимается (east/west), {@code profile} -
 * насколько (p1: 0..4 px, p2: 4..8, p3: 8..12, p4: 12..16). Малая палатка собирает скат из
 * трёх блоков на сторону (p1..p3, конёк 12 px), большая - из четырёх (p1..p4, конёк 16 px).
 * Ступени идут по 1 px, поэтому скат читается как ровный наклон, а коллизия повторяет форму.</p>
 */
public class TentRoofBlock extends Block {
    /** Направление подъёма ската. */
    public enum RampSide implements StringRepresentable {
        EAST("east"), WEST("west");

        private final String name;

        RampSide(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    /** Профиль ската: высота у начала и у конца блока в пикселях. */
    public enum RampProfile implements StringRepresentable {
        P1("p1", 0, 4), P2("p2", 4, 8), P3("p3", 8, 12), P4("p4", 12, 16);

        private final String name;
        public final int low;
        public final int high;

        RampProfile(String name, int low, int high) {
            this.name = name;
            this.low = low;
            this.high = high;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    public static final EnumProperty<RampSide> SIDE = EnumProperty.create("side", RampSide.class);
    public static final EnumProperty<RampProfile> PROFILE = EnumProperty.create("profile", RampProfile.class);

    private static final VoxelShape[][] SHAPES = new VoxelShape[RampSide.values().length][RampProfile.values().length];

    static {
        for (RampSide side : RampSide.values()) {
            for (RampProfile profile : RampProfile.values()) {
                SHAPES[side.ordinal()][profile.ordinal()] = buildShape(side, profile);
            }
        }
    }

    public TentRoofBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(SIDE, RampSide.EAST)
                .setValue(PROFILE, RampProfile.P1));
    }

    private static VoxelShape buildShape(RampSide side, RampProfile profile) {
        VoxelShape shape = Shapes.empty();
        for (int i = 0; i < 4; i++) {
            double x0 = i * 4.0 / 16.0;
            double x1 = (i + 1) * 4.0 / 16.0;
            int top = side == RampSide.EAST ? profile.low + (i + 1) : profile.high - i;
            shape = Shapes.or(shape, Shapes.box(x0, 0.0, 0.0, x1, top / 16.0, 1.0));
        }
        return shape;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDE, PROFILE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SIDE).ordinal()][state.getValue(PROFILE).ordinal()];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SIDE).ordinal()][state.getValue(PROFILE).ordinal()];
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }
}
