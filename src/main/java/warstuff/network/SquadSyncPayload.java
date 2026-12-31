package warstuff.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.client.SquadSignalHud;

/** S2C: синхронизация радиоканала отряда, состава, активных сигналов и входящих отметок. */
public record SquadSyncPayload(
        boolean openGui,
        int channel,
        boolean acceptSignals,
        List<MemberEntry> members,
        List<SignalEntry> signals,
        List<OfferEntry> offers
) implements CustomPacketPayload {
    public record MemberEntry(UUID id, String name, boolean muted) {}
    public record SignalEntry(UUID id, int kindOrd, String ownerName, BlockPos pos, int remainingSec) {}
    public record OfferEntry(UUID id, String senderName, int kindOrd, int x, int z, boolean lead) {}

    public static final Type<SquadSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "squad_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SquadSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SquadSyncPayload decode(RegistryFriendlyByteBuf buf) {
            boolean open = buf.readBoolean();
            int ch = buf.readVarInt();
            boolean acc = buf.readBoolean();
            int mc = buf.readVarInt();
            List<MemberEntry> members = new ArrayList<>(mc);
            for (int i = 0; i < mc; i++) {
                members.add(new MemberEntry(UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(64), buf.readBoolean()));
            }
            int sc = buf.readVarInt();
            List<SignalEntry> signals = new ArrayList<>(sc);
            for (int i = 0; i < sc; i++) {
                signals.add(new SignalEntry(UUIDUtil.STREAM_CODEC.decode(buf), buf.readVarInt(),
                        buf.readUtf(64), BlockPos.STREAM_CODEC.decode(buf), buf.readVarInt()));
            }
            int oc = buf.readVarInt();
            List<OfferEntry> offers = new ArrayList<>(oc);
            for (int i = 0; i < oc; i++) {
                offers.add(new OfferEntry(UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(64),
                        buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
            }
            return new SquadSyncPayload(open, ch, acc, members, signals, offers);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, SquadSyncPayload value) {
            buf.writeBoolean(value.openGui());
            buf.writeVarInt(value.channel());
            buf.writeBoolean(value.acceptSignals());
            buf.writeVarInt(value.members().size());
            for (var m : value.members()) {
                UUIDUtil.STREAM_CODEC.encode(buf, m.id());
                buf.writeUtf(m.name(), 64);
                buf.writeBoolean(m.muted());
            }
            buf.writeVarInt(value.signals().size());
            for (var s : value.signals()) {
                UUIDUtil.STREAM_CODEC.encode(buf, s.id());
                buf.writeVarInt(s.kindOrd());
                buf.writeUtf(s.ownerName(), 64);
                BlockPos.STREAM_CODEC.encode(buf, s.pos());
                buf.writeVarInt(s.remainingSec());
            }
            buf.writeVarInt(value.offers().size());
            for (var o : value.offers()) {
                UUIDUtil.STREAM_CODEC.encode(buf, o.id());
                buf.writeUtf(o.senderName(), 64);
                buf.writeVarInt(o.kindOrd());
                buf.writeVarInt(o.x());
                buf.writeVarInt(o.z());
                buf.writeBoolean(o.lead());
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SquadSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SquadSignalHud.applySync(payload));
    }
}
