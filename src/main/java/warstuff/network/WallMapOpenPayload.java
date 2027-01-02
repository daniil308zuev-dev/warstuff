package warstuff.network;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.client.WallReconMapScreen;

/** Открывает интерактивный экран настенной разведкарты на клиенте (без влияния на достижения). */
public record WallMapOpenPayload(
        BlockPos pos,
        UUID boardId,
        CompoundTag mapTag,
        boolean hasTarget,
        int targetX,
        int targetZ,
        int targetKind
) implements CustomPacketPayload {
    public static final Type<WallMapOpenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "wall_map_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WallMapOpenPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public WallMapOpenPayload decode(RegistryFriendlyByteBuf buf) {
            BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
            UUID id = UUIDUtil.STREAM_CODEC.decode(buf);
            CompoundTag tag = ByteBufCodecs.COMPOUND_TAG.decode(buf);
            boolean has = buf.readBoolean();
            int tx = buf.readVarInt();
            int tz = buf.readVarInt();
            int kind = buf.readVarInt();
            return new WallMapOpenPayload(pos, id, tag, has, tx, tz, kind);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, WallMapOpenPayload value) {
            BlockPos.STREAM_CODEC.encode(buf, value.pos());
            UUIDUtil.STREAM_CODEC.encode(buf, value.boardId());
            ByteBufCodecs.COMPOUND_TAG.encode(buf, value.mapTag());
            buf.writeBoolean(value.hasTarget());
            buf.writeVarInt(value.targetX());
            buf.writeVarInt(value.targetZ());
            buf.writeVarInt(value.targetKind());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WallMapOpenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WallReconMapScreen.open(payload));
    }
}
