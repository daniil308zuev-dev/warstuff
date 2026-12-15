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
import warstuff.entity.EntityGrenade;
import warstuff.weapon.EntityBullet;

/**
 * Сущности мода.
 *
 * <p>1.7.10 регистрировал только пулю ({@code registerModEntity(EntityBullet, "wM32Bullet", 1, ..., 120, 3, true)}),
 * а бомба, динамит и граната существовали без регистрации — в одиночной игре это работало, в
 * сетевой нет. В 1.21.1 без {@link EntityType} сущность не создать, поэтому зарегистрированы все
 * четыре; параметры пули взяты из оригинала (радиус 120, интервал 3).</p>
 */
public final class WEntities {
    /**
     * Все типы сущностей мода. Клиент вешает рендерер на каждый элемент списка, чтобы
     * «забыть» про тип было невозможно: сущность без рендерера роняет клиент.
     */
    public static final List<DeferredHolder<EntityType<?>, ? extends EntityType<?>>> ALL = new ArrayList<>();

    public static DeferredHolder<EntityType<?>, EntityType<EntityBomb>> BOMB;
    public static DeferredHolder<EntityType<?>, EntityType<EntityDynamite>> DYNAMITE;
    public static DeferredHolder<EntityType<?>, EntityType<EntityGrenade>> GRENADE;
    public static DeferredHolder<EntityType<?>, EntityType<EntityBullet>> BULLET;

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
        // 1.7.10 trackingRange=120 блоков; в 1.21.1 clientTrackingRange измеряется в чанках
        // (8 чанков = 128 блоков — ближайшее к оригиналу), updateInterval=3 как в оригинале.
        BULLET = register("bullet", EntityType.Builder.<EntityBullet>of(EntityBullet::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(8)
                .updateInterval(3));
    }

    private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        DeferredHolder<EntityType<?>, EntityType<T>> holder =
                WarStuff.ENTITY_TYPES.register(name, () -> builder.build(WarStuff.MOD_ID + ":" + name));
        ALL.add(holder);
        return holder;
    }
}
