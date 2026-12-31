package warstuff.client;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import warstuff.coop.SquadRadioState;
import warstuff.item.ReconNotes.Kind;
import warstuff.network.SquadActionPayload;
import warstuff.network.SquadSyncPayload.MemberEntry;
import warstuff.network.SquadSyncPayload.OfferEntry;

/**
 * Интерфейс радиостанции отряда (4.3.0): выбор радиоканала 01–99,
 * выход из группы, настройка приёма сигналов, индивидуальный мьют участников,
 * вызов помощи (SOS) и принятие/отклонение входящих отметок.
 */
public final class SquadRadioScreen extends Screen {
    private static final int PANEL_W = 324;
    private static final int PANEL_H = 224;
    private static final int MAX_ROWS = 4;

    private int left;
    private int top;

    public SquadRadioScreen() {
        super(Component.translatable("gui.warstuff.squad.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public void refresh() {
        if (this.minecraft != null) {
            this.rebuildWidgets();
        }
    }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;

        int ch = SquadSignalHud.channel();
        boolean accept = SquadSignalHud.acceptSignals();
        UUID selfId = minecraft != null && minecraft.player != null ? minecraft.player.getUUID() : null;

        // Строка управления частотой (CH-01 .. CH-99).
        int tuneY = top + 30;
        addRenderableWidget(Button.builder(Component.literal("-10"), b -> tuneDelta(-10))
                .bounds(left + 12, tuneY, 30, 18).build());
        addRenderableWidget(Button.builder(Component.literal("-1"), b -> tuneDelta(-1))
                .bounds(left + 44, tuneY, 24, 18).build());
        addRenderableWidget(Button.builder(Component.literal("+1"), b -> tuneDelta(1))
                .bounds(left + 144, tuneY, 24, 18).build());
        addRenderableWidget(Button.builder(Component.literal("+10"), b -> tuneDelta(10))
                .bounds(left + 170, tuneY, 30, 18).build());

        Button leaveBtn = Button.builder(Component.translatable("gui.warstuff.squad.leave"),
                b -> PacketDistributor.sendToServer(SquadActionPayload.leave()))
                .bounds(left + 210, tuneY, 102, 18).build();
        leaveBtn.active = ch > 0;
        addRenderableWidget(leaveBtn);

        // Строка приватности и срочного вызова помощи (SOS).
        int ctrlY = top + 54;
        addRenderableWidget(Button.builder(Component.translatable(accept
                ? "gui.warstuff.squad.receive_on" : "gui.warstuff.squad.receive_off"),
                b -> PacketDistributor.sendToServer(SquadActionPayload.setReceive(!accept)))
                .bounds(left + 12, ctrlY, 148, 20).build());

        Button sosBtn = Button.builder(Component.translatable("gui.warstuff.squad.sos"),
                b -> PacketDistributor.sendToServer(SquadActionPayload.sendSos()))
                .bounds(left + 166, ctrlY, 146, 20).build();
        sosBtn.active = ch > 0;
        addRenderableWidget(sosBtn);

        // Левая колонка: участники канала + переключение мьюта для каждого.
        List<MemberEntry> members = SquadSignalHud.members();
        int listY = top + 96;
        int rowStep = 26;
        for (int i = 0; i < Math.min(members.size(), MAX_ROWS); i++) {
            MemberEntry m = members.get(i);
            if (selfId != null && selfId.equals(m.id())) continue;
            int ry = listY + i * rowStep;
            addRenderableWidget(Button.builder(Component.translatable(m.muted()
                    ? "gui.warstuff.squad.muted" : "gui.warstuff.squad.allowed"),
                    b -> PacketDistributor.sendToServer(SquadActionPayload.toggleMute(m.id(), m.name())))
                    .bounds(left + 98, ry + 2, 52, 18).build());
        }

        // Правая колонка: входящие переданные отметки (ADD / IGNORE).
        List<OfferEntry> offers = SquadSignalHud.offers();
        for (int i = 0; i < Math.min(offers.size(), MAX_ROWS); i++) {
            OfferEntry o = offers.get(i);
            int ry = listY + i * rowStep;
            addRenderableWidget(Button.builder(Component.translatable("gui.warstuff.squad.accept"),
                    b -> PacketDistributor.sendToServer(SquadActionPayload.respondOffer(o.id(), true)))
                    .bounds(left + 234, ry + 2, 34, 18).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.warstuff.squad.decline"),
                    b -> PacketDistributor.sendToServer(SquadActionPayload.respondOffer(o.id(), false)))
                    .bounds(left + 270, ry + 2, 40, 18).build());
        }
    }

