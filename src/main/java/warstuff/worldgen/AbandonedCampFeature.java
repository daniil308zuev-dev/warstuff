package warstuff.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import warstuff.airdrop.RuinsLoot;
import warstuff.block.TentRoofBlock;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.registry.WBlocks;

/** Палатка, навес для дров и погасший очаг на участке 9×9. Тропа выходит на юг. */
public class AbandonedCampFeature extends SiteFeature {
    private static final int RADIUS = 4;

    public AbandonedCampFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    Result tryPlace(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (origin.getY() > level.getMaxBuildHeight() - 8 || origin.getY() < level.getMinBuildHeight() + 2) {
            return Result.HEIGHT;
        }
        Holder<Biome> biome = level.getBiome(origin);
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER)) {
            return Result.BIOME;
        }
        var fill = new java.util.ArrayList<BlockPos>();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                BlockPos foot = origin.offset(x, -1, z);
                BlockState base = level.getBlockState(foot);
                if (!isNaturalGround(base)) {
                    if (!CampsiteGround.canFill(level, foot, base)) return Result.GROUND;
                    fill.add(foot);
                } else if (base.hasBlockEntity() || !base.getFluidState().isEmpty()) {
                    return Result.GROUND;
                }
                // Проверяем весь объём до первой записи, включая проход, древко и полотно.
                boolean mast = x == -4 && z == 1;
                int top = mast ? 4 : (z <= 0 ? 2 : 1);
                for (int y = 0; y <= top; y++) {
                    BlockState state = level.getBlockState(origin.offset(x, y, z));
                    if (!state.getFluidState().isEmpty()) {
                        return Result.WATER;
                    }
                    // У края соседнего чанка нижняя ветка ели иногда нависает над тропой.
                    boolean lowBranch = y == 1 && z > 0 && (x == -2 || x == -1) && naturalLeaves(state);
                    if (state.hasBlockEntity() || (!state.canBeReplaced() && !lowBranch)) {
                        return Result.BLOCKED;
                    }
                }
            }
        }
        CampsiteGround.fill(level, fill);
        build(level, origin, colorFor(biome.value()), context.random());
        return Result.OK;
    }

    private static void build(WorldGenLevel level, BlockPos origin, int color, RandomSource random) {
        // Сторона разрыва и следы износа зависят от координат, не расходуя случайные числа лута.
        boolean wornLeft = (origin.hashCode() & 1) == 0;
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (z <= 0 || x == -2 || x == -1 || (x >= 0 && x <= 3 && z <= 3)) {
                    for (int y = 1; y >= 0; y--) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (!level.isEmptyBlock(pos)) {
                            place(level, pos, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
        }
        tent(level, origin, color, wornLeft);
        yard(level, origin, color, wornLeft);
        standard(level, origin);

        BlockPos chestPos = origin.offset(-3, 0, -2);
        place(level, chestPos, Style.CAMP.facing(Direction.EAST));
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest) {
            RuinsLoot.fill(chest, random, color);
        }
    }

    private static void tent(WorldGenLevel level, BlockPos origin, int color, boolean wornLeft) {
        var profiles = TentRoofBlock.RampProfile.values();
        BlockState cloth = canvas(color);
        BlockState web = Blocks.COBWEB.defaultBlockState();
        for (int x = -4; x <= 1; x++) {
            boolean left = x <= -2;
            var side = left ? TentRoofBlock.RampSide.EAST : TentRoofBlock.RampSide.WEST;
            BlockState slope = roof(color, side, profiles[left ? x + 4 : 1 - x]);
            for (int z = -4; z <= 0; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                if (x == -4 || x == 1 || z == -4) {
                    place(level, pos, cloth);
                    if (x == -4 && z == -2 || z == -4 && x == (wornLeft ? -1 : -3)) {
                        place(level, pos.above(), web);
                    } else if (x != 1 || z != -2) {
                        place(level, pos.above(), cloth);
                    }
                } else {
                    Block floor = x == (wornLeft ? -2 : -1) && z == -1 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS;
                    place(level, pos.below(), floor.defaultBlockState());
                }
                // Свет попадает на пол через прорванный скат и боковое окно.
                if (x == (wornLeft ? -2 : -1) && (z == -2 || z == -3)) {
                    continue;
                }
                if (x == 1 && z == -1) {
                    place(level, pos.above(2), web);
                } else {
                    place(level, pos.above(2), slope);
                }
            }
        }

        // Стойки по краям входа. Обе средние полосы свободны до самого кофра.
        for (int x : new int[]{-3, 0}) {
            place(level, origin.offset(x, 0, 0), Blocks.SPRUCE_FENCE.defaultBlockState());
            place(level, origin.offset(x, 1, 0), Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        place(level, origin.offset(-3, 0, -1), Blocks.GREEN_CARPET.defaultBlockState());
        place(level, origin.offset(-3, 0, -3), Blocks.SPRUCE_SLAB.defaultBlockState());
        place(level, origin.offset(0, 0, -3), Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        place(level, origin.offset(0, 1, -3), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2));
        place(level, origin.offset(0, 0, -1), Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.SOUTH));
    }

    private static void yard(WorldGenLevel level, BlockPos origin, int color, boolean wornLeft) {
        approach(level, origin, wornLeft);
        place(level, origin.offset(-4, 0, 3), sandbag(color));
        place(level, origin.offset(-3, 0, 3), barricade(color));
        place(level, origin.offset(0, 0, 3), barricadeKc(color));
        place(level, origin.offset(1, 0, 4), sandbag(color));
        place(level, origin.offset(3, 0, 4), barricade(color));
        place(level, origin.offset(4, 0, 3), sandbag(color));

        // Зола, вытоптанный край кострища и скамья из поваленного бревна.
        for (int x = 0; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                int distance = Math.abs(x - 2) + Math.abs(z - 2);
                if (distance <= 1) {
                    Block ground = distance == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.TUFF_BRICKS;
                    place(level, origin.offset(x, -1, z), ground.defaultBlockState());
                } else if (z != 3) {
                    place(level, origin.offset(x, -1, z), Blocks.COARSE_DIRT.defaultBlockState());
                }
            }
        }
        place(level, origin.offset(2, 0, 2), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int z = 1; z <= 2; z++) {
            place(level, origin.offset(4, 0, z), log);
        }

        // Внутренний край сети держится на палатке, внешний на двух уцелевших стойках.
        for (int z : new int[]{-3, -1}) {
            for (int y = 0; y < 2; y++) {
                place(level, origin.offset(4, y, z), Blocks.SPRUCE_FENCE.defaultBlockState());
            }
        }
        for (int x = 2; x <= 4; x++) {
            for (int z = -3; z <= -1; z++) {
                if (x != 3 || z != (wornLeft ? -1 : -2)) {
                    place(level, origin.offset(x, 2, z), net(color));
                }
            }
        }
        place(level, origin.offset(3, 1, -3), Blocks.COBWEB.defaultBlockState());
        for (int x = 2; x <= 3; x++) {
            place(level, origin.offset(x, 0, -3), log);
        }
        place(level, origin.offset(2, 0, -2), log);
        place(level, origin.offset(2, 1, -3), log);
    }

    private static boolean naturalLeaves(BlockState state) {
        return state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)
                && state.getFluidState().isEmpty() && !state.hasBlockEntity();
    }

    // Перед проломом продолжаем тропу на один-два шага. Убираем только низкие
    // ветки над самой тропой. У ствола, обрыва, воды или чужой постройки останавливаемся.
    private static void approach(WorldGenLevel level, BlockPos origin, boolean wornLeft) {
        int innerTrack = wornLeft ? -2 : -1;
        int outerTrack = wornLeft ? -1 : -2;
        for (int x = -2; x <= -1; x++) {
            int end = x == outerTrack ? 6 : 5;
            for (int z = 1; z <= end; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                if (z > RADIUS) {
                    BlockState ground = level.getBlockState(pos.below());
                    BlockState cover = level.getBlockState(pos);
                    BlockState overhead = level.getBlockState(pos.above());
                    if (!isNaturalGround(ground) || ground.hasBlockEntity() || !ground.getFluidState().isEmpty()
                            || (!overhead.isAir() && !naturalLeaves(overhead))
                            || !(cover.isAir() || cover.is(Blocks.SNOW) || cover.is(Blocks.SHORT_GRASS))) {
                        break;
                    }
                    if (!cover.isAir()) {
                        place(level, pos, Blocks.AIR.defaultBlockState());
                    }
                    if (!overhead.isAir()) {
                        place(level, pos.above(), Blocks.AIR.defaultBlockState());
                    }
                }
                boolean track = x == (z < 3 ? innerTrack : outerTrack);
                Block ground = track ? Blocks.DIRT_PATH : (z < 4 ? Blocks.COARSE_DIRT : Blocks.PACKED_MUD);
                place(level, pos.below(), ground.defaultBlockState());
            }
        }
    }

    private static void standard(WorldGenLevel level, BlockPos origin) {
        for (int y = 0; y < 3; y++) {
            place(level, origin.offset(-4, y, 1), Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        // У стоячего знамени древко проходит по центру блока, как и сама стойка.
        BlockPos bannerPos = origin.offset(-4, 3, 1);
        place(level, bannerPos, Blocks.GREEN_BANNER.defaultBlockState());
        if (level.getBlockEntity(bannerPos) instanceof BannerBlockEntity banner) {
            var patterns = level.registryAccess().registryOrThrow(Registries.BANNER_PATTERN);
            var insignia = new BannerPatternLayers.Builder()
                    .add(patterns.getHolderOrThrow(BannerPatterns.STRIPE_MIDDLE), DyeColor.BLACK)
                    .add(patterns.getHolderOrThrow(BannerPatterns.RHOMBUS_MIDDLE), DyeColor.YELLOW)
                    .add(patterns.getHolderOrThrow(BannerPatterns.CIRCLE_MIDDLE), DyeColor.GREEN)
                    .add(patterns.getHolderOrThrow(BannerPatterns.BORDER), DyeColor.BLACK)
                    .build();
            banner.applyComponents(DataComponentMap.EMPTY,
                    DataComponentPatch.builder().set(DataComponents.BANNER_PATTERNS, insignia).build());
        }
    }

    private static void place(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    private static BlockState canvas(int color) {
        return switch (color) {
            case 1 -> WBlocks.WTENTCANVAS_D.get().defaultBlockState();
            case 2 -> WBlocks.WTENTCANVAS_S.get().defaultBlockState();
            default -> WBlocks.WTENTCANVAS_F.get().defaultBlockState();
        };
    }

    private static BlockState roof(int color, TentRoofBlock.RampSide side, TentRoofBlock.RampProfile profile) {
        Block base = switch (color) {
            case 1 -> WBlocks.WTENTROOF_D.get();
            case 2 -> WBlocks.WTENTROOF_S.get();
            default -> WBlocks.WTENTROOF_F.get();
        };
        return base.defaultBlockState().setValue(TentRoofBlock.SIDE, side).setValue(TentRoofBlock.PROFILE, profile);
    }

    private static BlockState barricade(int color) {
        return switch (color) {
            case 1 -> WBlocks.WDBARRICADE.get().defaultBlockState();
            case 2 -> WBlocks.WSBARRICADE.get().defaultBlockState();
            default -> WBlocks.WFBARRICADE.get().defaultBlockState();
        };
    }

    private static BlockState barricadeKc(int color) {
        return switch (color) {
            case 1 -> WBlocks.WDBARRICADEKC.get().defaultBlockState();
            case 2 -> WBlocks.WSBARRICADEKC.get().defaultBlockState();
            default -> WBlocks.WFBARRICADEKC.get().defaultBlockState();
        };
    }

    private static BlockState sandbag(int color) {
        return switch (color) {
            case 1 -> WBlocks.WDSANDBAGS.get().defaultBlockState();
            case 2 -> WBlocks.WSSANDBAGS.get().defaultBlockState();
            default -> WBlocks.WFSANDBAGS.get().defaultBlockState();
        };
    }

    private static BlockState net(int color) {
        return switch (color) {
            case 1 -> WBlocks.DCAMONET.get().defaultBlockState();
            case 2 -> WBlocks.SCAMONET.get().defaultBlockState();
            default -> WBlocks.FCAMONET.get().defaultBlockState();
        };
    }

    private static boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.STONE)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.RED_SANDSTONE)
                || state.is(Blocks.TERRACOTTA)
                || state.is(Blocks.MUD);
    }

    /** Цвет по биому: 1 - пустыня/саванна/бэдленды, 2 - снег, 0 - лес/луга. */
    private static int colorFor(Biome biome) {
        float temperature = biome.getBaseTemperature();
        if (temperature >= 1.0F) {
            return 1;
        }
        if (temperature <= 0.15F) {
            return 2;
        }
        return 0;
    }
}
