package warstuff.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.worldgen.SiteFeature.Result;

public final class CampsiteGround {
    private CampsiteGround() {
    }

    /** Готовит площадку 9×7 только после проверки всех опор и свободного объёма. */
    static Result prepare(WorldGenLevel level, BlockPos origin) {
        if (origin.getY() <= level.getMinBuildHeight() || origin.getY() + 3 >= level.getMaxBuildHeight()) {
            return Result.HEIGHT;
        }
        if (!isLandBiome(level, origin)) {
            return Result.BIOME;
        }
        var fill = new java.util.ArrayList<BlockPos>();
        for (BlockPos ground : BlockPos.betweenClosed(origin.offset(-4, -1, -3), origin.offset(4, -1, 3))) {
            BlockState state = level.getBlockState(ground);
            if (!isNaturalBase(state)) {
                if (!canFill(level, ground, state)) return Result.GROUND;
                fill.add(ground.immutable());
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, 0, -3), origin.offset(4, 3, 3))) {
            BlockState state = level.getBlockState(pos);
            if (!state.canBeReplaced() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) {
                return state.getFluidState().isEmpty() ? Result.BLOCKED : Result.WATER;
            }
        }
        fill(level, fill);
        return Result.OK;
    }

    // Подсыпаем только один сухой слой на твёрдом природном основании.
    static boolean canFill(WorldGenLevel level, BlockPos pos, BlockState state) {
        return pos.getY() > level.getMinBuildHeight() && !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && (state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.SNOW))
                && isNaturalBase(level.getBlockState(pos.below()));
    }

    static void fill(WorldGenLevel level, java.util.List<BlockPos> fill) {
        for (BlockPos pos : fill) {
            level.setBlock(pos, Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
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
