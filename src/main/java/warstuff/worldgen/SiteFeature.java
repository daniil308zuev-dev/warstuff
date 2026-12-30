package warstuff.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Одна попытка после фильтров размещения, независимо от числа блоков и контейнеров. */
public abstract class SiteFeature extends Feature<NoneFeatureConfiguration> {
    enum Result {
        OK, HEIGHT, BIOME, GROUND, SLOPE, WATER, BLOCKED, ENTRANCE, UNDERGROUND, SUPPORT, TAIL
    }

    @FunctionalInterface
    interface Observer {
        void record(SiteFeature site, BlockPos origin, Result result);
    }

    // Подключается только в отдельном прогоне замеров, до генерации чанков спавна.
    static volatile Observer observer;

    protected SiteFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public final boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!(context.level() instanceof WorldGenRegion region)) {
            return tryPlace(context) == Result.OK;
        }
        BlockPos start = context.origin();
        String selected = SiteLayout.selectType(region.getSeed(), start.getX() >> 4, start.getZ() >> 4);
        if (selected == null || !selected.equals(BuiltInRegistries.FEATURE.getKey(this).getPath())) {
            return false;
        }

        // Только после полной проверки участка tryPlace меняет мир. Для замера
        // учитываем один итог выбора, даже если понадобились соседние точки.
        Heightmap.Types heightmap = switch (selected) {
            case "abandoned_camp", "camp_bunker" -> Heightmap.Types.WORLD_SURFACE_WG;
            case "field_medical_post", "supply_post", "helicopter_wreck" -> Heightmap.Types.OCEAN_FLOOR_WG;
            default -> Heightmap.Types.OCEAN_FLOOR;
        };
        BlockPos pos = start;
        Result result = tryPlace(context);
        int trials = SiteLayout.trials(selected);
        for (int i = 1; i < trials && result != Result.OK; i++) {
            int x = SiteLayout.retryCoord(start.getX(), i);
            int z = SiteLayout.retryCoord(start.getZ(), i >> 1);
            pos = new BlockPos(x, region.getHeight(heightmap, x, z), z);
            result = tryPlace(new FeaturePlaceContext<>(context.topFeature(), region, context.chunkGenerator(),
                    context.random(), pos, context.config()));
        }
        Observer current = observer;
        if (current != null) {
            current.record(this, pos, result);
        }
        if (result != Result.OK && SiteLayout.allowsTruck(selected)) {
            return ConvoyTruckFeature.fallback(region, start);
        }
        return result == Result.OK;
    }

    abstract Result tryPlace(FeaturePlaceContext<NoneFeatureConfiguration> context);
}
