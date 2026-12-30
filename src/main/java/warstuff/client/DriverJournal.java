package warstuff.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A field sketch drawn from above. Front of truck points up, passenger wheel points right. */
public final class DriverJournal extends Screen {
    private static final int INK = 0xff392f22, RUST = 0xff9b3925, CANVAS = 0xff384838;
    private final Component story, driver;
    private final int distance;

    private DriverJournal(int serial, int distance) {
        super(Component.translatable("item.warstuff.convoy_log"));
        driver = Component.translatable("convoy.warstuff.driver", String.format(Locale.ROOT, "%03d", serial));
        story = Component.translatable("convoy.warstuff.story." + (serial & 1), distance);
        this.distance = distance;
    }

    public static void show(int serial, int distance) {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null) mc.setScreen(new DriverJournal(serial, distance));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x700b1515);
        float scale = Math.min(width / 328f, height / 182f);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(width/2f, height/2f, 0);
        pose.scale(scale, scale, 1);
        pose.translate(-150, -78, 0);
        g.fill(-2, -2, 305, 162, 0x80000000);
        g.fill(-4, -4, 304, 160, CANVAS);
        g.fill(0, 0, 300, 156, 0xffc69e60);
        g.fill(2, 2, 298, 154, 0xffecd39e);
        for (int y=40; y<132; y+=12) g.fill(12,y,287,y+1,0x33776544);
        g.fill(0, 0, 300, 24, 0xff23382e);
        g.fill(10, 7, 14, 17, 0xffdb632e);
        g.drawString(font,title,21,8,0xffffedbf,false);
        g.drawString(font,"01 / 01",248,8,0xffeab96b,false);
        g.fill(180, 29, 181, 129, 0x6654412c);
        int y=44;
        for (var line : font.split(story, 157)) {
            g.drawString(font,line,14,y,INK,false);
            y+=12;
        }
        g.fill(11,131,288,132,INK);
        g.drawString(font,driver,14,139,RUST,false);
        // Cab, split windshield, canvas bed and three pairs of tyres.
        g.fill(198,45,229,117,INK);
        g.fill(201,48,226,66,CANVAS);
        g.fill(202,57,212,62,0xffaec6af);
        g.fill(215,57,225,62,0xffaec6af);
        g.fill(201,69,226,114,0xff74764d);
        for (int i=75;i<114;i+=9) g.fill(201,i,226,i+2,CANVAS);
        for (int i : new int[]{51,92,105}) {
            g.fill(194,i,199,i+9,INK);
            g.fill(228,i,233,i+9,INK);
        }
        g.fill(227,50,234,61,RUST);
        for (int i=236;i<=277;i+=6) g.fill(i,54,i+4,56,RUST);
        for (int i=0;i<6;i++) g.fill(281-i,54-i,283-i,56+i,RUST);
        g.drawCenteredString(font,Integer.toString(distance),258,39,RUST);
        pose.popPose();
    }
}
