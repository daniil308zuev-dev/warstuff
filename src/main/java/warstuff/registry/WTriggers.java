package warstuff.registry;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;
import warstuff.advancement.WEventTrigger;

/**
 * Триггеры достижений WarStuff (2.9).
 *
 * <p>Зарегистрирован один общий триггер {@code warstuff:event}; конкретное событие и деталь
 * передаются строкой в {@link #fire}. Счётчики срабатываний нужны аудиту: он проверяет, что
 * игровые хуки действительно дошли до триггеров.</p>
 */
public final class WTriggers {
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, WarStuff.MOD_ID);

    public static final DeferredHolder<CriterionTrigger<?>, WEventTrigger> EVENT =
            TRIGGERS.register("event", WEventTrigger::new);

    private static final Map<String, AtomicInteger> FIRED = new ConcurrentHashMap<>();

    private WTriggers() {
    }

    /** Отправить событие от сущности (игрока); не-игроки игнорируются. */
    public static void fire(Entity entity, String event) {
        if (entity instanceof ServerPlayer player) {
            fire(player, event);
        }
    }

    /** Отправить событие с деталью от сущности (игрока); не-игроки игнорируются. */
    public static void fire(Entity entity, String event, String detail) {
        if (entity instanceof ServerPlayer player) {
            fire(player, event, detail);
        }
    }

    public static void fire(ServerPlayer player, String event) {
        EVENT.get().trigger(player, event);
        count(event);
    }

    public static void fire(ServerPlayer player, String event, String detail) {
        EVENT.get().trigger(player, event, detail);
        count(event + ":" + detail);
        count(event);
    }

    private static void count(String key) {
        FIRED.computeIfAbsent(key, ignored -> new AtomicInteger()).incrementAndGet();
    }

    /** Сколько раз сработало событие (или пара «событие:деталь») - для аудита. */
    public static int fired(String key) {
        AtomicInteger counter = FIRED.get(key);
        return counter == null ? 0 : counter.get();
    }
}
