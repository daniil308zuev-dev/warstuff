package warstuff.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.block.WallReconMapBlockEntity;

/** Выбор или снятие следующей общей цели отряда на настенной разведкарте. */
public record WallMapTargetPayload(BlockPos pos, boolean clear, int x, int z, int kind) implements CustomPacketPayload {
    public static final Type<WallMapTargetPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "wall_map_target"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WallMapTargetPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public WallMapTargetPayload decode(RegistryFriendlyByteBuf buf) {
            return new WallMapTargetPayload(
                    BlockPos.STREAM_CODEC.decode(buf),
                    buf.readBoolean(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, WallMapTargetPayload value) {
            BlockPos.STREAM_CODEC.encode(buf, value.pos());
            buf.writeBoolean(value.clear());
            buf.writeVarInt(value.x());
            buf.writeVarInt(value.z());
            buf.writeVarInt(value.kind());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WallMapTargetPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer sp) {
            context.enqueueWork(() -> {
                if (sp.serverLevel().getBlockEntity(payload.pos()) instanceof WallReconMapBlockEntity wm) {
                    wm.setTarget(sp.serverLevel(), sp, payload.clear(), payload.x(), payload.z(), payload.kind());
                }
            });
        }
    }
}
