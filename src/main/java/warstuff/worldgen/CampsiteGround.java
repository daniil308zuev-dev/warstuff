package warstuff.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.worldgen.SiteFeature.Result;

public final class CampsiteGround {
    private CampsiteGround() {
    }

    /** Проверяет площадку 9×7 и свободное место для построек высотой до четырёх блоков. */
    static Result check(WorldGenLevel level, BlockPos origin) {
        if (origin.getY() <= level.getMinBuildHeight() || origin.getY() + 3 >= level.getMaxBuildHeight()) {
            return Result.HEIGHT;
        }
        if (!isLandBiome(level, origin)) {
            return Result.BIOME;
        }
        for (BlockPos ground : BlockPos.betweenClosed(origin.offset(-4, -1, -3), origin.offset(4, -1, 3))) {
            if (!isNaturalBase(level.getBlockState(ground))) {
                return Result.GROUND;
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, 0, -3), origin.offset(4, 3, 3))) {
            BlockState state = level.getBlockState(pos);
            if (!state.canBeReplaced() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) {
                return state.getFluidState().isEmpty() ? Result.BLOCKED : Result.WATER;
            }
        }
        return Result.OK;
    }

    public static boolean isLandBiome(WorldGenLevel level, BlockPos pos) {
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
