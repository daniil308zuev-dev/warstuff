package warstuff.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.airdrop.RuinsLoot;
import warstuff.block.TentRoofBlock;
import warstuff.registry.WBlocks;

/**
 * Заброшенный лагерь в мире (2.15): полуразрушенная палатка с проломом в стене и крыше,
 * потухший костёр с брёвнами, баррикада с мешками и проломом, навес из маскировочной сети на
 * столбах, паутина и кофр с припасами внутри палатки. Цвет палатки, баррикады, мешков и
 * сети подбирается по биому, как у бункера (лес/пустыня/снег); кофр помечается меткой
 * {@link RuinsLoot#RUINS_TAG} и открывает скрытое достижение "ruins_looted".
 *
 * <p>Фича ставится на ровную естественную площадку 9x9 (та же проверка, что у бункера:
 * воздух/растительность на уровне земли и природный грунт под ней; океан, пляж и река
 * отклоняются). Подключена к шагу {@code local_modifications}, редкость - 1 попытка на 40
 * чанков, чтобы заброшенные лагеря встречались реже бункеров.</p>
 */
public class AbandonedCampFeature extends Feature<NoneFeatureConfiguration> {
    private static final int RADIUS = 4;

    public AbandonedCampFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (origin.getY() > level.getMaxBuildHeight() - 8 || origin.getY() < level.getMinBuildHeight() + 2) {
            return false;
        }
        Holder<Biome> biome = level.getBiome(origin);
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER)) {
            return false;
        }
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                BlockState state = level.getBlockState(pos);
                if (!isFree(state) || !isNaturalGround(level.getBlockState(pos.below()))) {
                    return false;
                }
            }
        }
        build(level, origin, colorFor(biome.value()), context.random());
        return true;
    }

    /**
     * Строит лагерь в точке origin (origin - первый воздух над землёй; земля на origin.below()).
     * Публичный статический метод, чтобы аудит мог проверить раскладку и лут без запуска
     * генерации чанков.
     */
    public static void build(WorldGenLevel level, BlockPos origin, int color, RandomSource random) {
        // Палатка на западе: задняя стена (z=-3) и боковая (x=-4) со сломанными секциями.
        for (int x = -4; x <= -1; x++) {
            place(level, origin.offset(x, 0, -3), canvas(color));
            if (x != -2) {
                place(level, origin.offset(x, 1, -3), canvas(color));
            }
        }
        for (int z = -2; z <= 0; z++) {
            place(level, origin.offset(-4, 0, z), canvas(color));
            if (z != -1) {
                place(level, origin.offset(-4, 1, z), canvas(color));
            }
        }
        // Столбы входа.
        place(level, origin.offset(-1, 0, -3), Blocks.OAK_FENCE.defaultBlockState());
        place(level, origin.offset(-1, 0, 0), Blocks.OAK_FENCE.defaultBlockState());
        // Скат крыши: три секции из четырёх, с проломом.
        for (int z = -3; z <= 0; z++) {
            place(level, origin.offset(-4, 2, z), roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P1));
            if (z != -1) {
                place(level, origin.offset(-3, 2, z), roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P2));
            }
            place(level, origin.offset(-2, 2, z), roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P3));
            if (z != -2) {
                place(level, origin.offset(-1, 2, z), roof(color, TentRoofBlock.RampSide.WEST, TentRoofBlock.RampProfile.P3));
            }
        }
        // Потухший костёр в центре и брёвна-сиденья.
        place(level, origin.offset(0, 0, 0),
                Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        place(level, origin.offset(1, 0, 0), Blocks.OAK_LOG.defaultBlockState());
        place(level, origin.offset(0, 0, 1), Blocks.OAK_LOG.defaultBlockState());
        // Баррикада с юга: мешок, две секции, пролом, ещё секция и мешок сбоку.
        place(level, origin.offset(-2, 0, 3), sandbag(color));
        place(level, origin.offset(-1, 0, 3), barricade(color));
        place(level, origin.offset(0, 0, 3), barricadeKc(color));
        place(level, origin.offset(2, 0, 3), barricade(color));
        place(level, origin.offset(3, 0, 2), sandbag(color));
        // Навес из маскировочной сети на столбах на востоке.
        place(level, origin.offset(2, 0, 1), Blocks.OAK_FENCE.defaultBlockState());
        place(level, origin.offset(3, 0, 1), Blocks.OAK_FENCE.defaultBlockState());
        place(level, origin.offset(2, 1, 1), net(color));
        place(level, origin.offset(3, 1, 1), net(color));
        // Паутина в проломах стены/крыши и у баррикады.
        place(level, origin.offset(-2, 1, -3), Blocks.COBWEB.defaultBlockState());
        place(level, origin.offset(-4, 1, -1), Blocks.COBWEB.defaultBlockState());
        place(level, origin.offset(-3, 2, -1), Blocks.COBWEB.defaultBlockState());
        place(level, origin.offset(1, 0, 3), Blocks.COBWEB.defaultBlockState());
        // Трава по краям площадки, где есть грунт.
        for (BlockPos grass : new BlockPos[]{
                origin.offset(0, 0, -4), origin.offset(4, 0, 0),
                origin.offset(0, 0, 4), origin.offset(-4, 0, 3)}) {
            if (level.getBlockState(grass).isAir() && level.getBlockState(grass.below()).is(BlockTags.DIRT)) {
                level.setBlock(grass, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // Кофр развёрнут к проходу, за ним выцветшая подстилка и изголовье.
        place(level, origin.offset(-3, 0, 0), Blocks.SPRUCE_SLAB.defaultBlockState());
        place(level, origin.offset(-3, 0, -1), Blocks.GREEN_CARPET.defaultBlockState());
        BlockPos chestPos = origin.offset(-3, 0, -2);
        if (level.getBlockState(chestPos).canBeReplaced()) {
            level.setBlock(chestPos, Style.CAMP.facing(Direction.EAST), Block.UPDATE_CLIENTS);
            BlockEntity blockEntity = level.getBlockEntity(chestPos);
            if (blockEntity instanceof wSupplyCrateBlockEntity chest) {
                RuinsLoot.fill(chest, random, color);
            }
        }
    }

    private static void place(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).canBeReplaced()) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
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

    private static boolean isFree(BlockState state) {
        return (state.isAir() || state.canBeReplaced()) && state.getFluidState().isEmpty();
    }

    private static boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.SNOW)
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
