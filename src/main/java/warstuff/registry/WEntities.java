package warstuff.registry;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import warstuff.WarStuff;
import warstuff.entity.EntityBomb;
import warstuff.entity.EntityDynamite;
import warstuff.entity.EntityFlashbang;
import warstuff.entity.EntityGrenade;
import warstuff.entity.EntityMolotov;
import warstuff.entity.EntitySmokeGrenade;
import warstuff.entity.EntityThrownKnife;
import warstuff.entity.EntitySignalFlare;
import warstuff.entity.EntitySupplyDrop;
import warstuff.entity.EntityPlaneShadow;

/**
 * Сущности мода.
 *
 * <p>1.7.10 регистрировал только пулю M32, а бомба, динамит и граната существовали без
 * регистрации. В 1.21.1 без {@link EntityType} сущность не создать, поэтому бомба, динамит и
 * граната зарегистрированы. Пуля M32 удалена из мода вместе со стволом и патроном (не нужны).</p>
 */
public final class WEntities {
    /**
     * Все типы сущностей мода (для учёта и логов). Рендереры клиент регистрирует вручную в
     * {@code ClientSetup.registerRenderers}; новый тип там нужно добавить обязательно, иначе
     * сущность без рендерера уронит клиент.
     */
    public static final List<DeferredHolder<EntityType<?>, ? extends EntityType<?>>> ALL = new ArrayList<>();

    public static DeferredHolder<EntityType<?>, EntityType<EntityBomb>> BOMB;
    public static DeferredHolder<EntityType<?>, EntityType<EntityDynamite>> DYNAMITE;
    public static DeferredHolder<EntityType<?>, EntityType<EntityGrenade>> GRENADE;
    public static DeferredHolder<EntityType<?>, EntityType<EntityMolotov>> MOLOTOV;
    public static DeferredHolder<EntityType<?>, EntityType<EntitySmokeGrenade>> SMOKE_GRENADE;
    public static DeferredHolder<EntityType<?>, EntityType<EntityFlashbang>> FLASHBANG;
    public static DeferredHolder<EntityType<?>, EntityType<EntityThrownKnife>> THROWN_KNIFE;
    public static DeferredHolder<EntityType<?>, EntityType<EntitySignalFlare>> SIGNAL_FLARE;
    public static DeferredHolder<EntityType<?>, EntityType<EntitySupplyDrop>> SUPPLY_DROP;
    public static DeferredHolder<EntityType<?>, EntityType<EntityPlaneShadow>> PLANE_SHADOW;

    private WEntities() {
    }

    public static void init() {
        BOMB = register("bomb", EntityType.Builder.<EntityBomb>of(EntityBomb::new, MobCategory.MISC)
                .sized(0.2F, 0.2F)
                .clientTrackingRange(4)
                .updateInterval(10));
        DYNAMITE = register("dynamite", EntityType.Builder.<EntityDynamite>of(EntityDynamite::new, MobCategory.MISC)
                .sized(0.2F, 0.2F)
                .clientTrackingRange(4)
                .updateInterval(10));
        GRENADE = register("grenade", EntityType.Builder.<EntityGrenade>of(EntityGrenade::new, MobCategory.MISC)
                .sized(0.2F, 0.2F)
                .clientTrackingRange(4)
                .updateInterval(10));
        MOLOTOV = register("molotov", EntityType.Builder.<EntityMolotov>of(EntityMolotov::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(4)
                .updateInterval(4));
        SMOKE_GRENADE = register("smokegrenade", EntityType.Builder.<EntitySmokeGrenade>of(EntitySmokeGrenade::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(64)
                .updateInterval(2));
        FLASHBANG = register("flashbang", EntityType.Builder.<EntityFlashbang>of(EntityFlashbang::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(64)
                .updateInterval(4));
        THROWN_KNIFE = register("thrown_knife", EntityType.Builder.<EntityThrownKnife>of(EntityThrownKnife::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(4)
                .updateInterval(10));
        SIGNAL_FLARE = register("signal_flare", EntityType.Builder.<EntitySignalFlare>of(EntitySignalFlare::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(64)
                .updateInterval(2));
        SUPPLY_DROP = register("supply_drop", EntityType.Builder.<EntitySupplyDrop>of(EntitySupplyDrop::new, MobCategory.MISC)
                .sized(0.7F, 0.7F)
                .clientTrackingRange(64)
                .updateInterval(2));
        // Тень самолёта-сбросчика (3.1): летит примерно в 100 блоках над игроком, поэтому
        // радиус трекинга 16 чанков и обновление каждый тик; рендерер рисует силуэт
        // самолёта на облачной подложке (квад 28x28, бокс для фрустум-отсечения 20x1).
        PLANE_SHADOW = register("plane_shadow", EntityType.Builder.<EntityPlaneShadow>of(EntityPlaneShadow::new, MobCategory.MISC)
                .sized(20.0F, 1.0F)
                .clientTrackingRange(16)
                .updateInterval(1));
    }

    private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        DeferredHolder<EntityType<?>, EntityType<T>> holder =
                WarStuff.ENTITY_TYPES.register(name, () -> builder.build(WarStuff.MOD_ID + ":" + name));
        ALL.add(holder);
        return holder;
    }
}
