package warstuff.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Ретро-экран военного ЭЛТ-терминала серверной и командного центра (4.0.0). */
public final class ComplexTerminalScreen extends Screen {
    private final boolean command;
    private final String safeCode;
    private final boolean intelSynced;

    private ComplexTerminalScreen(boolean command, String safeCode, boolean intelSynced) {
        super(Component.translatable(command
                ? "gui.warstuff.terminal.command.title" : "gui.warstuff.terminal.server.title"));
        this.command = command;
        this.safeCode = safeCode;
        this.intelSynced = intelSynced;
    }

    public static void show(boolean command, String safeCode, boolean intelSynced) {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null) {
            mc.setScreen(new ComplexTerminalScreen(command, safeCode, intelSynced));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x85060b08);
        float scale = Math.min(width / 348F, height / 218F);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(width / 2F, height / 2F, 0);
        pose.scale(scale, scale, 1F);
        pose.translate(-160, -96, 0);

        int accent = command ? 0xffe8c148 : 0xff54e884;
        int dim = command ? 0xff92843e : 0xff2f8c4e;
        int screenBg = command ? 0xff141c12 : 0xff0d1c14;

        // Внешний бронированный корпус монитора с винтами по углам.
        g.fill(-4, -4, 326, 198, 0x90000000);
        g.fill(-6, -6, 324, 196, 0xff2c3330);
        g.fill(-4, -4, 322, 194, 0xff46504a);
        g.fill(0, 0, 318, 190, 0xff1f2523);
        for (int sx : new int[]{-2, 316}) {
            for (int sy : new int[]{-2, 188}) {
                g.fill(sx, sy, sx + 4, sy + 4, 0xff6b7570);
                g.fill(sx + 1, sy + 1, sx + 3, sy + 3, 0xff252a28);
            }
        }

        // Утопленный ЭЛТ-экран со строчной развёрткой.
        g.fill(6, 6, 312, 184, screenBg);
        for (int y = 8; y < 182; y += 3) {
            g.fill(6, y, 312, y + 1, 0x18000000);
        }

        // Шапка узла.
        g.fill(10, 10, 308, 28, command ? 0xff2a2b16 : 0xff163322);
        g.fill(10, 27, 308, 28, accent);
        g.drawString(font, title, 16, 15, accent, false);
        g.fill(294, 15, 302, 23, accent);

        // Статус энергосети и 4 секции.
        g.drawString(font, Component.translatable("gui.warstuff.terminal.status_online"), 16, 36, accent, false);
        g.fill(14, 48, 304, 49, dim);
        g.drawString(font, Component.translatable("gui.warstuff.terminal.sections"), 16, 54, 0xffb8f0c8, false);
        g.drawString(font, Component.translatable("gui.warstuff.terminal.sections2"), 16, 66, 0xffb8f0c8, false);
        g.fill(14, 78, 304, 79, dim);

        // Системная запись терминала.
        String log1Key = command ? "gui.warstuff.terminal.command.log1" : "gui.warstuff.terminal.server.log1";
        String log2Key = command ? "gui.warstuff.terminal.command.log2" : "gui.warstuff.terminal.server.log2";
        int y = 85;
        for (var line : font.split(Component.translatable(log1Key), 286)) {
            g.drawString(font, line, 16, y, 0xff9ad6a8, false);
            y += 10;
        }

        // Выделенный блок с 4-значным PIN-кодом сейфа.
        int boxY = Math.max(108, y + 4);
        g.fill(14, boxY, 304, boxY + 34, 0xff09140e);
        g.fill(14, boxY, 304, boxY + 1, accent);
        g.fill(14, boxY + 33, 304, boxY + 34, accent);
        g.fill(14, boxY, 15, boxY + 34, accent);
        g.fill(303, boxY, 304, boxY + 34, accent);
        g.drawString(font, Component.translatable(log2Key), 22, boxY + 6, 0xffc8f2d4, false);

        String spaced = safeCode.length() == 4
                ? safeCode.charAt(0) + "  " + safeCode.charAt(1) + "  " + safeCode.charAt(2) + "  " + safeCode.charAt(3)
                : safeCode;
        g.drawCenteredString(font, "[  " + spaced + "  ]", 159, boxY + 19, accent);

        // Разведсвязь на командном терминале.
        if (command) {
            Component reconLine = Component.translatable(intelSynced
                    ? "gui.warstuff.terminal.intel_synced" : "gui.warstuff.terminal.intel_hint");
            int ry = boxY + 39;
            for (var line : font.split(reconLine, 286)) {
                g.drawString(font, line, 16, ry, intelSynced ? 0xff76f09c : 0xffd2b65a, false);
                ry += 9;
            }
        }

        Component closeHint = Component.translatable("gui.warstuff.terminal.close");
        g.drawString(font, closeHint, 304 - font.width(closeHint), 171, dim, false);
        pose.popPose();
    }
}
