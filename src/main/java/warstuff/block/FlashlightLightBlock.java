package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Удаляет временный свет, оставшийся в тестовых сохранениях 3.6.0. */
public final class FlashlightLightBlock extends Block {
    public static final BooleanProperty CAVE = BooleanProperty.create("cave");
    public static final IntegerProperty EMISSION = BlockStateProperties.LEVEL;
    private static final int EXPIRY = 12;

    public FlashlightLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CAVE, false).setValue(EMISSION, 12));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CAVE, EMISSION);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        if (!previous.is(this) && level instanceof ServerLevel server) {
            server.scheduleTick(pos, this, EXPIRY);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlock(pos, (state.getValue(CAVE) ? Blocks.CAVE_AIR : Blocks.AIR).defaultBlockState(),
                Block.UPDATE_CLIENTS);
    }
}
