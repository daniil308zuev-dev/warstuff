package warstuff.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.client.ComplexTerminalScreen;

/** S2C: открыть экран работающего терминала подземного комплекса. */
public record ComplexTerminalPayload(boolean command, String safeCode, boolean intelSynced)
        implements CustomPacketPayload {
    public static final Type<ComplexTerminalPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "complex_terminal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComplexTerminalPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL, ComplexTerminalPayload::command,
                    ByteBufCodecs.STRING_UTF8, ComplexTerminalPayload::safeCode,
                    ByteBufCodecs.BOOL, ComplexTerminalPayload::intelSynced,
                    ComplexTerminalPayload::new);

    @Override
    public Type<ComplexTerminalPayload> type() {
        return TYPE;
    }

    public static void handle(ComplexTerminalPayload message, IPayloadContext context) {
        context.enqueueWork(() -> ComplexTerminalScreen.show(message.command(), message.safeCode(), message.intelSynced()));
    }
}
