package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import warstuff.registry.WSounds;

/** Потолочный светильник подземного комплекса: включается генератором по своей секции (1..4). */
public final class ComplexLampBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final IntegerProperty SECTION = IntegerProperty.create("section", 1, 4);
    /** Тревога: светит красным и без питания, от собственного аккумулятора. */
    public static final BooleanProperty ALARM = BooleanProperty.create("alarm");
    private static final VoxelShape SHAPE_NS = Block.box(1, 11.5, 3.5, 15, 16, 12.5);
    private static final VoxelShape SHAPE_EW = Block.box(3.5, 11.5, 1, 12.5, 16, 15);

    public ComplexLampBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false)
                .setValue(SECTION, 1)
                .setValue(ALARM, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, SECTION, ALARM);
    }

    /** Редкий треск работающей лампы, а в тёмном комплексе скрип металла и капель. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(state.getValue(LIT) ? 60 : 110) != 0) return;
        level.playLocalSound(pos, state.getValue(LIT) ? WSounds.COMPLEX_LAMP.get() : WSounds.COMPLEX_CREAK.get(),
                SoundSource.AMBIENT, state.getValue(LIT) ? 0.25F : 0.45F, 0.85F + random.nextFloat() * 0.3F, false);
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
        return (dir == Direction.EAST || dir == Direction.WEST) ? SHAPE_EW : SHAPE_NS;
    }
}
