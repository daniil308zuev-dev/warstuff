package warstuff.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import warstuff.WarStuff;
import warstuff.coop.SquadRadioState;
import warstuff.coop.SquadRadioState.SignalKind;
import warstuff.item.BinocularsItem;
import warstuff.item.ReconNotes.Kind;
import warstuff.network.SquadActionPayload;
import warstuff.network.SquadSyncPayload;
import warstuff.network.SquadSyncPayload.MemberEntry;
import warstuff.network.SquadSyncPayload.OfferEntry;
import warstuff.network.SquadSyncPayload.SignalEntry;

/**
 * Клиентское состояние совместной разведки (4.3.0):
 * HUD активных сигналов отряда (пинг бинокля, SOS, переносной маячок),
 * клавиша быстрого пинга [G] / вызова SOS [Shift+G] и 3D-частицы на точках сигналов.
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class SquadSignalHud {
    private static final KeyMapping SQUAD_PING = new KeyMapping(
            "key.warstuff.squad_ping", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.warstuff");
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private static int channel;
    private static boolean acceptSignals = true;
    private static List<MemberEntry> members = List.of();
    private static List<SignalEntry> signals = new ArrayList<>();
    private static List<OfferEntry> offers = List.of();
    private static int tickCounter;

    private SquadSignalHud() {
    }

    public static ResourceLocation layerId() {
        return ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "squad_signals");
    }

    public static int channel() {
        return channel;
    }

    public static boolean acceptSignals() {
        return acceptSignals;
    }

    public static List<MemberEntry> members() {
        return members;
    }

    public static List<SignalEntry> signals() {
        return signals;
    }

    public static List<OfferEntry> offers() {
        return offers;
    }

    public static void applySync(SquadSyncPayload payload) {
        channel = payload.channel();
        acceptSignals = payload.acceptSignals();
        members = List.copyOf(payload.members());
        signals = new ArrayList<>(payload.signals());
        offers = List.copyOf(payload.offers());
        Minecraft mc = Minecraft.getInstance();
        if (payload.openGui()) {
            mc.setScreen(new SquadRadioScreen());
        } else if (mc.screen instanceof SquadRadioScreen screen) {
            screen.refresh();
        }
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(SQUAD_PING);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        channel = 0;
        acceptSignals = true;
        members = List.of();
        signals = new ArrayList<>();
        offers = List.of();
        tickCounter = 0;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        while (SQUAD_PING.consumeClick()) {
            if (player != null && mc.screen == null) {
                if (player.getUseItem().getItem() instanceof BinocularsItem) {
                    PacketDistributor.sendToServer(SquadActionPayload.binocularPing());
                } else if (Screen.hasShiftDown()) {
                    PacketDistributor.sendToServer(SquadActionPayload.sendSos());
                }
            }
        }
        if (player == null || mc.level == null || channel <= 0) {
            return;
        }
        tickCounter++;
        // Плавный отсчёт оставшегося времени временных сигналов между серверными пакетами.
        if (tickCounter % 20 == 0 && !signals.isEmpty()) {
            List<SignalEntry> updated = new ArrayList<>(signals.size());
            for (SignalEntry s : signals) {
                if (s.remainingSec() < 0) {
                    updated.add(s);
                } else if (s.remainingSec() > 1) {
                    updated.add(new SignalEntry(s.id(), s.kindOrd(), s.ownerName(), s.pos(), s.remainingSec() - 1));
                }
            }
            signals = updated;
        }
        // Ненавязчивый световой ориентир на точках видимых сигналов в радиусе 128 блоков.
        if (tickCounter % 8 == 0 && !signals.isEmpty()) {
            for (SignalEntry s : signals) {
                BlockPos pos = s.pos();
                if (pos.distSqr(player.blockPosition()) > 128.0 * 128.0) continue;
                SignalKind kind = SignalKind.byOrdinal(s.kindOrd());
                var particle = kind == SignalKind.DISTRESS_SOS ? ParticleTypes.FLAME
                        : kind == SignalKind.PORTABLE_BEACON ? ParticleTypes.GLOW
                        : ParticleTypes.END_ROD;
                double x = pos.getX() + 0.5;
                double y = pos.getY() + 1.35;
                double z = pos.getZ() + 0.5;
                mc.level.addParticle(particle, x, y, z, 0.0, 0.06, 0.0);
                mc.level.addParticle(particle, x, y + 0.9, z, 0.0, 0.09, 0.0);
            }
        }
    }

    /** Компактный тактический HUD сигналов отряда (уходит вниз при взгляде в бинокль, скрывается под экранами). */
    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (channel <= 0 || player == null || mc.options.hideGui || mc.screen != null) {
            return;
        }
        Font font = mc.font;
        int maxShown = Math.min(signals.size(), 6);
        boolean hasOffer = !offers.isEmpty();
        boolean hasSos = signals.stream().anyMatch(s -> SignalKind.byOrdinal(s.kindOrd()) == SignalKind.DISTRESS_SOS);
        boolean scoping = player.getUseItem().getItem() instanceof BinocularsItem;

        int x = 8;
        int w = 178;
        int headerH = 16;
        int rowH = 13;
        int offerH = hasOffer ? 14 : 0;
        int h = headerH + (maxShown > 0 ? maxShown * rowH + 4 : 2) + offerH;
        int y = scoping ? 28 : 8;

        boolean pulse = hasSos && ((System.currentTimeMillis() / 320L) & 1L) == 0L;
        int border = pulse ? 0xFFE6473D : 0xFF6A7D5E;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, border);
        g.fill(x, y, x + w, y + h, 0xCC131A16);
        g.fill(x, y, x + w, y + headerH, pulse ? 0xFF3E1917 : 0xFF202B23);

        String title = Component.translatable("gui.warstuff.squad.hud_title",
                SquadRadioState.fmtCh(channel)).getString();
        g.drawString(font, title, x + 5, y + 4, pulse ? 0xFFFFB2A8 : 0xFF9DF2A8, false);

        String rightBadge = (!acceptSignals ? "[SILENT] " : "") + Math.max(1, members.size()) + "●";
        int badgeColor = acceptSignals ? 0xFFC5D4B8 : 0xFFE8B55D;
        g.drawString(font, rightBadge, x + w - 5 - font.width(rightBadge), y + 4, badgeColor, false);

        int ry = y + headerH + 3;
        for (int i = 0; i < maxShown; i++) {
            SignalEntry s = signals.get(i);
            SignalKind kind = SignalKind.byOrdinal(s.kindOrd());
            String tagKey = switch (kind) {
                case BINOCULARS_PING -> "gui.warstuff.squad.sig_ping";
                case DISTRESS_SOS -> "gui.warstuff.squad.sig_sos";
                case PORTABLE_BEACON -> "gui.warstuff.squad.sig_beacon";
            };
            int accent = switch (kind) {
                case BINOCULARS_PING -> 0xFF56E4F5;
                case DISTRESS_SOS -> pulse ? 0xFFFF554E : 0xFFE0413A;
                case PORTABLE_BEACON -> 0xFF66EA8A;
            };
            String tag = Component.translatable(tagKey).getString();
            String owner = fitWidth(font, s.ownerName(), 58);
            int dist = (int) Math.round(Math.hypot(s.pos().getX() + 0.5 - player.getX(),
                    s.pos().getZ() + 0.5 - player.getZ()));
            String arrow = directionArrow(player, s.pos());
            String timer = s.remainingSec() < 0 ? "LIVE"
                    : String.format(Locale.ROOT, "%02d:%02d", s.remainingSec() / 60, s.remainingSec() % 60);

            g.fill(x + 3, ry, x + 5, ry + 9, accent);
            g.drawString(font, tag, x + 8, ry + 1, accent, false);
            int nameX = x + 8 + Math.max(36, font.width(tag) + 4);
            g.drawString(font, owner, nameX, ry + 1, 0xFFE6ECD9, false);
            String meta = arrow + " " + dist + "m " + timer;
            g.drawString(font, meta, x + w - 5 - font.width(meta), ry + 1, 0xFFD2C79B, false);
            ry += rowH;
        }

        if (hasOffer) {
            OfferEntry o = offers.get(offers.size() - 1);
            Kind k = Kind.byOrdinal(o.kindOrd());
            String kLabel = k == null ? "?"
                    : Component.translatable("gui.warstuff.map." + k.name().toLowerCase(Locale.ROOT)).getString();
            int oy = y + h - offerH;
            g.fill(x, oy, x + w, y + h, 0xDD2C2415);
            String note = fitWidth(font, "★ " + o.senderName() + ": " + kLabel, w - 10);
            g.drawString(font, note, x + 5, oy + 3, 0xFFFFD878, false);
        }
    }

    private static String fitWidth(Font font, String text, int maxPx) {
        if (text == null) return "";
        if (font.width(text) <= maxPx) return text;
        return font.plainSubstrByWidth(text, Math.max(8, maxPx - font.width("…"))) + "…";
    }

    private static String directionArrow(LocalPlayer player, BlockPos target) {
        double dx = target.getX() + 0.5 - player.getX();
        double dz = target.getZ() + 0.5 - player.getZ();
        if (dx * dx + dz * dz < 4.0) return "•";
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        float rel = Mth.wrapDegrees((float) targetYaw - player.getYRot());
        int sector = Math.floorMod(Math.round(rel / 45.0F), 8);
        return ARROWS[sector];
    }
}
