package warstuff.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;

/** Сервер определяет состояние, заряд и предмет по экипировке отправителя. */
public record NightVisionPayload() implements CustomPacketPayload {
    public static final NightVisionPayload INSTANCE = new NightVisionPayload();

    public static final CustomPacketPayload.Type<NightVisionPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "night_vision_toggle"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NightVisionPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(NightVisionPayload payload, IPayloadContext context) {
        if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
            warstuff.item.NightVisionItem.toggle(player);
        }
    }
}
