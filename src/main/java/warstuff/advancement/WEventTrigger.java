package warstuff.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

/**
 * Универсальный триггер достижений WarStuff (2.9): {@code warstuff:event}.
 *
 * <p>Условия в JSON: {@code event} (обязательное имя события) и {@code detail} (необязательная
 * деталь, например тип лагеря или вид взрывчатки). Если {@code detail} не задан, подходит
 * любое значение детали - так сделаны достижения «развернуть любой лагерь» или «подорвать
 * любую взрывчатку». События шлёт сам мод через {@link warstuff.registry.WTriggers}.</p>
 */
public class WEventTrigger extends SimpleCriterionTrigger<WEventTrigger.TriggerInstance> {
    public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
            Codec.STRING.fieldOf("event").forGetter(TriggerInstance::event),
            Codec.STRING.optionalFieldOf("detail").forGetter(TriggerInstance::detail)
    ).apply(instance, TriggerInstance::new));

    @Override
    public Codec<TriggerInstance> codec() {
        return CODEC;
    }

    /** Событие без детали: подходит критерий как без detail, так и с любым detail. */
    public void trigger(ServerPlayer player, String event) {
        this.trigger(player, instance -> instance.matches(event, ""));
    }

    /** Событие с деталью: подходит критерий без detail или с точно такой же detail. */
    public void trigger(ServerPlayer player, String event, String detail) {
        this.trigger(player, instance -> instance.matches(event, detail));
    }

    public record TriggerInstance(Optional<ContextAwarePredicate> player, String event,
            Optional<String> detail) implements SimpleCriterionTrigger.SimpleInstance {
        public boolean matches(String event, String detail) {
            return this.event.equals(event) && (this.detail.isEmpty() || this.detail.get().equals(detail));
        }
    }
}
