package warstuff.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;
import warstuff.worldgen.AbandonedCampFeature;
import warstuff.worldgen.CampBunkerFeature;
import warstuff.worldgen.FieldMedicalPostFeature;
import warstuff.worldgen.SupplyPostFeature;

/**
 * Мировые фичи WarStuff.
 *
 * Бункер, заброшенный лагерь, медпункт и пост снабжения подключаются к биомам
 * через свои biome_modifier на шаге local_modifications.
 */
public final class WFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, WarStuff.MOD_ID);

    public static final DeferredHolder<Feature<?>, CampBunkerFeature> CAMP_BUNKER =
            FEATURES.register("camp_bunker", () -> new CampBunkerFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, AbandonedCampFeature> ABANDONED_CAMP =
            FEATURES.register("abandoned_camp", () -> new AbandonedCampFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, FieldMedicalPostFeature> FIELD_MEDICAL_POST =
            FEATURES.register("field_medical_post", () -> new FieldMedicalPostFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, SupplyPostFeature> SUPPLY_POST =
            FEATURES.register("supply_post", () -> new SupplyPostFeature(NoneFeatureConfiguration.CODEC));

    private WFeatures() {
    }
}
