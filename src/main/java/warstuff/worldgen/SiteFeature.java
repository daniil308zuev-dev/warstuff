package warstuff.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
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
        Result result = tryPlace(context);
        Observer current = observer;
        if (current != null && context.level() instanceof WorldGenRegion) {
            current.record(this, context.origin(), result);
        }
        return result == Result.OK;
    }

    abstract Result tryPlace(FeaturePlaceContext<NoneFeatureConfiguration> context);
}
