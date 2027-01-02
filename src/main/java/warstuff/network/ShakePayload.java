package warstuff.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.client.CameraShake;

/** Пакет сервер -> клиент: сила тряски камеры (0..1) с учётом расстояния до взрыва. */
public record ShakePayload(float strength) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ShakePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "shake"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShakePayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, ShakePayload::strength, ShakePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Отправляет тряску всем, кто ближе {@code reach} блоков; к краю она сходит на нет. */
    public static void send(ServerLevel level, Vec3 center, double reach, float strength) {
        for (ServerPlayer player : level.players()) {
            double near = 1 - player.getEyePosition().distanceTo(center) / reach;
            // У игрока самопроверки нет сетевого соединения.
            if (near > 0.03 && player.connection != null
                    && player.connection.hasChannel(TYPE)) {
                PacketDistributor.sendToPlayer(player, new ShakePayload((float) (strength * near)));
            }
        }
    }

    public static void handle(ShakePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> CameraShake.add(payload.strength()));
    }
}
