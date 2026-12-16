package warstuff.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;
import warstuff.worldgen.CampBunkerFeature;

/**
 * Мировые фичи WarStuff.
 *
 * <p>Зарегистрирована одна фича {@code warstuff:camp_bunker}: генерация замаскированного
 * бункера в мире. Подключается к биомам через biome_modifier
 * {@code data/warstuff/neoforge/biome_modifier/add_camp_bunker.json} (шаг
 * {@code local_modifications}, чтобы фича работала и в плоских мирах с включёнными
 * фичами) и placed_feature {@code data/warstuff/worldgen/placed_feature/camp_bunker.json}
 * (редкость 1 попытка на 30 чанков).</p>
 */
public final class WFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, WarStuff.MOD_ID);

    public static final DeferredHolder<Feature<?>, CampBunkerFeature> CAMP_BUNKER =
            FEATURES.register("camp_bunker", () -> new CampBunkerFeature(NoneFeatureConfiguration.CODEC));

    private WFeatures() {
    }
}
