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
        String selected = SitePlanner.of(region.getLevel()).typeAt(start.getX() >> 4, start.getZ() >> 4);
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
        // Второй круг только в лесу: валим деревья на месте будущей постройки и пробуем снова.
        for (int i = 1; i < 2 * SiteLayout.TRIALS && result != Result.OK; i++) {
            if (i == SiteLayout.TRIALS && !CampsiteGround.fellTrees(region, start)) break;
            int x = SiteLayout.retryCoord(start.getX(), i);
            int z = SiteLayout.retryCoord(start.getZ(), i >> 1);
            pos = new BlockPos(x, region.getHeight(heightmap, x, z), z);
            result = tryPlace(new FeaturePlaceContext<>(context.topFeature(), region, context.chunkGenerator(),
                    context.random(), pos, context.config()));
        }
        // Первая цепочка у спавна обещана игроку, поэтому для неё готовим площадку.
        if (result != Result.OK && SitePlanner.of(region.getLevel()).isStarter(start.getX() >> 4, start.getZ() >> 4)
                && CampsiteGround.level(region, start, "military_base".equals(selected) ? 14 : 10)) {
            for (int i = 0; i < SiteLayout.TRIALS && result != Result.OK; i++) {
                // Первая проба точно в середине площадки, дальше обычный обход чанка.
                int x = i == 0 ? (start.getX() & ~15) + 8 : SiteLayout.retryCoord(start.getX(), i);
                int z = i == 0 ? (start.getZ() & ~15) + 8 : SiteLayout.retryCoord(start.getZ(), i >> 1);
                // Карты высот *_WG не знают о выровненной земле.
                pos = new BlockPos(x, region.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
                result = tryPlace(new FeaturePlaceContext<>(context.topFeature(), region, context.chunkGenerator(),
                        context.random(), pos, context.config()));
            }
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
