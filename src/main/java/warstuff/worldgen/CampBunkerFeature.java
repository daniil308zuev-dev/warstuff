package warstuff.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import warstuff.block.CampStructures;

/**
 * Генерация замаскированного бункера в мире (2.5).
 *
 * <p>Бункер-ящик нельзя скрафтить: предмет доступен только в креативе, а в обычном мире
 * такие бункеры встречаются как находки. Фича выбирает ровную естественную площадку 9x9
 * (не океан, не пляж, не река, без воды и построек), подбирает цвет камуфляжа по биому
 * (лес/пустыня/снег) и выбирает жилую или складскую раскладку вместе с лутом в
 * сундуке. В {@code CampData} такой бункер не записывается: это постоянная постройка мира,
 * свернуть её нельзя (в отличие от лагеря, развёрнутого из ящика).</p>
 *
 * <p>В низких мирах (например, суперфлэт с землёй на y=-60) пол бункера не помещается над
 * бедроком: тогда бункер поднимается на нужную высоту, а по краю площадки насыпается
 * земляное основание. Фича подключена к шагу {@code local_modifications}: плоские миры
 * пропускают шаг {@code surface_structures}, а при {@code features=true} шаг
 * {@code local_modifications} выполняется (классический суперфлэт с {@code features=false}
 * биомные фичи не запускает вовсе).</p>
 */
public class CampBunkerFeature extends Feature<NoneFeatureConfiguration> {
    /** Половина стороны площадки: маскировка 9x9, под ней комната 7x7. */
    private static final int RADIUS = 4;

    public CampBunkerFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();

        if (origin.getY() > level.getMaxBuildHeight() - 10) {
            return false;
        }
        Holder<Biome> biome = level.getBiome(origin);
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER)) {
            return false;
        }

        // Ровная естественная площадка 9x9: на уровне земли - воздух/трава без воды, под ней -
        // природный грунт. Так бункер не повиснет на склоне, не уйдёт под воду и не снесёт
        // чужую постройку (любой твёрдый блок на площадке отклоняет генерацию).
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                BlockPos p = origin.offset(x, 0, z);
                BlockState state = level.getBlockState(p);
                if (!isFree(state) || !isNaturalGround(level.getBlockState(p.below()))) {
                    return false;
                }
            }
        }

        // В низких мирах (например, суперфлэт с землёй на y=-60) пол бункера (dy=-6) не
        // помещается над бедроком. Тогда поднимаем постройку на нужную высоту и насыпаем
        // земляное основание по краю площадки, чтобы маскировка и трава снаружи легли на грунт.
        int lift = Math.max(0, level.getMinBuildHeight() + 6 - origin.getY());
        if (lift > 8) {
            return false;
        }
        BlockPos buildOrigin = origin.above(lift);
        if (lift > 0) {
            for (int x = -RADIUS; x <= RADIUS; x++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    if (Math.abs(x) != RADIUS && Math.abs(z) != RADIUS) {
                        continue;
                    }
                    for (int dy = -lift; dy <= -1; dy++) {
                        BlockState fill = dy == -1
                                ? Blocks.GRASS_BLOCK.defaultBlockState()
                                : Blocks.DIRT.defaultBlockState();
                        level.setBlock(buildOrigin.offset(x, dy, z), fill, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        int color = colorFor(biome.value());
        CampStructures.Layout layout = context.random().nextBoolean()
                ? CampStructures.Layout.FIELD : CampStructures.Layout.SUPPLY;
        CampStructures.placeGenerated(level, buildOrigin, color, layout);
        return true;
    }

    /** Свободное место: воздух или заменяемая растительность/снег, но не вода. */
    private static boolean isFree(BlockState state) {
        return (state.isAir() || state.canBeReplaced()) && state.getFluidState().isEmpty();
    }

    /** Природный грунт под бункером: земля, песок, снег, камень, галька, терракота. */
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

    /** Цвет камуфляжа по биому: 1 - пустыня/саванна/бэдленды, 2 - снег, 0 - лес/луга. */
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
