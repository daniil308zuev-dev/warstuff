package warstuff.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import warstuff.WarStuff;

/**
 * Сетевые пакеты мода. Пока один: {@link FlashPayload} (экранная вспышка флешбанга).
 * Регистрируется на общей шине, поэтому пакет известен и клиенту, и серверу.
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class WNetwork {
    private WNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(FlashPayload.TYPE, FlashPayload.STREAM_CODEC, FlashPayload::handle);
    }
}
