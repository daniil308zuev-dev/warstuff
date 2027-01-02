package warstuff.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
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

    /**
     * Убирает деревья вокруг чанка, чтобы освободить поляну. Сухой участок для неё уже выбран,
     * поэтому поляна остаётся и тогда, когда вместо постройки встанет грузовик.
     */
    static boolean fellTrees(WorldGenLevel level, BlockPos inside) {
        int cx = (inside.getX() & ~15) + 8, cz = (inside.getZ() & ~15) + 8;
        boolean felled = false;
        // База 23×21 может стоять у края чанка, её дальний угол в 27 блоках от середины.
        for (int dx = -20; dx <= 20; dx++) {
            for (int dz = -20; dz <= 20; dz++) {
                if (dx * dx + dz * dz > 27 * 27) continue;
                BlockPos column = new BlockPos(cx + dx, 0, cz + dz);
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
                boolean canopy = false;
                for (int y = top - 1; y > Math.max(level.getMinBuildHeight(), top - 40); y--) {
                    BlockPos pos = column.atY(y);
                    BlockState state = level.getBlockState(pos);
                    boolean tree = state.is(Blocks.BEE_NEST) || !state.hasBlockEntity() && state.getFluidState().isEmpty()
                            && (state.is(BlockTags.LOGS) || state.is(Blocks.VINE) || state.is(Blocks.COCOA)
                            || state.is(BlockTags.LEAVES) && !state.getOptionalValue(LeavesBlock.PERSISTENT).orElse(true));
                    if (tree) {
                        canopy = true;
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        // Снег, лежавший на кроне, не должен остаться в воздухе.
                        if (level.getBlockState(pos.above()).is(Blocks.SNOW)) {
                            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    } else if (!state.canBeReplaced() || !state.getFluidState().isEmpty()) {
                        break;
                    }
                }
                felled |= canopy;
            }
        }
        return felled;
    }

    /**
     * Выравнивает площадку вокруг середины чанка. Внутри flat земля ровная, дальше
     * склон плавно возвращается к рельефу. Лужи засыпаются. Чужие постройки не трогаем: если
     * такая нашлась, не меняется ни один блок.
     */
    static boolean level(WorldGenLevel level, BlockPos inside, int flat) {
        int cx = (inside.getX() & ~15) + 8, cz = (inside.getZ() & ~15) + 8;
        int reach = 22, size = 2 * reach + 1;
        int[] ground = new int[size * size];
        var inner = new java.util.ArrayList<Integer>();
        for (int i = 0; i < ground.length; i++) {
            BlockPos column = new BlockPos(cx + i % size - reach, 0, cz + i / size - reach);
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ()) - 1;
            for (; y > level.getMinBuildHeight() + 8; y--) {
                BlockState state = level.getBlockState(column.atY(y));
                if (isNaturalBase(state)) break;
                if (!isWild(state)) return false;
            }
            ground[i] = y;
            if (Math.abs(i % size - reach) <= flat && Math.abs(i / size - reach) <= flat) inner.add(y);
        }
        inner.sort(null);
        int target = Math.max(inner.get(inner.size() / 2), level.getSeaLevel());
        for (int i = 0; i < ground.length; i++) {
            // Скруглённый край с лёгкой волной, чтобы площадка не читалась как квадрат.
            double dx = i % size - reach, dz = i / size - reach, angle = Math.atan2(dz, dx);
            double wave = 1.5 + Math.sin(angle * 3 + cx) + 0.5 * Math.sin(angle * 7 + cz);
            int out = (int) Math.ceil(Math.pow(Math.pow(dx, 4) + Math.pow(dz, 4), 0.25) - flat - wave);
            int slack = Math.max(0, out);
            BlockPos column = new BlockPos(cx + i % size - reach, 0, cz + i / size - reach);
            int old = ground[i];
            int y = Math.max(target - slack, Math.min(target + slack, old));
            // За пределами площадки нетронутые столбцы остаются с травой и деревьями.
            if (y == old && out > 1) continue;
            BlockState turf = level.getBlockState(column.atY(old));
            BlockState soil = turf.is(BlockTags.DIRT) ? Blocks.DIRT.defaultBlockState() : turf;
            if (turf.is(Blocks.DIRT)) turf = Blocks.GRASS_BLOCK.defaultBlockState();
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ());
            for (int h = Math.max(top, y); h > y; h--) {
                level.setBlock(column.atY(h), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (y > old) level.setBlock(column.atY(old), soil, Block.UPDATE_CLIENTS);
            for (int h = old + 1; h < y; h++) level.setBlock(column.atY(h), soil, Block.UPDATE_CLIENTS);
            // Песку и гравию нужна опора: после среза под ними могла остаться пещера.
            for (int h = y - 1; h >= y - 4 && h > level.getMinBuildHeight(); h--) {
                if (!isNaturalBase(level.getBlockState(column.atY(h)))) {
                    level.setBlock(column.atY(h), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            level.setBlock(column.atY(y), turf, Block.UPDATE_CLIENTS);
        }
        return true;
    }

    /** Всё, что вырастает или намерзает само: растения, деревья, грибы, лёд, вода, руда. */
    private static boolean isWild(BlockState state) {
        return state.is(Blocks.BEE_NEST) || !state.hasBlockEntity() && (state.canBeReplaced() || !state.getFluidState().isEmpty()
                || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.ICE) || state.is(BlockTags.REPLACEABLE_BY_TREES)
                || state.is(net.neoforged.neoforge.common.Tags.Blocks.ORES)
                || state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.RED_MUSHROOM_BLOCK)
                || state.is(Blocks.MUSHROOM_STEM) || state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.RED_MUSHROOM)
                || state.is(Blocks.CACTUS) || state.is(Blocks.SUGAR_CANE) || state.is(Blocks.BAMBOO)
                || state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.COCOA) || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.LILY_PAD)
                || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.MOSSY_COBBLESTONE) || state.is(Blocks.POINTED_DRIPSTONE)
                || state.is(Blocks.DRIPSTONE_BLOCK));
    }

    public static boolean isLandBiome(WorldGenLevel level, BlockPos pos) {
        var biome = level.getBiome(pos);
        return !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER) && !biome.is(BiomeTags.IS_BEACH);
    }

    static boolean isNaturalBase(BlockState state) {
        return state.getFluidState().isEmpty()
                && (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.STONE)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
                || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
                || state.is(Blocks.CLAY) || state.is(Blocks.CALCITE) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.MUD));
    }
}
