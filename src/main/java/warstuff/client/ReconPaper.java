package warstuff.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import warstuff.WarStuff;
import warstuff.item.ReconNotes;
import warstuff.network.SurveyPayload;

/** Лист в координатах пикселей. Один и тот же оттиск для рук и развёрнутой карты. */
final class ReconPaper {
    static final int W = 320, H = 208, CX = 160, CZ = 104;
    static final int LEFT = 16, TOP = 28, RIGHT = W - LEFT, BOTTOM = H - TOP;
    static final int INK = 0x293e33, RED = 0x9f3924, LIGHT = 0xffedbd;
    private static final int[] TYPES = {0xdfcb9c, 0x78a9b2, 0xb9bf84, 0x789659,
            0xead193, 0xe1e1c6, 0xbdb28e, 0x957753};
    static final ResourceLocation PAPER = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "dynamic/recon");
    static final ResourceLocation WALL_PAPER = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "dynamic/recon_wall");
    private static DynamicTexture texture;
    private static ReconPaper current;
    private static DynamicTexture wallTexture;
    private static ReconPaper wallCurrent;

    final int cx, cz, scale;
    private final SurveyPayload terrain;
    private final ReconNotes.Bearing bearing;
    private final int range;

    private ReconPaper(int x, int z, int scale, SurveyPayload terrain, ReconNotes.Bearing bearing, int range) {
        this.cx = x;
        this.cz = z;
        this.scale = scale;
        this.terrain = terrain;
        this.bearing = bearing;
        this.range = range;
    }

    // scale = 1, 2, 3 полублока на пиксель. Якорь привязан к сетке мира.
    static ReconPaper get(int x, int z, int scale, SurveyPayload terrain, ReconNotes.Bearing bearing, int range) {
        int cx = Math.floorDiv(x + scale, scale * 2) * scale * 2;
        int cz = Math.floorDiv(z + scale, scale * 2) * scale * 2;
        if (current == null || current.cx != cx || current.cz != cz || current.scale != scale
                || range != current.range || terrain != current.terrain || !java.util.Objects.equals(current.bearing, bearing)) {
            current = new ReconPaper(cx, cz, scale, terrain, bearing, range);
            if (texture == null) {
                texture = new DynamicTexture(W, H, true);
                Minecraft.getInstance().getTextureManager().register(PAPER, texture);
            }
            current.paint(texture.getPixels());
            texture.upload();
        }
        return current;
    }

    static ReconPaper getWall(int x, int z, int scale, SurveyPayload terrain, ReconNotes.Bearing bearing, int range) {
        int cx = Math.floorDiv(x + scale, scale * 2) * scale * 2;
        int cz = Math.floorDiv(z + scale, scale * 2) * scale * 2;
        if (wallCurrent == null || wallCurrent.cx != cx || wallCurrent.cz != cz || wallCurrent.scale != scale
                || range != wallCurrent.range || terrain != wallCurrent.terrain || !java.util.Objects.equals(wallCurrent.bearing, bearing)) {
            wallCurrent = new ReconPaper(cx, cz, scale, terrain, bearing, range);
            if (wallTexture == null) {
                wallTexture = new DynamicTexture(W, H, true);
                Minecraft.getInstance().getTextureManager().register(WALL_PAPER, wallTexture);
            }
            wallCurrent.paint(wallTexture.getPixels());
            wallTexture.upload();
        }
        return wallCurrent;
    }

    static void reset() {
        current = null;
        if (texture != null) Minecraft.getInstance().getTextureManager().release(PAPER);
        texture = null;
        wallCurrent = null;
        if (wallTexture != null) Minecraft.getInstance().getTextureManager().release(WALL_PAPER);
        wallTexture = null;
    }

    int worldX(double x) { return cx + (int)Math.round((x - CX) * scale * .5); }
    int worldZ(double y) { return cz + (int)Math.round((y - CZ) * scale * .5); }
    int px(int x) { return CX + (x - cx) * 2 / scale; }
    int py(int z) { return CZ + (z - cz) * 2 / scale; }
    static boolean inside(double x, double y) {
        return x >= LEFT && x < RIGHT && y >= TOP && y < BOTTOM;
    }

    private int landscape(int x, int y) {
        int wx = worldX(x), wz = worldZ(y);
        int sample = terrain == null ? 0 : terrain.sample(wx, wz);
        int type = sample >> 5, height = sample & 31;
        int color = TYPES[type];
        if (type != 0) {
            int n = terrain.sample(wx, wz - 2), w = terrain.sample(wx - 2, wz);
            boolean coast = n >> 5 == 1 || w >> 5 == 1;
            if (type == 1) {
                if (!coast || (w >> 5) != 1 || (n >> 5) != 1) color = 0x508897;
                else if (wz % 8 == 0 && Math.floorMod(wx + wz, 22) < 6) color = 0x9cc0ba;
            } else if (coast) {
                color = 0x6e835b;
            } else if (type == 2 || type == 4 || type == 6) {
                // Тонкие горизонтали и штриховка северных склонов.
                if ((n >> 5 == type && (n & 28) != (height & 28))
                        || (w >> 5 == type && (w & 28) != (height & 28))) color = shade(color, -27);
                else if (n >> 5 == type && (n & 31) != height) color = shade(color, (n & 31) > height ? -11 : 10);
            } else if (type == 3) color = shade(color, 4 * (height % 5) - 10);
        }
        int grid = scale * 16;
        boolean gx = Math.floorMod(x - CX + (cx / scale) * 2, 32) == 0;
        boolean gz = Math.floorMod(y - CZ + (cz / scale) * 2, 32) == 0;
        if (gx || gz) color = shade(color, gx && gz ? -74 : -23);
        if (Math.abs(Math.floorMod(wx + grid/2, grid) - grid/2) <= 2 && gz
                || Math.abs(Math.floorMod(wz + grid/2, grid) - grid/2) <= 2 && gx) color = INK;
        return color;
    }

    private void paint(NativeImage image) {
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int edge = Math.min(Math.min(x, W - 1 - x), Math.min(y, H - 1 - y));
            int noise = (int)(Mth.getSeed(x, 27, y) & 15) - 8;
            int nick = (int)(Mth.getSeed(x / 4, 93, y / 4) & 3);
            int corner = Math.min(x, W-1-x) + Math.min(y,H-1-y);
            if (edge < nick / 2 || corner < 5 || (edge < 3 && noise == 7 && nick == 3)) {
                image.setPixelRGBA(x, y, 0);
                continue;
            }
            int color = edge <= 1 ? 0x71472a : edge <= 3 ? 0xaf7843 : edge <= 5 ? 0xc29560 : 0xe4cb95;
            if (inside(x, y)) {
                color = landscape(x, y);
            } else if (x >= LEFT - 2 && x <= RIGHT + 1 && y >= TOP - 2 && y <= BOTTOM + 1) {
                color = INK;
                if (x == LEFT - 1 || y == TOP - 1 || x == RIGHT || y == BOTTOM) color = LIGHT;
            } else if (y >= 9 && y <= 22 && x >= 14 && x <= 131) {
                color = x < 22 ? RED : INK;
            }
            if (edge < 12) color = shade(color, -2 * (12 - edge) - nick * 3);
            int fold = x % 80;
            int crease = fold == 0 || y == CZ ? -23 : fold == 1 || y == CZ + 1 ? 19 : fold >= 77 ? -7 : 0;
            pixel(image, x, y, shade(color, crease + noise));
        }
        // Рамка с делениями и линейка из четырёх отрезков.
        for (int i = 0; i < RIGHT - LEFT; i++) {
            int c = (i / 8 & 1) == 1 ? INK : LIGHT;
            pixel(image, LEFT + i, TOP - 2, c);
            pixel(image, LEFT + i, BOTTOM + 1, c);
        }
        for (int i = 0; i < 64; i++) for (int j = 0; j < 4; j++) {
            pixel(image, 44 + i, 189 + j, j == 0 || j == 3 || (i / 16 & 1) == 0 || i == 63 ? INK : LIGHT);
        }
        if (bearing != null) bearing(image);
        compass(image, 280, 51);
    }

    private void bearing(NativeImage image) {
        int x = px(bearing.x()), y = py(bearing.z());
        double angle = Math.toRadians(bearing.degrees());
        boolean near = bearing.strength() == 5;
        int length = near ? 360 : range * 2 / scale;
        for (int i = 0; i < length; i++) {
            if (!near && i % 10 > 5) continue;
            double theta = near ? Math.toRadians(i) : angle;
            int r = near ? 13 : i;
            int u = x - (int)Math.round(Math.sin(theta) * r);
            int v = y + (int)Math.round(Math.cos(theta) * r);
            if (inside(u, v) && inside(u + 1, v + 1)) {
                pixel(image, u, v, 0x8c401e);
                pixel(image, u + 1, v, 0xf8ba4c);
                pixel(image, u, v + 1, 0xf8ba4c);
            }
        }
    }

    private static void compass(NativeImage image, int x, int y) {
        for (int u = -16; u <= 16; u++) for (int v = -16; v <= 16; v++) {
            int r = u*u + v*v;
            if (r <= 256) pixel(image, x+u, y+v, r >= 210 ? INK : 0xeedaa5);
            if (Math.abs(u) * 3 + Math.abs(v) <= 13) pixel(image, x+u, y+v, v < 0 ? RED : INK);
            else if (Math.abs(v) * 3 + Math.abs(u) <= 12) pixel(image, x+u, y+v, 0x836642);
            if (r <= 4) pixel(image, x+u, y+v, LIGHT);
        }
    }

    private static int shade(int color, int amount) {
        return Mth.clamp((color >> 16) + amount, 0, 255) << 16
                | Mth.clamp((color >> 8 & 255) + amount, 0, 255) << 8
                | Mth.clamp((color & 255) + amount, 0, 255);
    }

    private static void pixel(NativeImage image, int x, int y, int color) {
        image.setPixelRGBA(x, y, 0xff000000 | (color & 255) << 16 | color & 0xff00 | color >> 16);
    }
}
