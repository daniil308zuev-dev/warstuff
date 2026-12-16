package warstuff.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.client.FlashOverlay;

/**
 * Пакет сервер -> клиент: сила экранной вспышки флешбанга (0..1).
 *
 * <p>Шлётся только игрокам в радиусе подрыва; сила учитывает расстояние и то, смотрит ли
 * игрок в сторону вспышки. Клиент показывает белую пелену поверх экрана.</p>
 */
public record FlashPayload(float strength) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<FlashPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "flash"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FlashPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, FlashPayload::strength, FlashPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Выполняется на клиенте: запускаем засветку. */
    public static void handle(FlashPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> FlashOverlay.trigger(payload.strength()));
    }
}
