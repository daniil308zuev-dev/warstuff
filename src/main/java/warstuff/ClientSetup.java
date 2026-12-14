package warstuff;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import warstuff.client.RenderInvisible;
import warstuff.registry.WEntities;

/**
 * Клиентская регистрация рендереров (в 1.7.10 — {@code ClientProxy.registerRenderers}).
 *
 * <p>Рендерер вешается на <b>каждый</b> зарегистрированный тип сущности из {@link WEntities#ALL},
 * а не на конкретный: сущность без рендерера в 1.21.1 роняет клиент при попытке её отрисовать,
 * и однажды это уже случилось с гранатой.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        WEntities.ALL.forEach(holder -> registerInvisible(event, holder.get()));
        WarStuff.LOGGER.info("WarStuff: рендереры зарегистрированы для {} типов сущностей", WEntities.ALL.size());
    }

    private static <T extends Entity> void registerInvisible(EntityRenderersEvent.RegisterRenderers event, EntityType<T> type) {
        event.registerEntityRenderer(type, RenderInvisible::new);
    }
}
