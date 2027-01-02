package warstuff.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.client.DriverJournal;

public record ConvoyLogPayload(int serial, int distance, String role) implements CustomPacketPayload {
    public static final Type<ConvoyLogPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "convoy_log"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConvoyLogPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, ConvoyLogPayload::serial,
                    ByteBufCodecs.VAR_INT, ConvoyLogPayload::distance,
                    ByteBufCodecs.STRING_UTF8, ConvoyLogPayload::role, ConvoyLogPayload::new);

    @Override public Type<ConvoyLogPayload> type() { return TYPE; }

    public static void handle(ConvoyLogPayload message, IPayloadContext context) {
        context.enqueueWork(() -> DriverJournal.show(message.serial(), message.distance(), message.role()));
    }
}
