package warstuff.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import warstuff.WarStuff;
import warstuff.item.MilitaryPaper;
import warstuff.item.MilitaryPaper.Sheet;
import warstuff.item.ReconNotes;
import warstuff.network.AssemblePayload;
import warstuff.registry.WItems;

@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class ReconDocuments extends Screen {
    private static final int DARK = 0xff1b302b, GREEN = 0xff384c3b, INK = 0xff393726;
    private static final int CREAM = 0xfffaedc5, GOLD = 0xffeabe71, RUST = 0xff92351e;
    private final Sheet sheet;
    private final BlockPos table;
    private int wait;

    private ReconDocuments(Sheet sheet, BlockPos table) {
        super(tr("title"));
        this.sheet = sheet;
        this.table = table;
    }

    public static void openTable(BlockPos pos) {
        Minecraft.getInstance().setScreen(new ReconDocuments(null, pos.immutable()));
    }

    @SubscribeEvent
    public static void read(PlayerInteractEvent.RightClickItem event) {
        var mc = Minecraft.getInstance();
        if (event.getLevel().isClientSide && event.getLevel().dimension() == Level.OVERWORLD
                && event.getEntity() == mc.player && event.getItemStack().getItem() instanceof MilitaryPaper paper
                && paper.sheet.target != null && !mc.player.getCooldowns().isOnCooldown(paper)) {
            mc.setScreen(new ReconDocuments(paper.sheet, null));
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void tick() {
        if (wait > 0) wait--;
        var player = minecraft.player;
        if (player == null || !player.isAlive() || (table != null && (!player.canInteractWithBlock(table, 0)
                || !player.level().getBlockState(table).is(Blocks.CARTOGRAPHY_TABLE)
                || !MilitaryPaper.fragment(player.getMainHandItem())))) onClose();
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui.warstuff.recon." + key, args);
    }

    private float ratio() { return Math.min(width / 400F, height / 243F); }
    private double x(double mouse) { return (mouse - width / 2.0) / ratio() + 184; }
    private double y(double mouse) { return (mouse - height / 2.0) / ratio() + 108; }

    private void text(GuiGraphics g, Component text, int x, int y, int color, int maxWidth, boolean center) {
        int w = font.width(text);
        float size = Math.min(1F, maxWidth / (float)Math.max(1, w));
        g.pose().pushPose();
        g.pose().translate(center ? x - w * size * .5F : x, y, 0);
        g.pose().scale(size, size, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void sprite(GuiGraphics g, String path, int x, int y, int w, int h, int tw, int th) {
        RenderSystem.enableBlend();
        g.blit(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "textures/" + path + ".png"),
                x, y, w, h, 0F, 0F, tw, th, tw, th);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (minecraft.player == null) return;
        g.fill(0, 0, width, height, 0x99101612);
        g.pose().pushPose();
        g.pose().translate(width * .5, height * .5, 0);
        g.pose().scale(ratio(), ratio(), 1);
        g.pose().translate(-184, -108, 0);
        if (table == null) page(g);
        else workbench(g, overButton(x(mouseX), y(mouseY)));
        g.pose().popPose();
    }

    private void page(GuiGraphics g) {
        g.fill(57, 16, 319, 208, 0x77000000);
        sprite(g, "gui/recon_archive", 53, 12, 262, 192, 262, 192);
        text(g, tr("archive"), 76, 29, RUST, 150, false);
        text(g, Component.literal("N° 0" + (sheet.ordinal() - 2)), 264, 29, INK, 40, false);
        text(g, Component.translatable("item.warstuff." + sheet.id), 76, 62, DARK, 217, false);
        int y = 80;
        for (var line : font.split(tr("body." + sheet.id), 167)) {
            g.drawString(font, line, 76, y, INK, false);
            y += 11;
        }
        text(g, tr("target", Component.translatable("gui.warstuff.map." + sheet.target.name().toLowerCase(java.util.Locale.ROOT))),
                76, 156, RUST, 215, false);
        text(g, tr(ReconNotes.find(minecraft.player).isEmpty() ? "saved" : "recorded"), 76, 182, INK, 215, false);
        text(g, tr("close"), 184, 211, CREAM, 150, true);
    }

    private void workbench(GuiGraphics g, boolean hover) {
        var items = AssemblePayload.parts(minecraft.player);
        boolean ready = items.size() == 3 && wait == 0;
        g.fill(3, 4, 371, 220, 0x99000000);
        g.fill(0, 0, 368, 216, DARK);
        g.fill(2, 2, 366, 214, 0xff9f8857);
        g.fill(3, 3, 365, 213, DARK);
        g.fill(12, 13, 16, 23, 0xffc65936);
        text(g, tr("title"), 22, 14, CREAM, 230, false);
        text(g, tr("parts", items.size()), 275, 14, GOLD, 86, false);
        g.fill(12, 32, 356, 33, 0xff526455);
        for (int i = 0; i < MilitaryPaper.PARTS.size(); i++) {
            var part = MilitaryPaper.PARTS.get(i);
            int cx = 66 + i * 118;
            boolean have = items.containsKey(part);
            g.fill(cx-54, 42, cx+54, 156, have ? 0xffebd29b : 0xff344137);
            g.fill(cx-54, 42, cx+54, 45, have ? GOLD : 0xff657061);
            text(g, Component.literal("0" + (i + 1)), cx-47, 51, have ? 0xff856638 : 0xffa4ad93, 16, false);
            if (have) {
                sprite(g, "item/" + part.id, cx-31, 51, 62, 62, 32, 32);
                sprite(g, "gui/recon_stamp", cx+19, 85, 28, 28, 40, 40);
            } else {
                g.fill(cx-17, 64, cx+17, 103, 0xff526053);
                g.fill(cx-16, 65, cx+16, 102, DARK);
                text(g, Component.literal("?"), cx, 80, GOLD, 20, true);
            }
            text(g, Component.translatable("item.warstuff." + part.id), cx, 118, have ? INK : CREAM, 99, true);
            text(g, tr("source." + part.id), cx, 136, have ? 0xff75562f : GOLD, 98, true);
        }
        g.fill(12, 166, 356, 204, ready ? (hover ? 0xff587344 : GREEN) : 0xff2e3b34);
        if (ready) {
            sprite(g, "item/wreconmap", 99, 171, 28, 28, 16, 16);
            text(g, tr("assemble"), 199, 181, CREAM, 136, true);
        } else text(g, tr(wait > 0 ? "binding" : "missing"), 184, 181, GOLD, 318, true);
    }

    private static boolean overButton(double x, double y) { return x >= 12 && x < 356 && y >= 166 && y < 204; }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (table == null || button != 0 || !overButton(x(x), y(y)) || wait > 0
                || AssemblePayload.parts(minecraft.player).size() != 3) return false;
        PacketDistributor.sendToServer(new AssemblePayload(table));
        wait = 20;
        return true;
    }
}
