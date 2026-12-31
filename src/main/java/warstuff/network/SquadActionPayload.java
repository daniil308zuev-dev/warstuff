package warstuff.network;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import warstuff.WarStuff;
import warstuff.coop.SquadRadioState;
import warstuff.item.BinocularsItem;

/** C2S: действия игрока в системе совместной разведки (канал, пинг, SOS, передача отметки, фильтр). */
public record SquadActionPayload(
        int action,
        int arg1,
        int arg2,
        int arg3,
        boolean flag,
        UUID targetId,
        String label
) implements CustomPacketPayload {
    public static final int JOIN = 0;
    public static final int LEAVE = 1;
    public static final int SET_RECEIVE = 2;
    public static final int TOGGLE_MUTE = 3;
    public static final int SEND_SOS = 4;
    public static final int BINOCULAR_PING = 5;
    public static final int SHARE_MARK = 6;
    public static final int ACCEPT_OFFER = 7;
    public static final int DECLINE_OFFER = 8;

    private static final UUID ZERO = new UUID(0L, 0L);

    public static SquadActionPayload join(int channel) {
        return new SquadActionPayload(JOIN, channel, 0, 0, false, ZERO, "");
    }

    public static SquadActionPayload leave() {
        return new SquadActionPayload(LEAVE, 0, 0, 0, false, ZERO, "");
    }

    public static SquadActionPayload setReceive(boolean accept) {
        return new SquadActionPayload(SET_RECEIVE, 0, 0, 0, accept, ZERO, "");
    }

    public static SquadActionPayload toggleMute(UUID memberId, String name) {
        return new SquadActionPayload(TOGGLE_MUTE, 0, 0, 0, false, memberId, name);
    }

    public static SquadActionPayload sendSos() {
        return new SquadActionPayload(SEND_SOS, 0, 0, 0, false, ZERO, "");
    }

    public static SquadActionPayload binocularPing() {
        return new SquadActionPayload(BINOCULAR_PING, 0, 0, 0, false, ZERO, "");
    }

    public static SquadActionPayload shareMark(int kindOrd, int x, int z, boolean lead) {
        return new SquadActionPayload(SHARE_MARK, kindOrd, x, z, lead, ZERO, "");
    }

    public static SquadActionPayload respondOffer(UUID offerId, boolean accept) {
        return new SquadActionPayload(accept ? ACCEPT_OFFER : DECLINE_OFFER, 0, 0, 0, accept, offerId, "");
    }

    public static final Type<SquadActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "squad_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SquadActionPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SquadActionPayload decode(RegistryFriendlyByteBuf buf) {
            return new SquadActionPayload(
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readBoolean(), UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(64));
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, SquadActionPayload value) {
            buf.writeVarInt(value.action());
            buf.writeVarInt(value.arg1());
            buf.writeVarInt(value.arg2());
            buf.writeVarInt(value.arg3());
            buf.writeBoolean(value.flag());
            UUIDUtil.STREAM_CODEC.encode(buf, value.targetId());
            buf.writeUtf(value.label(), 64);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SquadActionPayload p, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer sp)) return;
        context.enqueueWork(() -> {
            if (!sp.isAlive() || sp.isSpectator()) return;
            ServerLevel level = sp.serverLevel();
            SquadRadioState state = SquadRadioState.get(level);
            switch (p.action()) {
                case JOIN -> state.joinChannel(level, sp, p.arg1());
                case LEAVE -> state.leaveChannel(level, sp);
                case SET_RECEIVE -> state.setAcceptSignals(level, sp, p.flag());
                case TOGGLE_MUTE -> state.toggleMute(level, sp, p.targetId(), p.label());
                case SEND_SOS -> state.sendDistressSos(level, sp);
                case BINOCULAR_PING -> handleBinocularPing(level, sp, state);
                case SHARE_MARK -> state.shareMark(level, sp, p.arg1(), p.arg2(), p.arg3(), p.flag(), null);
                case ACCEPT_OFFER -> state.respondOffer(level, sp, p.targetId(), true);
                case DECLINE_OFFER -> state.respondOffer(level, sp, p.targetId(), false);
            }
        });
    }

    private static void handleBinocularPing(ServerLevel level, ServerPlayer sp, SquadRadioState state) {
        if (!(sp.getUseItem().getItem() instanceof BinocularsItem)) return;
        var from = sp.getEyePosition();
        var to = from.add(sp.getLookAngle().scale(256.0));
        BlockPos end = BlockGetter.traverseBlocks(from, to, level, (world, pos) ->
                world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                        ? pos.immutable() : null, world -> null);
        if (end != null) {
            to = new AABB(end).clip(from, to).orElse(from).subtract(sp.getLookAngle().scale(0.001));
        }
        var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, sp));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        state.sendBinocularPing(level, sp, hit.getBlockPos());
    }
}