    private void tuneDelta(int delta) {
        int cur = SquadSignalHud.channel();
        int next;
        if (cur <= 0) {
            next = delta > 0 ? Math.min(SquadRadioState.MAX_CHANNEL, delta) : SquadRadioState.MAX_CHANNEL;
        } else {
            next = cur + delta;
            if (next < 1) next = SquadRadioState.MAX_CHANNEL;
            if (next > SquadRadioState.MAX_CHANNEL) next = 1;
        }
        PacketDistributor.sendToServer(SquadActionPayload.join(next));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x880B100D);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);

        // Внешний корпус тактической радиостанции.
        g.fill(left - 2, top - 2, left + PANEL_W + 2, top + PANEL_H + 2, 0xFF5D6E55);
        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xF5151C18);
        g.fill(left, top, left + PANEL_W, top + 22, 0xFF222E26);
        g.fill(left, top + 22, left + PANEL_W, top + 23, 0xFFD9AE5F);

        g.drawCenteredString(font, title, left + PANEL_W / 2, top + 7, 0xFFF2D48A);

        // Дисплей текущей частоты.
        int ch = SquadSignalHud.channel();
        g.fill(left + 71, top + 30, left + 141, top + 48, 0xFF0A120D);
        g.fill(left + 71, top + 30, left + 141, top + 31, 0xFF3A4C3E);
        String chText = ch > 0
                ? "CH-" + SquadRadioState.fmtCh(ch)
                : Component.translatable("gui.warstuff.squad.off").getString();
        g.drawCenteredString(font, chText, left + 106, top + 35, ch > 0 ? 0xFF72FA97 : 0xFF93A195);

        // Красная подложка-индикатор вокруг SOS-кнопки при активном канале.
        if (ch > 0) {
            g.fill(left + 165, top + 53, left + 313, top + 75, 0xFF9E2B25);
        }

        // Рамки двух нижних секций.
        int colY = top + 82;
        int colBottom = top + PANEL_H - 12;
        g.fill(left + 10, colY, left + 154, colBottom, 0xFF1B241E);
        g.fill(left + 10, colY, left + 154, colY + 12, 0xFF26332A);
        g.drawString(font, Component.translatable("gui.warstuff.squad.members"), left + 14, colY + 2, 0xFFDCC383, false);

        g.fill(left + 160, colY, left + PANEL_W - 10, colBottom, 0xFF1B241E);
        g.fill(left + 160, colY, left + PANEL_W - 10, colY + 12, 0xFF26332A);
        g.drawString(font, Component.translatable("gui.warstuff.squad.incoming"), left + 164, colY + 2, 0xFFDCC383, false);

        UUID selfId = minecraft != null && minecraft.player != null ? minecraft.player.getUUID() : null;
        int listY = top + 96;
        int rowStep = 26;

        List<MemberEntry> members = SquadSignalHud.members();
        if (ch <= 0 || members.isEmpty()) {
            g.drawWordWrap(font, Component.translatable("gui.warstuff.squad.no_members"),
                    left + 16, listY + 6, 132, 0xFF8B998E);
        } else {
            for (int i = 0; i < Math.min(members.size(), MAX_ROWS); i++) {
                MemberEntry m = members.get(i);
                int ry = listY + i * rowStep;
                boolean isSelf = selfId != null && selfId.equals(m.id());
                g.fill(left + 13, ry, left + 151, ry + 22, 0xFF141B17);
                String name = fitWidth(m.name(), 76);
                g.drawString(font, name, left + 17, ry + 7, m.muted() ? 0xFF8D8D8D : 0xFFE5EDD8, false);
                if (isSelf) {
                    g.drawString(font, "●", left + 140, ry + 7, 0xFF6EEA8E, false);
                }
            }
        }

        List<OfferEntry> offers = SquadSignalHud.offers();
        if (offers.isEmpty()) {
            g.drawWordWrap(font, Component.translatable("message.warstuff.squad.no_offer"),
                    left + 166, listY + 6, 142, 0xFF8B998E);
        } else {
            for (int i = 0; i < Math.min(offers.size(), MAX_ROWS); i++) {
                OfferEntry o = offers.get(i);
                int ry = listY + i * rowStep;
                g.fill(left + 163, ry, left + PANEL_W - 13, ry + 22, 0xFF211E15);
                Kind k = Kind.byOrdinal(o.kindOrd());
                String kLabel = k == null ? "?"
                        : Component.translatable("gui.warstuff.map." + k.name().toLowerCase(Locale.ROOT)).getString();
                g.drawString(font, fitWidth(kLabel, 64), left + 167, ry + 3, 0xFFFFD878, false);
                g.drawString(font, fitWidth(o.senderName(), 64), left + 167, ry + 12, 0xFFABB5A6, false);
            }
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private String fitWidth(String text, int maxPx) {
        if (text == null) return "";
        if (font.width(text) <= maxPx) return text;
        return font.plainSubstrByWidth(text, Math.max(8, maxPx - font.width("…"))) + "…";
    }
}
