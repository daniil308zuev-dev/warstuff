package warstuff.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.item.BackpackItem;

/** Клиент посылает только запрос. Слоты и их содержимое выбирает сервер. */
public record BackpackPayload() implements CustomPacketPayload {
    public static final BackpackPayload INSTANCE = new BackpackPayload();
    public static final Type<BackpackPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "open_backpack"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BackpackPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<BackpackPayload> type() {
        return TYPE;
    }

    public static void handle(BackpackPayload payload, IPayloadContext context) {
        BackpackItem.openWorn(context.player());
    }
}
