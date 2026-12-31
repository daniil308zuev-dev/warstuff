package warstuff.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.client.SafeKeypadScreen;

/** S2C: открыть кодовую панель бронированного сейфа. */
public record SafeKeypadPayload(BlockPos pos, String titleKey) implements CustomPacketPayload {
    public static final Type<SafeKeypadPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "safe_keypad"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SafeKeypadPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SafeKeypadPayload::pos,
                    ByteBufCodecs.STRING_UTF8, SafeKeypadPayload::titleKey,
                    SafeKeypadPayload::new);

    @Override
    public Type<SafeKeypadPayload> type() {
        return TYPE;
    }

    public static void handle(SafeKeypadPayload message, IPayloadContext context) {
        context.enqueueWork(() -> SafeKeypadScreen.show(message.pos(), message.titleKey()));
    }
}
