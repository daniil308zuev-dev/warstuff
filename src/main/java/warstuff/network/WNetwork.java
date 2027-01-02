package warstuff.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import warstuff.WarStuff;

/** Сетевые сообщения снаряжения WarStuff. */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class WNetwork {
    private WNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(BackpackPayload.TYPE, BackpackPayload.STREAM_CODEC, BackpackPayload::handle);
        event.registrar("1").playToServer(NightVisionPayload.TYPE, NightVisionPayload.STREAM_CODEC, NightVisionPayload::handle);
        event.registrar("1").playToClient(FlashPayload.TYPE, FlashPayload.STREAM_CODEC, FlashPayload::handle);
        event.registrar("1").playToClient(ShakePayload.TYPE, ShakePayload.STREAM_CODEC, ShakePayload::handle);
        event.registrar("1").playToClient(ConvoyLogPayload.TYPE, ConvoyLogPayload.STREAM_CODEC, ConvoyLogPayload::handle);
        event.registrar("1").playToServer(AssemblePayload.TYPE, AssemblePayload.STREAM_CODEC, AssemblePayload::handle);
        event.registrar("1").playToServer(ReconPayload.TYPE, ReconPayload.STREAM_CODEC, ReconPayload::handle);
        event.registrar("1").playToClient(SurveyPayload.TYPE, SurveyPayload.STREAM_CODEC, SurveyPayload::handle);
        event.registrar("1").playToClient(ComplexTerminalPayload.TYPE, ComplexTerminalPayload.STREAM_CODEC, ComplexTerminalPayload::handle);
        event.registrar("1").playToClient(SafeKeypadPayload.TYPE, SafeKeypadPayload.STREAM_CODEC, SafeKeypadPayload::handle);
        event.registrar("1").playToServer(SafeUnlockPayload.TYPE, SafeUnlockPayload.STREAM_CODEC, SafeUnlockPayload::handle);
        event.registrar("1").playToClient(WallMapOpenPayload.TYPE, WallMapOpenPayload.STREAM_CODEC, WallMapOpenPayload::handle);
        event.registrar("1").playToServer(WallMapTargetPayload.TYPE, WallMapTargetPayload.STREAM_CODEC, WallMapTargetPayload::handle);
        event.registrar("1").playToClient(SquadSyncPayload.TYPE, SquadSyncPayload.STREAM_CODEC, SquadSyncPayload::handle);
        event.registrar("1").playToServer(SquadActionPayload.TYPE, SquadActionPayload.STREAM_CODEC, SquadActionPayload::handle);
    }
}
