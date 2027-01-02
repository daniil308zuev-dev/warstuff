package warstuff.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.block.ComplexSafeBlockEntity;

/** C2S: отправить введённый 4-значный PIN-код для разблокировки сейфа. */
public record SafeUnlockPayload(BlockPos pos, String code) implements CustomPacketPayload {
    public static final Type<SafeUnlockPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "safe_unlock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SafeUnlockPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SafeUnlockPayload::pos,
                    ByteBufCodecs.STRING_UTF8, SafeUnlockPayload::code,
                    SafeUnlockPayload::new);

    @Override
    public Type<SafeUnlockPayload> type() {
        return TYPE;
    }

    public static void handle(SafeUnlockPayload message, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp
                    && sp.serverLevel().isLoaded(message.pos())
                    && sp.serverLevel().getBlockEntity(message.pos()) instanceof ComplexSafeBlockEntity safe) {
                safe.tryUnlock(sp, message.code());
            }
        });
    }
}
