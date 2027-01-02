package warstuff.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;
import warstuff.worldgen.AbandonedCampFeature;
import warstuff.worldgen.CampBunkerFeature;
import warstuff.worldgen.CheckpointFeature;
import warstuff.worldgen.MilitaryBaseFeature;
import warstuff.worldgen.FieldMedicalPostFeature;
import warstuff.worldgen.HelicopterWreckFeature;
import warstuff.worldgen.RadioTowerFeature;
import warstuff.worldgen.SupplyPostFeature;
import warstuff.worldgen.UndergroundComplexFeature;

/**
 * Мировые фичи WarStuff.
 *
 * Постройки и обломки подключаются к биомам через свои biome_modifier.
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
    public static final DeferredHolder<Feature<?>, HelicopterWreckFeature> HELICOPTER_WRECK =
            FEATURES.register("helicopter_wreck", () -> new HelicopterWreckFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, CheckpointFeature> CHECKPOINT =
            FEATURES.register("checkpoint", () -> new CheckpointFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, MilitaryBaseFeature> MILITARY_BASE =
            FEATURES.register("military_base", () -> new MilitaryBaseFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, RadioTowerFeature> RADIO_TOWER =
            FEATURES.register("radio_tower", () -> new RadioTowerFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, UndergroundComplexFeature> UNDERGROUND_COMPLEX =
            FEATURES.register("underground_complex", () -> new UndergroundComplexFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, warstuff.worldgen.ConvoyTruckFeature> CONVOY_TRUCK =
            FEATURES.register("convoy_truck", () -> new warstuff.worldgen.ConvoyTruckFeature());

    public static final DeferredHolder<Feature<?>, warstuff.worldgen.ConvoyTruckFeature> ABANDONED_CONVOY =
            FEATURES.register("abandoned_convoy", () -> new warstuff.worldgen.ConvoyTruckFeature(warstuff.item.ConvoyLog.Role.COMMANDER));
    public static final DeferredHolder<Feature<?>, warstuff.worldgen.ConvoyTruckFeature> SIGNAL_VAN =
            FEATURES.register("signal_van", () -> new warstuff.worldgen.ConvoyTruckFeature(warstuff.item.ConvoyLog.Role.SIGNAL));
    public static final DeferredHolder<Feature<?>, warstuff.worldgen.ConvoyTruckFeature> OBSERVATION_POST =
            FEATURES.register("observation_post", () -> new warstuff.worldgen.ConvoyTruckFeature(warstuff.item.ConvoyLog.Role.SCOUT));

    private WFeatures() {
    }
}
