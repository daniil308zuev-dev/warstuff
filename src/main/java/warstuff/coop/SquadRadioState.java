package warstuff.coop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import warstuff.WarStuff;
import warstuff.item.ReconIntel;
import warstuff.item.ReconNotes;
import warstuff.item.ReconNotes.Kind;
import warstuff.network.SquadSyncPayload;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;

/**
 * Серверное состояние совместной разведки (4.3.0):
 * радиоканалы отряда (1..99), личные настройки приёма и чёрный список отправителей,
 * временные сигналы бинокля (45 с), вызовы помощи SOS (60 с), переносные маячки
 * и передача выбранных отметок по подтверждению получателя.
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class SquadRadioState extends SavedData {
    private static final String DATA_NAME = "warstuff_squad_radio";
    public static final int MAX_CHANNEL = 99;
    public static final int PING_DURATION_TICKS = 900;  // 45 сек
    public static final int SOS_DURATION_TICKS = 1200;  // 60 сек
    public static final int OFFER_DURATION_TICKS = 2400; // 120 сек

    private static final Factory<SquadRadioState> FACTORY =
            new Factory<>(SquadRadioState::new, SquadRadioState::load);

    public enum SignalKind {
        BINOCULARS_PING,
        DISTRESS_SOS,
        PORTABLE_BEACON;

        public static SignalKind byOrdinal(int ord) {
            SignalKind[] vals = values();
            return ord >= 0 && ord < vals.length ? vals[ord] : BINOCULARS_PING;
        }
    }

    public record Signal(UUID id, SignalKind kind, int channel, UUID owner, String ownerName,
                         BlockPos pos, long expiresAtTick) {
        public boolean isTemporary() {
            return kind != SignalKind.PORTABLE_BEACON;
        }
    }

    public record SharedMarkOffer(UUID id, int channel, UUID sender, String senderName,
                                  int kindOrd, int x, int z, boolean lead, long expiresAtTick) {
    }

    public static final class MemberPrefs {
        public int channel;
        public boolean acceptSignals = true;
        public final Set<UUID> muted = new HashSet<>();
    }

    private final Map<UUID, MemberPrefs> members = new HashMap<>();
    private final List<Signal> signals = new ArrayList<>();
    private final Map<UUID, List<SharedMarkOffer>> offers = new HashMap<>();

    public static SquadRadioState get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    private MemberPrefs prefs(UUID playerId) {
        return members.computeIfAbsent(playerId, k -> new MemberPrefs());
    }

    public int channelOf(UUID playerId) {
        MemberPrefs p = members.get(playerId);
        return p == null ? 0 : p.channel;
    }

    public boolean acceptsSignals(UUID playerId) {
        MemberPrefs p = members.get(playerId);
        return p == null || p.acceptSignals;
    }

    public boolean isMuted(UUID receiverId, UUID senderId) {
        MemberPrefs p = members.get(receiverId);
        return p != null && p.muted.contains(senderId);
    }

    /** Может ли {@code receiverId} принять сигнал от {@code senderId}. */
    public boolean canReceiveFrom(UUID receiverId, UUID senderId, int signalChannel) {
        if (signalChannel <= 0) return false;
        MemberPrefs r = members.get(receiverId);
        if (r == null || r.channel != signalChannel) return false;
        if (receiverId.equals(senderId)) return true;
        return r.acceptSignals && !r.muted.contains(senderId);
    }

    public List<Signal> visibleSignalsFor(UUID playerId, long now) {
        MemberPrefs r = members.get(playerId);
        if (r == null || r.channel <= 0) return List.of();
        List<Signal> out = new ArrayList<>();
        for (Signal s : signals) {
            if (s.expiresAtTick() > 0 && now >= s.expiresAtTick()) continue;
            if (canReceiveFrom(playerId, s.owner(), s.channel())) {
                out.add(s);
            }
        }
        return out;
    }

    public List<SharedMarkOffer> pendingOffersFor(UUID playerId, long now) {
        List<SharedMarkOffer> list = offers.get(playerId);
        if (list == null || list.isEmpty()) return List.of();
        List<SharedMarkOffer> out = new ArrayList<>();
        for (SharedMarkOffer o : list) {
            if (now < o.expiresAtTick() && canReceiveFrom(playerId, o.sender(), o.channel())) {
                out.add(o);
            }
        }
        return out;
    }

    public int totalSignalsCount() {
        return signals.size();
    }

    public static String fmtCh(int ch) {
        return String.format(Locale.ROOT, "%02d", Math.max(0, Math.min(MAX_CHANNEL, ch)));
    }

    // ==================== ДЕЙСТВИЯ ОТРЯДА ====================

    public void joinChannel(ServerLevel level, ServerPlayer player, int channel) {
        int clamped = Math.max(0, Math.min(MAX_CHANNEL, channel));
        if (clamped == 0) {
            leaveChannel(level, player);
            return;
        }
        MemberPrefs p = prefs(player.getUUID());
        int prev = p.channel;
        if (prev != clamped) {
            clearPlayerTemporarySignals(player.getUUID());
            offers.remove(player.getUUID());
            p.channel = clamped;
            setDirty();
        }
        player.displayClientMessage(Component.translatable("message.warstuff.squad.joined", fmtCh(clamped))
                .withStyle(ChatFormatting.GREEN), true);
        player.playNotifySound(WSounds.RADIO_PING.get(), SoundSource.PLAYERS, 0.45F, 1.15F);
        syncChannel(level, prev);
        syncChannel(level, clamped);
        syncPlayer(level, player, false);
    }

    /** Выход из группы: очищает временные сигналы игрока, отключает его маячки от старого канала и сбрасывает входящие. */
    public void leaveChannel(ServerLevel level, ServerPlayer player) {
        MemberPrefs p = prefs(player.getUUID());
        int oldCh = p.channel;
        p.channel = 0;
        clearPlayerTemporarySignals(player.getUUID());
        signals.removeIf(s -> s.kind() == SignalKind.PORTABLE_BEACON
                && s.owner().equals(player.getUUID()) && s.channel() == oldCh);
        offers.remove(player.getUUID());
        setDirty();
        player.displayClientMessage(Component.translatable("message.warstuff.squad.left")
                .withStyle(ChatFormatting.GRAY), true);
        syncChannel(level, oldCh);
        syncPlayer(level, player, false);
    }

    public void setAcceptSignals(ServerLevel level, ServerPlayer player, boolean accept) {
        MemberPrefs p = prefs(player.getUUID());
        p.acceptSignals = accept;
        if (!accept) {
            offers.remove(player.getUUID());
        }
        setDirty();
        player.displayClientMessage(Component.translatable(accept
                ? "message.warstuff.squad.receive_on" : "message.warstuff.squad.receive_off")
                .withStyle(accept ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
        syncPlayer(level, player, false);
    }

    public void setMuted(ServerLevel level, ServerPlayer player, UUID senderId, String senderName, boolean mute) {
        if (player.getUUID().equals(senderId)) return;
        MemberPrefs p = prefs(player.getUUID());
        if (mute) {
            p.muted.add(senderId);
            List<SharedMarkOffer> list = offers.get(player.getUUID());
            if (list != null) list.removeIf(o -> o.sender().equals(senderId));
        } else {
            p.muted.remove(senderId);
        }
        setDirty();
        player.displayClientMessage(Component.translatable(mute
                ? "message.warstuff.squad.muted" : "message.warstuff.squad.unmuted", senderName)
                .withStyle(mute ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
        syncPlayer(level, player, false);
    }

    public boolean toggleMute(ServerLevel level, ServerPlayer player, UUID senderId, String senderName) {
        boolean next = !isMuted(player.getUUID(), senderId);
        setMuted(level, player, senderId, senderName, next);
        return next;
    }

    /** Временный сигнал через бинокль (действует 45 секунд). */
    public boolean sendBinocularPing(ServerLevel level, ServerPlayer sender, BlockPos targetPos) {
        int ch = channelOf(sender.getUUID());
        if (ch <= 0) {
            sender.displayClientMessage(Component.translatable("message.warstuff.squad.no_channel")
                    .withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        long now = level.getServer().overworld().getGameTime();
        // Заменяем предыдущий пинг этого же игрока, чтобы не захламлять экран.
        signals.removeIf(s -> s.kind() == SignalKind.BINOCULARS_PING && s.owner().equals(sender.getUUID()));
        Signal ping = new Signal(UUID.randomUUID(), SignalKind.BINOCULARS_PING, ch,
                sender.getUUID(), sender.getGameProfile().getName(), targetPos.immutable(), now + PING_DURATION_TICKS);
        signals.add(ping);
        setDirty();

        WTriggers.fire(sender, "coop_signal");
        sender.displayClientMessage(Component.translatable("message.warstuff.squad.ping_sent",
                fmtCh(ch), targetPos.getX(), targetPos.getZ()).withStyle(ChatFormatting.AQUA), true);
        sender.playNotifySound(WSounds.RADIO_PING.get(), SoundSource.PLAYERS, 0.55F, 1.35F);

        for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            if (sp.getUUID().equals(sender.getUUID())) continue;
            if (!canReceiveFrom(sp.getUUID(), sender.getUUID(), ch)) continue;
            int dist = (int) Math.round(Math.hypot(targetPos.getX() - sp.getX(), targetPos.getZ() - sp.getZ()));
            sp.displayClientMessage(Component.translatable("message.warstuff.squad.ping_recv",
                    fmtCh(ch), sender.getGameProfile().getName(), targetPos.getX(), targetPos.getZ(), dist)
                    .withStyle(ChatFormatting.AQUA), false);
            sp.playNotifySound(WSounds.RADIO_PING.get(), SoundSource.PLAYERS, 0.6F, 1.3F);
        }
        syncChannel(level, ch);
        return true;
    }

    /** Вызов помощи (SOS) на 60 секунд с координатами и срочным радиосигналом. */
    public boolean sendDistressSos(ServerLevel level, ServerPlayer sender) {
        int ch = channelOf(sender.getUUID());
        if (ch <= 0) {
            sender.displayClientMessage(Component.translatable("message.warstuff.squad.no_channel")
                    .withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        long now = level.getServer().overworld().getGameTime();
        BlockPos pos = sender.blockPosition().immutable();
        signals.removeIf(s -> s.kind() == SignalKind.DISTRESS_SOS && s.owner().equals(sender.getUUID()));
        Signal sos = new Signal(UUID.randomUUID(), SignalKind.DISTRESS_SOS, ch,
                sender.getUUID(), sender.getGameProfile().getName(), pos, now + SOS_DURATION_TICKS);
        signals.add(sos);
        setDirty();

        WTriggers.fire(sender, "coop_signal");
        sender.displayClientMessage(Component.translatable("message.warstuff.squad.sos_sent", fmtCh(ch))
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
        sender.playNotifySound(WSounds.RADIO_PING.get(), SoundSource.PLAYERS, 0.7F, 0.85F);

        for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            if (sp.getUUID().equals(sender.getUUID())) continue;
            if (!canReceiveFrom(sp.getUUID(), sender.getUUID(), ch)) continue;
            int dist = (int) Math.round(Math.hypot(pos.getX() - sp.getX(), pos.getZ() - sp.getZ()));
            sp.displayClientMessage(Component.translatable("message.warstuff.squad.sos_recv",
                    fmtCh(ch), sender.getGameProfile().getName(), pos.getX(), pos.getZ(), dist)
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
            sp.playNotifySound(WSounds.RADIO_PING.get(), SoundSource.PLAYERS, 0.75F, 0.85F);
        }
        syncChannel(level, ch);
        return true;
    }

    /** Регистрация активного переносного маячка на радиоканале отряда. */
    public void registerBeacon(ServerLevel level, BlockPos pos, int channel, UUID owner, String ownerName) {
        removeBeacon(level, pos);
        if (channel <= 0) return;
        signals.add(new Signal(UUID.randomUUID(), SignalKind.PORTABLE_BEACON, channel,
                owner, ownerName, pos.immutable(), -1L));
        setDirty();
        syncChannel(level, channel);
    }

    /** Удаление сигнала переносного маячка при выключении, сворачивании или разрушении. */
    public void removeBeacon(ServerLevel level, BlockPos pos) {
        int removedChannel = 0;
        Iterator<Signal> it = signals.iterator();
        while (it.hasNext()) {
            Signal s = it.next();
            if (s.kind() == SignalKind.PORTABLE_BEACON && s.pos().equals(pos)) {
                removedChannel = s.channel();
                it.remove();
            }
        }
        if (removedChannel > 0) {
            setDirty();
            syncChannel(level, removedChannel);
        }
    }

    /**
     * Передача ОДНОЙ выбранной отметки (объекта, зацепки или ручной метки) со своей разведкарты.
     * Получатель сам решает, принять её или отклонить; передача не выдаёт личных достижений!
     */
    public int shareMark(ServerLevel level, ServerPlayer sender, int kindOrd, int x, int z, boolean lead,
                         List<ServerPlayer> extraRecipients) {
        int ch = channelOf(sender.getUUID());
        if (ch <= 0) {
            sender.displayClientMessage(Component.translatable("message.warstuff.squad.no_channel")
                    .withStyle(ChatFormatting.YELLOW), true);
            return 0;
        }
        Kind kind = Kind.byOrdinal(kindOrd);
        if (kind == null) return 0;
        ItemStack map = ReconNotes.find(sender);
        if (map.isEmpty()) return 0;
        // Проверяем, что отправитель действительно обладает выбранной отметкой на карте.
        boolean owned = lead
                ? ReconIntel.read(map).stream().anyMatch(l -> l.kind() == kind && l.x() == x && l.z() == z)
                : ReconNotes.read(map).stream().anyMatch(m -> m.kind() == kind && m.x() == x && m.z() == z);
        if (!owned) return 0;

        long now = level.getServer().overworld().getGameTime();
        Component label = Component.translatable("gui.warstuff.map." + kind.name().toLowerCase(Locale.ROOT));
        Set<ServerPlayer> targets = new HashSet<>(level.getServer().getPlayerList().getPlayers());
        if (extraRecipients != null) targets.addAll(extraRecipients);

        int delivered = 0;
        for (ServerPlayer sp : targets) {
            if (sp.getUUID().equals(sender.getUUID())) continue;
            if (!canReceiveFrom(sp.getUUID(), sender.getUUID(), ch)) continue;
            List<SharedMarkOffer> inbox = offers.computeIfAbsent(sp.getUUID(), k -> new ArrayList<>());
            inbox.removeIf(o -> o.kindOrd() == kindOrd && o.x() == x && o.z() == z && o.lead() == lead);
            if (inbox.size() >= 8) inbox.remove(0);
            inbox.add(new SharedMarkOffer(UUID.randomUUID(), ch, sender.getUUID(),
                    sender.getGameProfile().getName(), kindOrd, x, z, lead, now + OFFER_DURATION_TICKS));
            sp.displayClientMessage(Component.translatable("message.warstuff.squad.mark_offer",
                    fmtCh(ch), sender.getGameProfile().getName(), label, x, z).withStyle(ChatFormatting.GOLD), false);
            sp.playNotifySound(WSounds.RADIO_PING.get(), SoundSource.PLAYERS, 0.5F, 1.2F);
            syncPlayer(level, sp, false);
            delivered++;
        }
        WTriggers.fire(sender, "coop_signal");
        sender.displayClientMessage(Component.translatable("message.warstuff.squad.mark_shared",
                label, fmtCh(ch), delivered).withStyle(ChatFormatting.GREEN), true);
        setDirty();
        return delivered;
    }

    /** Принятие или отклонение входящей отметки получателем (без выдачи личных достижений разведки!). */
    public boolean respondOffer(ServerLevel level, ServerPlayer recipient, UUID offerId, boolean accept) {
        List<SharedMarkOffer> inbox = offers.get(recipient.getUUID());
        if (inbox == null || inbox.isEmpty()) {
            recipient.displayClientMessage(Component.translatable("message.warstuff.squad.no_offer")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        SharedMarkOffer found = null;
        if (offerId == null) {
            found = inbox.get(inbox.size() - 1);
        } else {
            for (SharedMarkOffer o : inbox) {
                if (o.id().equals(offerId)) {
                    found = o;
                    break;
                }
            }
        }
        if (found == null) return false;
        if (!accept) {
            inbox.remove(found);
            recipient.displayClientMessage(Component.translatable("message.warstuff.squad.mark_declined")
                    .withStyle(ChatFormatting.GRAY), true);
            syncPlayer(level, recipient, false);
            return true;
        }
        ItemStack map = ReconNotes.find(recipient);
        if (map.isEmpty()) {
            recipient.displayClientMessage(Component.translatable("message.warstuff.squad.no_map")
                    .withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        Kind kind = Kind.byOrdinal(found.kindOrd());
        if (kind == null) {
            inbox.remove(found);
            return false;
        }
        // Добавляем отметку на разведкарту получателя БЕЗ вызова recon_visit!
        if (found.lead()) {
            ReconIntel.hint(map, kind, found.x(), found.z());
        } else {
            ReconNotes.add(map, kind, found.x(), found.z());
            if (!kind.isManual()) ReconIntel.clear(map, kind, found.x(), found.z());
        }
        inbox.remove(found);
        Component label = Component.translatable("gui.warstuff.map." + kind.name().toLowerCase(Locale.ROOT));
        recipient.displayClientMessage(Component.translatable("message.warstuff.squad.mark_accepted", label)
                .withStyle(ChatFormatting.GREEN), true);
        syncPlayer(level, recipient, false);
        return true;
    }

    /** Очистка истёкших временных отметок (пинг бинокля / SOS / входящие предложения). */
    public int expireSignals(ServerLevel level, long now) {
        Set<Integer> touchedChannels = new HashSet<>();
        int removed = 0;
        Iterator<Signal> it = signals.iterator();
        while (it.hasNext()) {
            Signal s = it.next();
            if (s.expiresAtTick() > 0 && now >= s.expiresAtTick()) {
                touchedChannels.add(s.channel());
                it.remove();
                removed++;
            }
        }
        for (var entry : offers.entrySet()) {
            entry.getValue().removeIf(o -> now >= o.expiresAtTick());
        }
        if (removed > 0) {
            setDirty();
            for (int ch : touchedChannels) {
                syncChannel(level, ch);
            }
        }
        return removed;
    }

    /** При отключении игрока удаляем его временные пинги и SOS, чтобы у отряда не оставались зависшие метки. */
    public int onDisconnect(ServerLevel level, UUID playerId) {
        int ch = channelOf(playerId);
        int removed = clearPlayerTemporarySignals(playerId);
        if (removed > 0) {
            setDirty();
        }
        if (ch > 0) {
            syncChannel(level, ch);
        }
        return removed;
    }

    private int clearPlayerTemporarySignals(UUID ownerId) {
        int before = signals.size();
        signals.removeIf(s -> s.isTemporary() && s.owner().equals(ownerId));
        return before - signals.size();
    }

    // ==================== СИНХРОНИЗАЦИЯ С КЛИЕНТОМ ====================

    public void syncChannel(ServerLevel level, int channel) {
        if (channel <= 0) return;
        for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            if (channelOf(sp.getUUID()) == channel) {
                syncPlayer(level, sp, false);
            }
        }
    }

    public void syncPlayer(ServerLevel level, ServerPlayer player, boolean openGui) {
        if (player.connection == null) return;
        long now = level.getServer().overworld().getGameTime();
        MemberPrefs p = prefs(player.getUUID());
        List<SquadSyncPayload.MemberEntry> mates = new ArrayList<>();
        if (p.channel > 0) {
            for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
                if (channelOf(sp.getUUID()) == p.channel) {
                    mates.add(new SquadSyncPayload.MemberEntry(
                            sp.getUUID(), sp.getGameProfile().getName(), p.muted.contains(sp.getUUID())));
                }
            }
        }
        List<SquadSyncPayload.SignalEntry> sigs = new ArrayList<>();
        for (Signal s : visibleSignalsFor(player.getUUID(), now)) {
            int remSec = s.expiresAtTick() < 0 ? -1 : (int) Math.max(0, (s.expiresAtTick() - now + 19) / 20);
            sigs.add(new SquadSyncPayload.SignalEntry(
                    s.id(), s.kind().ordinal(), s.ownerName(), s.pos(), remSec));
        }
        List<SquadSyncPayload.OfferEntry> offs = new ArrayList<>();
        for (SharedMarkOffer o : pendingOffersFor(player.getUUID(), now)) {
            offs.add(new SquadSyncPayload.OfferEntry(
                    o.id(), o.senderName(), o.kindOrd(), o.x(), o.z(), o.lead()));
        }
        PacketDistributor.sendToPlayer(player, new SquadSyncPayload(
                openGui, p.channel, p.acceptSignals, mates, sigs, offs));
    }

    // ==================== СОБЫТИЯ СЕРВЕРА ====================

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel overworld = event.getServer().overworld();
        long now = overworld.getGameTime();
        if (now % 20L == 0L) {
            get(overworld).expireSignals(overworld, now);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            get(sp.serverLevel()).syncPlayer(sp.serverLevel(), sp, false);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            get(sp.serverLevel()).onDisconnect(sp.serverLevel(), sp.getUUID());
        }
    }

    // ==================== NBT ====================

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag memList = new ListTag();
        for (var e : members.entrySet()) {
            CompoundTag mt = new CompoundTag();
            mt.putUUID("Id", e.getKey());
            mt.putInt("Ch", e.getValue().channel);
            mt.putBoolean("Acc", e.getValue().acceptSignals);
            ListTag mutedTag = new ListTag();
            for (UUID m : e.getValue().muted) {
                CompoundTag mu = new CompoundTag();
                mu.putUUID("U", m);
                mutedTag.add(mu);
            }
            mt.put("Muted", mutedTag);
            memList.add(mt);
        }
        tag.put("Members", memList);

        ListTag beaconList = new ListTag();
        for (Signal s : signals) {
            if (s.kind() != SignalKind.PORTABLE_BEACON) continue;
            CompoundTag bt = new CompoundTag();
            bt.putUUID("Id", s.id());
            bt.putInt("Ch", s.channel());
            bt.putUUID("Owner", s.owner());
            bt.putString("OwnerName", s.ownerName());
            bt.putLong("Pos", s.pos().asLong());
            beaconList.add(bt);
        }
        tag.put("Beacons", beaconList);
        return tag;
    }

    private static SquadRadioState load(CompoundTag tag, HolderLookup.Provider registries) {
        SquadRadioState st = new SquadRadioState();
        ListTag memList = tag.getList("Members", Tag.TAG_COMPOUND);
        for (int i = 0; i < memList.size(); i++) {
            CompoundTag mt = memList.getCompound(i);
            if (!mt.hasUUID("Id")) continue;
            MemberPrefs p = st.prefs(mt.getUUID("Id"));
            p.channel = Math.max(0, Math.min(MAX_CHANNEL, mt.getInt("Ch")));
            p.acceptSignals = !mt.contains("Acc") || mt.getBoolean("Acc");
            ListTag mutedTag = mt.getList("Muted", Tag.TAG_COMPOUND);
            for (int j = 0; j < mutedTag.size(); j++) {
                CompoundTag mu = mutedTag.getCompound(j);
                if (mu.hasUUID("U")) p.muted.add(mu.getUUID("U"));
            }
        }
        ListTag beaconList = tag.getList("Beacons", Tag.TAG_COMPOUND);
        for (int i = 0; i < beaconList.size(); i++) {
            CompoundTag bt = beaconList.getCompound(i);
            if (!bt.hasUUID("Id") || !bt.hasUUID("Owner")) continue;
            st.signals.add(new Signal(
                    bt.getUUID("Id"), SignalKind.PORTABLE_BEACON, bt.getInt("Ch"),
                    bt.getUUID("Owner"), bt.getString("OwnerName"),
                    BlockPos.of(bt.getLong("Pos")), -1L));
        }
        return st;
    }
}
