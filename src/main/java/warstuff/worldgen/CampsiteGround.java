package warstuff.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class CampsiteGround {
    private CampsiteGround() {
    }

    /** Проверяет площадку 9×7 и свободное место для построек высотой до четырёх блоков. */
    static boolean isClear(WorldGenLevel level, BlockPos origin) {
        if (origin.getY() <= level.getMinBuildHeight() || origin.getY() + 3 >= level.getMaxBuildHeight()) {
            return false;
        }
        if (!isLandBiome(level, origin)) {
            return false;
        }
        for (BlockPos ground : BlockPos.betweenClosed(origin.offset(-4, -1, -3), origin.offset(4, -1, 3))) {
            if (!isNaturalBase(level.getBlockState(ground))) {
                return false;
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, 0, -3), origin.offset(4, 3, 3))) {
            BlockState state = level.getBlockState(pos);
            if (!state.canBeReplaced() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) {
                return false;
            }
        }
        return true;
    }

    static boolean isLandBiome(WorldGenLevel level, BlockPos pos) {
        var biome = level.getBiome(pos);
        return !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER) && !biome.is(BiomeTags.IS_BEACH);
    }

    static boolean isNaturalBase(BlockState state) {
        return state.getFluidState().isEmpty()
                && (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.STONE)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
                || state.is(Blocks.TERRACOTTA) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.MUD));
    }
}
