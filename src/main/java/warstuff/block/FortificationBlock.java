package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Полный защитный блок с рельефом на видимых поверхностях. */
public final class FortificationBlock extends Block {
    private static final VoxelShape BAGS = bags();
    private static final VoxelShape BARRICADE = barricade();
    private final VoxelShape occlusion;

    public FortificationBlock(Properties properties, boolean sandbags) {
        super(properties);
        this.occlusion = sandbags ? BAGS : BARRICADE;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return occlusion;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getMaxLightLevel();
    }

    // Совпадает с геометрией tools/fortification_models.py. Коллизия остаётся полной.
    private static VoxelShape bags() {
        VoxelShape shape = Shapes.empty();
        for (int lane = 0; lane < 16; lane += 8) {
            shape = Shapes.or(shape, box(1, 0, lane + 1, 15, 1, lane + 7),
                    box(0, 1, lane, 16, 7, lane + 8),
                    box(1, 7, lane + 1, 15, 8, lane + 7),
                    box(lane + 1, 8, 1, lane + 7, 9, 15),
                    box(lane, 9, 0, lane + 8, 15, 16),
                    box(lane + 1, 15, 1, lane + 7, 16, 15));
        }
        return shape.optimize();
    }

    private static VoxelShape barricade() {
        VoxelShape shape = Shapes.or(box(0, 0, 0, 16, 2, 16),
                box(1, 2, 1, 15, 13, 15), box(0, 13, 0, 16, 16, 16));
        for (int i = 1; i <= 13; i += 4) {
            shape = Shapes.or(shape, box(i, 2, 0, i + 2, 13, 1),
                    box(i, 2, 15, i + 2, 13, 16),
                    box(0, 2, i, 1, 13, i + 2),
                    box(15, 2, i, 16, 13, i + 2));
        }
        return shape.optimize();
    }
}
