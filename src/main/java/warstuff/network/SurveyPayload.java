package warstuff.network;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.client.ReconMapView;

/** Only the active reader gets this window, never a list of unexplored locations. */
public record SurveyPayload(UUID id, int x, int z, byte[] terrain) implements CustomPacketPayload {
    public static final int WIDTH = 256, HEIGHT = 192;
    public static final Type<SurveyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "survey"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SurveyPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SurveyPayload::id, ByteBufCodecs.INT, SurveyPayload::x,
            ByteBufCodecs.INT, SurveyPayload::z, ByteBufCodecs.byteArray(WIDTH * HEIGHT), SurveyPayload::terrain,
            SurveyPayload::new);

    @Override
    public Type<SurveyPayload> type() {
        return TYPE;
    }

    public static void handle(SurveyPayload payload, IPayloadContext context) {
        if (payload.terrain.length == WIDTH * HEIGHT) ReconMapView.receive(payload);
    }

    public int sample(int worldX, int worldZ) {
        int col = (worldX - x) >> 1, row = (worldZ - z) >> 1;
        return col < 0 || row < 0 || col >= WIDTH || row >= HEIGHT ? 0 : terrain[row * WIDTH + col] & 255;
    }
}
