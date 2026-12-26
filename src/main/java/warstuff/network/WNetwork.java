package warstuff.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import warstuff.WarStuff;

/** Экранная вспышка и запрос на переключение ПНВ. */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class WNetwork {
    private WNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(NightVisionPayload.TYPE, NightVisionPayload.STREAM_CODEC, NightVisionPayload::handle);
        event.registrar("1").playToClient(FlashPayload.TYPE, FlashPayload.STREAM_CODEC, FlashPayload::handle);
    }
}
