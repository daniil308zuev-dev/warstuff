package warstuff.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;
import warstuff.worldgen.CampBunkerFeature;
import warstuff.worldgen.AbandonedCampFeature;

/**
 * Мировые фичи WarStuff.
 *
 * <p>Зарегистрированы две фичи: {@code warstuff:camp_bunker} (замаскированный бункер, 1
 * попытка на 30 чанков) и {@code warstuff:abandoned_camp} (заброшенный лагерь, 1 попытка на
 * 40 чанков). Обе подключаются к биомам через biome_modifier
 * {@code data/warstuff/neoforge/biome_modifier/add_camp_bunker.json} /
 * {@code add_abandoned_camp.json} на шаге {@code local_modifications} (чтобы фичи работали и
 * в плоских мирах с включёнными фичами) и свои placed_feature.</p>
 */
public final class WFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, WarStuff.MOD_ID);

    public static final DeferredHolder<Feature<?>, CampBunkerFeature> CAMP_BUNKER =
            FEATURES.register("camp_bunker", () -> new CampBunkerFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, AbandonedCampFeature> ABANDONED_CAMP =
            FEATURES.register("abandoned_camp", () -> new AbandonedCampFeature(NoneFeatureConfiguration.CODEC));

    private WFeatures() {
    }
}
