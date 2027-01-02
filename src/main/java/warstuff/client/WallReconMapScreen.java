package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import warstuff.WarStuff;
import warstuff.item.ReconIntel;
import warstuff.item.ReconNotes;
import warstuff.item.ReconNotes.Kind;
import warstuff.network.SurveyPayload;
import warstuff.network.WallMapOpenPayload;
import warstuff.network.WallMapTargetPayload;
import warstuff.registry.WItems;

/**
 * Экран оперативной настенной разведкарты штаба (4.2.0):
 * показывает общую изученную местность, все метки и зацепки отряда,
 * и позволяет выбрать следующую общую цель (ЛКМ по карте или списку целей).
 */
public final class WallReconMapScreen extends Screen {
    private static final ResourceLocation SIGNS =
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "textures/gui/recon_signs.png");
    private static final int SIGN_COUNT = Kind.values().length;
    private static final int BRIGHT = LightTexture.FULL_BRIGHT;
    private static final int CRAYON = 0xffb32e1d;

    /** Кэш снимков рельефа настенных карт на клиенте (разделён с личной картой в руке). */
    private static final Map<UUID, SurveyPayload> WALL_SURVEYS = new ConcurrentHashMap<>();

    private final BlockPos pos;
    private final UUID boardId;
    private final ItemStack boardStack;
    private boolean hasTarget;
    private int targetX;
    private int targetZ;
    private int targetKind;
    private int zoom = 2;
    private ReconPaper page;

    private record ObjectiveEntry(int kindOrd, String label, int x, int z, boolean lead) {}

    public static void cacheSurvey(SurveyPayload payload) {
        WALL_SURVEYS.put(payload.id(), payload);
    }

    public static SurveyPayload surveyFor(UUID id) {
        return WALL_SURVEYS.get(id);
    }

    public static void clearCache() {
        WALL_SURVEYS.clear();
    }

    public static void open(WallMapOpenPayload payload) {
        Minecraft.getInstance().setScreen(new WallReconMapScreen(payload));
    }

    private WallReconMapScreen(WallMapOpenPayload payload) {
        super(Component.translatable("gui.warstuff.wallmap.title"));
        this.pos = payload.pos();
        this.boardId = payload.boardId();
        this.boardStack = new ItemStack(WItems.RECON_MAP.get());
        var copy = payload.mapTag().copy();
        copy.putUUID("ws_recon_id", payload.boardId());
        this.boardStack.set(DataComponents.CUSTOM_DATA, CustomData.of(copy));
        this.hasTarget = payload.hasTarget();
        this.targetX = payload.targetX();
        this.targetZ = payload.targetZ();
        this.targetKind = payload.targetKind();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (minecraft == null || minecraft.player == null
                || minecraft.player.level().dimension() != Level.OVERWORLD
                || minecraft.player.blockPosition().distSqr(pos) > 100.0) {
            onClose();
        }
    }

    private float ratio() { return Math.min(width / 480F, height / 256F); }
    private int localX(double x) { return Mth.floor((x - width * 0.5) / ratio() + 232); }
    private int localY(double y) { return Mth.floor((y - height * 0.5) / ratio() + 120); }

    private List<ObjectiveEntry> objectives() {
        List<ObjectiveEntry> out = new ArrayList<>();
        for (var lead : ReconIntel.read(boardStack)) {
            out.add(new ObjectiveEntry(lead.kind().ordinal(),
                    "? " + kindLabel(lead.kind()), lead.x(), lead.z(), true));
        }
        for (var mark : ReconNotes.read(boardStack)) {
            out.add(new ObjectiveEntry(mark.kind().ordinal(),
                    kindLabel(mark.kind()), mark.x(), mark.z(), false));
        }
        out.sort(Comparator.comparingInt((ObjectiveEntry e) -> e.lead() ? 0 : 1)
                .thenComparingDouble(e -> Math.hypot(e.x() - pos.getX(), e.z() - pos.getZ())));
        return out;
    }

    private static String kindLabel(Kind kind) {
        return Component.translatable("gui.warstuff.map." + kind.name().toLowerCase(Locale.ROOT)).getString();
    }

    private String targetLabel() {
        Kind k = Kind.byOrdinal(targetKind);
        return k != null ? kindLabel(k)
                : Component.translatable("gui.warstuff.wallmap.custom_point").getString();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (minecraft == null || minecraft.player == null) return;
        SurveyPayload survey = surveyFor(boardId);
        var bearing = ReconNotes.bearing(boardStack);
        int range = bearing == null ? 0 : bearing.range(ReconNotes.read(boardStack));
        page = ReconPaper.getWall(pos.getX(), pos.getZ(), zoom, survey, bearing, range);

        g.fill(0, 0, width, height, 0xa80c1310);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(width * 0.5, height * 0.5, 0);
        pose.scale(ratio(), ratio(), 1);
        pose.translate(-232, -120, 0);

        // Тень и правая штабная панель выбора цели.
        g.fill(2, 3, 322, 211, 0x88000000);
        g.fill(326, 0, 464, 208, 0xf2192c25);
        g.fill(326, 0, 464, 2, 0xffdeaf60);
        g.fill(0, 214, 464, 238, 0xe8192c25);
        g.flush();

        // Рисуем сам лист карты с рельефом, зацепками, метками и перекрестием цели.
        drawWallSheet(pose, g.bufferSource(), page, boardStack, pos, hasTarget, targetX, targetZ,
                localX(mouseX), localY(mouseY), BRIGHT, true);
        g.flush();

        // Заголовок правой панели + блок выбранной цели.
        g.drawString(font, Component.translatable("gui.warstuff.wallmap.objective"), 333, 8, 0xffedc584, false);
        g.drawString(font, ReconIntel.progress(boardStack) + "/9", 438, 8, 0xfffff1c3, false);
        g.fill(332, 20, 458, 48, hasTarget ? 0xaa3b2016 : 0x88111e19);
        g.fill(332, 20, 458, 21, hasTarget ? 0xffef5a34 : 0xff51685e);
        if (hasTarget) {
            int dist = (int) Math.round(Math.hypot(targetX - pos.getX(), targetZ - pos.getZ()));
            g.drawString(font, trim(targetLabel(), 120), 336, 24, 0xffffd873, false);
            g.drawString(font, "X " + targetX + "  Z " + targetZ + " (" + dist + "m)", 336, 36, 0xfff5e9cd, false);
        } else {
            g.drawString(font, trim(Component.translatable("gui.warstuff.wallmap.no_objective").getString(), 120),
                    336, 30, 0xff9fb0a6, false);
        }

        // Список целей (зацепки и объекты), кликабельный для мгновенного выбора!
        List<ObjectiveEntry> list = objectives();
        int y = 55;
        int lx = localX(mouseX), ly = localY(mouseY);
        int maxRows = Math.min(9, list.size());
        for (int i = 0; i < maxRows; i++) {
            ObjectiveEntry e = list.get(i);
            boolean selected = hasTarget && e.x() == targetX && e.z() == targetZ;
            boolean hovered = lx >= 332 && lx < 458 && ly >= y && ly < y + 15;
            if (selected) g.fill(332, y, 458, y + 14, 0xaa5a2c1c);
            else if (hovered) g.fill(332, y, 458, y + 14, 0x77294339);
            Kind k = Kind.byOrdinal(e.kindOrd());
            if (k != null) {
                sign(pose, g.bufferSource(), k, 334, y + 1, 12, BRIGHT);
                g.flush();
            }
            int col = selected ? 0xffffd873 : e.lead() ? 0xffff996d : 0xffffecc6;
            g.drawString(font, trim(e.label(), 74), 349, y + 3, col, false);
            int dist = (int) Math.round(Math.hypot(e.x() - pos.getX(), e.z() - pos.getZ()));
            String dStr = dist + "m";
            g.drawString(font, dStr, 455 - font.width(dStr), y + 3, 0xffb9c9be, false);
            y += 16;
        }

        // Нижняя строка подсказок (включая примечание про общие данные без выдачи личных достижений).
        g.drawString(font, Component.translatable("gui.warstuff.wallmap.click_target"), 8, 218, 0xfff8ecd0, false);
        g.drawString(font, Component.translatable("gui.warstuff.wallmap.clear_target"), 148, 218, 0xfff8ecd0, false);
        g.drawString(font, Component.translatable("gui.warstuff.wallmap.sync_hint"), 268, 218, 0xffd7e6b8, false);
        g.drawString(font, Component.translatable("gui.warstuff.wallmap.no_ach_note"), 8, 228, 0xff8ea699, false);
        pose.popPose();
    }

    private String trim(String text, int maxPx) {
        if (font.width(text) <= maxPx) return text;
        return font.plainSubstrByWidth(text, maxPx - 6) + "..";
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int u = localX(mouseX), v = localY(mouseY);
        if (button == 1) {
            hasTarget = false;
            targetKind = -1;
            PacketDistributor.sendToServer(new WallMapTargetPayload(pos, true, 0, 0, -1));
            return true;
        }
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        // Клик по списку целей в правой панели!
        if (u >= 332 && u < 458 && v >= 55) {
            int row = (v - 55) / 16;
            List<ObjectiveEntry> list = objectives();
            if (row >= 0 && row < Math.min(9, list.size())) {
                ObjectiveEntry e = list.get(row);
                selectTarget(e.x(), e.z(), e.kindOrd());
                return true;
            }
        }

        // Клик по самой карте: привязываемся к ближайшему значку/зацепке или ставим тактическую точку.
        if (page != null && ReconPaper.inside(u, v)) {
            int wx = page.worldX(u), wz = page.worldZ(v);
            int chosenKind = -1;
            double bestDist = 14.0;
            for (var mark : ReconNotes.read(boardStack)) {
                double d = Math.hypot(page.px(mark.x()) - u, page.py(mark.z()) - v);
                if (d < bestDist) {
                    bestDist = d;
                    wx = mark.x();
                    wz = mark.z();
                    chosenKind = mark.kind().ordinal();
                }
            }
            for (var lead : ReconIntel.read(boardStack)) {
                double d = Math.hypot(page.px(lead.x()) - u, page.py(lead.z()) - v);
                if (d < bestDist) {
                    bestDist = d;
                    wx = lead.x();
                    wz = lead.z();
                    chosenKind = lead.kind().ordinal();
                }
            }
            selectTarget(wx, wz, chosenKind);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void selectTarget(int x, int z, int kindOrd) {
        this.hasTarget = true;
        this.targetX = x;
        this.targetZ = z;
        this.targetKind = kindOrd;
        PacketDistributor.sendToServer(new WallMapTargetPayload(pos, false, x, z, kindOrd));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        zoom = Mth.clamp(zoom - (int) Math.signum(vertical), 1, 3);
        return true;
    }

    /** Общий рендер настенного листа карты (используется и в GUI, и в 3D {@link WallReconMapRenderer}!). */
    static void drawWallSheet(PoseStack pose, MultiBufferSource buffers, ReconPaper p, ItemStack stack,
                              BlockPos hqPos, boolean hasTarget, int targetX, int targetZ,
                              int mx, int my, int light, boolean gui) {
        pose.pushPose();
        quad(pose, buffers, ReconPaper.WALL_PAPER, 0, 0, ReconPaper.W, ReconPaper.H, 0, 1, light, -1);
        float layer = gui ? 1F : 0.4F;
        pose.translate(0, 0, layer);
        var font = Minecraft.getInstance().font;
        String title = Component.translatable("gui.warstuff.wallmap.title").getString();
        font.drawInBatch(title, 26, 12, 0xff000000 | ReconPaper.LIGHT, false, pose.last().pose(),
                buffers, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, light);

        // Координаты штаба + прогресс.
        String coords = "HQ " + hqPos.getX() + " / " + hqPos.getZ();
        font.drawInBatch(coords, 142, 12, 0xff000000 | ReconPaper.INK, false, pose.last().pose(),
                buffers, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, light);
        font.drawInBatch(ReconIntel.progress(stack) + "/9", 246, 12, 0xff000000 | ReconPaper.RED, false,
                pose.last().pose(), buffers, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, light);

        // Кружки зацепок (?).
        for (var lead : ReconIntel.read(stack)) {
            int x = p.px(lead.x()), y = p.py(lead.z());
            int r = 94 / p.scale;
            if (x < ReconPaper.LEFT - r || x > ReconPaper.RIGHT + r || y < ReconPaper.TOP - r || y > ReconPaper.BOTTOM + r) continue;
            for (int i = 0; i < r * 6; i++) {
                double a = 2.0 * Math.PI * i / (r * 6);
                int u = x + (int) Math.round(Math.cos(a) * r);
                int v = y + (int) Math.round(Math.sin(a) * r);
                if (ReconPaper.inside(u, v) && ReconPaper.inside(u + 1, v + 1)) {
                    strip(pose, buffers, u, v, 2, light, CRAYON);
                }
            }
        }

        // Значки объектов.
        pose.translate(0, 0, layer);
        for (var mark : ReconNotes.read(stack)) {
            int x = p.px(mark.x()), y = p.py(mark.z());
            if (!ReconPaper.inside(x, y)) continue;
            sign(pose, buffers, mark.kind(), x - 7, y - 7, 15, light);
        }

        // Синий штабной маркер (позиция настенной карты).
        int hx = p.px(hqPos.getX()), hy = p.py(hqPos.getZ());
        if (ReconPaper.inside(hx, hy)) {
            strip(pose, buffers, hx - 4, hy - 4, 9, light, 0xff1b4b6b);
            strip(pose, buffers, hx - 4, hy + 4, 9, light, 0xff1b4b6b);
            for (int j = -3; j <= 3; j++) {
                strip(pose, buffers, hx - 3, hy + j, 7, light, 0xff3b8cc4);
            }
            strip(pose, buffers, hx - 1, hy - 1, 3, light, 0xfffff4cf);
        }

        // Яркое перекрестие выбранной цели отряда!
        if (hasTarget) {
            int tx = p.px(targetX), ty = p.py(targetZ);
            if (ReconPaper.inside(tx, ty)) {
                pose.translate(0, 0, layer);
                for (int i = -11; i <= 11; i++) {
                    if (Math.abs(i) < 4) continue;
                    if (ReconPaper.inside(tx + i, ty)) strip(pose, buffers, tx + i, ty - 1, 1, light, 0xffd92b1e);
                    if (ReconPaper.inside(tx + i, ty + 1)) strip(pose, buffers, tx + i, ty, 1, light, 0xffffd84d);
                    if (ReconPaper.inside(tx, ty + i)) strip(pose, buffers, tx - 1, ty + i, 2, light, 0xffd92b1e);
                }
                for (int step = 0; step < 32; step++) {
                    double a = 2.0 * Math.PI * step / 32.0;
                    int rx = tx + (int) Math.round(Math.cos(a) * 9.0);
                    int ry = ty + (int) Math.round(Math.sin(a) * 9.0);
                    if (ReconPaper.inside(rx, ry)) strip(pose, buffers, rx, ry, 2, light, 0xffffd84d);
                }
            }
        }

        // Координаты под курсором в GUI.
        if (gui && ReconPaper.inside(mx, my)) {
            String cur = "X " + p.worldX(mx) + "   Z " + p.worldZ(my);
            font.drawInBatch(cur, 298 - font.width(cur), 187, 0xff000000 | ReconPaper.INK, false,
                    pose.last().pose(), buffers, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, light);
        }
        pose.popPose();
    }

    private static void sign(PoseStack pose, MultiBufferSource buffers, Kind kind, int x, int y, int size, int light) {
        float count = SIGN_COUNT;
        quad(pose, buffers, SIGNS, x, y, size, size, kind.ordinal() / count, (kind.ordinal() + 1) / count, light, -1);
    }

    private static void strip(PoseStack pose, MultiBufferSource buffers, int x, int y, int width, int light, int color) {
        var v = buffers.getBuffer(RenderType.text(SIGNS));
        var m = pose.last().pose();
        for (int i = 0; i < 4; i++) {
            v.addVertex(m, x + (i > 0 && i < 3 ? width : 0), y + (i < 2 ? 1 : 0), 0)
                    .setColor(color).setUv(0.469F, 39.5F / (16 * SIGN_COUNT)).setLight(light);
        }
    }

    private static void quad(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture, int x, int y,
                             int w, int h, float top, float bottom, int light, int color) {
        var v = buffers.getBuffer(RenderType.text(texture));
        var m = pose.last().pose();
        v.addVertex(m, x, y + h, 0).setColor(color).setUv(0, bottom).setLight(light);
        v.addVertex(m, x + w, y + h, 0).setColor(color).setUv(1, bottom).setLight(light);
        v.addVertex(m, x + w, y, 0).setColor(color).setUv(1, top).setLight(light);
        v.addVertex(m, x, y, 0).setColor(color).setUv(0, top).setLight(light);
    }
}
