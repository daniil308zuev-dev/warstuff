package warstuff.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import warstuff.WarStuff;
import warstuff.item.ReconNotes;

public record ReconPayload(int action, int x, int z) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "recon_mark");

    public static final CustomPacketPayload.Type<ReconPayload> TYPE =
            new CustomPacketPayload.Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, ReconPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, ReconPayload::action,
                    ByteBufCodecs.INT, ReconPayload::x,
                    ByteBufCodecs.INT, ReconPayload::z,
                    ReconPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ReconPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ReconNotes.handle(player, payload.action(), payload.x(), payload.z());
        }
    }
}
