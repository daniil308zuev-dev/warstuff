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
        var biome = level.getBiome(origin);
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) {
            return false;
        }
        for (BlockPos ground : BlockPos.betweenClosed(origin.offset(-4, -1, -3), origin.offset(4, -1, 3))) {
            BlockState base = level.getBlockState(ground);
            if (!base.getFluidState().isEmpty()
                    || !(base.is(BlockTags.DIRT) || base.is(BlockTags.SAND) || base.is(Blocks.STONE)
                    || base.is(Blocks.GRAVEL) || base.is(Blocks.SANDSTONE) || base.is(Blocks.RED_SANDSTONE)
                    || base.is(Blocks.TERRACOTTA) || base.is(Blocks.SNOW_BLOCK) || base.is(Blocks.MUD))) {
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
}
