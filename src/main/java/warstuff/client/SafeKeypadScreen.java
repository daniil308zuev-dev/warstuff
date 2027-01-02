package warstuff.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import warstuff.network.SafeUnlockPayload;

/** Интерактивная 4-значная кодовая панель бронированного сейфа (мышь + клавиатура). */
public final class SafeKeypadScreen extends Screen {
    private static final int PANEL_W = 184;
    private static final int PANEL_H = 198;
    private static final String[] KEYS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "CLR", "0", "OK"};

    private final BlockPos safePos;
    private final Component safeTitle;
    private final StringBuilder entered = new StringBuilder();

    private SafeKeypadScreen(BlockPos safePos, String titleKey) {
        super(Component.translatable("gui.warstuff.safe.title"));
        this.safePos = safePos;
        this.safeTitle = Component.translatable(titleKey);
    }

    public static void show(BlockPos safePos, String titleKey) {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null) {
            mc.setScreen(new SafeKeypadScreen(safePos, titleKey));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private float scale() {
        return Math.min(width / 220F, height / 240F);
    }

    private void pressKey(String key) {
        var mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.45F, 1.3F);
        }
        if ("CLR".equals(key)) {
            entered.setLength(0);
        } else if ("OK".equals(key)) {
            submit();
        } else if (entered.length() < 4) {
            entered.append(key);
        }
    }

    private void submit() {
        if (entered.length() != 4) return;
        PacketDistributor.sendToServer(new SafeUnlockPayload(safePos, entered.toString()));
        onClose();
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        if (ch >= '0' && ch <= '9' && entered.length() < 4) {
            pressKey(String.valueOf(ch));
            return true;
        }
        return super.charTyped(ch, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!entered.isEmpty()) {
                entered.deleteCharAt(entered.length() - 1);
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }
        if (minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        float s = scale();
        double lx = (mouseX - width / 2.0) / s + PANEL_W / 2.0;
        double ly = (mouseY - height / 2.0) / s + PANEL_H / 2.0;
        for (int i = 0; i < KEYS.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int bx = 26 + col * 46;
            int by = 78 + row * 27;
            if (lx >= bx && lx <= bx + 40 && ly >= by && ly <= by + 22) {
                pressKey(KEYS[i]);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x80080a0c);
        float s = scale();
        double lx = (mx - width / 2.0) / s + PANEL_W / 2.0;
        double ly = (my - height / 2.0) / s + PANEL_H / 2.0;

        var pose = g.pose();
        pose.pushPose();
        pose.translate(width / 2F, height / 2F, 0);
        pose.scale(s, s, 1F);
        pose.translate(-PANEL_W / 2F, -PANEL_H / 2F, 0);

        // Стальной корпус замка.
        g.fill(-3, -3, PANEL_W + 5, PANEL_H + 5, 0x90000000);
        g.fill(-2, -2, PANEL_W + 2, PANEL_H + 2, 0xff23272b);
        g.fill(0, 0, PANEL_W, PANEL_H, 0xff3b4147);
        g.fill(2, 2, PANEL_W - 2, PANEL_H - 2, 0xff2e3338);
        g.fill(0, 0, PANEL_W, 20, 0xff202428);
        g.drawCenteredString(font, safeTitle, PANEL_W / 2, 6, 0xffd6dce0);

        // Утопленный светодиодный дисплей PIN-кода.
        g.fill(16, 28, PANEL_W - 16, 62, 0xff111614);
        g.fill(17, 29, PANEL_W - 17, 61, 0xff0a130e);
        StringBuilder disp = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if (i > 0) disp.append("   ");
            disp.append(i < entered.length() ? entered.charAt(i) : '_');
        }
        g.drawCenteredString(font, disp.toString(), PANEL_W / 2, 36, entered.length() == 4 ? 0xff62ec8e : 0xffeab84b);
        g.drawCenteredString(font, Component.translatable("gui.warstuff.safe.prompt"), PANEL_W / 2, 50, 0xff6b8274);

        // Сетка 3x4 кнопок клавиатуры.
        for (int i = 0; i < KEYS.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int bx = 26 + col * 46;
            int by = 78 + row * 27;
            boolean hover = lx >= bx && lx <= bx + 40 && ly >= by && ly <= by + 22;
            String key = KEYS[i];
            int bg;
            int fg;
            if ("CLR".equals(key)) {
                bg = hover ? 0xff8c332d : 0xff662622;
                fg = 0xffffd2cc;
            } else if ("OK".equals(key)) {
                boolean ready = entered.length() == 4;
                bg = ready ? (hover ? 0xff2f8a4c : 0xff246b3b) : 0xff363d39;
                fg = ready ? 0xffdcffe6 : 0xff78847d;
            } else {
                bg = hover ? 0xff5a636b : 0xff464d54;
                fg = 0xffeef2f5;
            }
            g.fill(bx, by, bx + 40, by + 22, 0xff191c1f);
            g.fill(bx + 1, by + 1, bx + 39, by + 21, bg);
            g.fill(bx + 1, by + 1, bx + 39, by + 2, 0x30ffffff);
            Component label = "CLR".equals(key) ? Component.translatable("gui.warstuff.safe.clear")
                    : "OK".equals(key) ? Component.translatable("gui.warstuff.safe.enter")
                    : Component.literal(key);
            g.drawCenteredString(font, label, bx + 20, by + 7, fg);
        }

        pose.popPose();
    }
}
