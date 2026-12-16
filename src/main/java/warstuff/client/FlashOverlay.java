package warstuff.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import warstuff.WarStuff;

/**
 * Экранная вспышка флешбанга: белая пелена на мгновение и плавное угасание около 1.2 с.
 *
 * <p>Это главное визуальное отличие от дымовой гранаты: дым - долгое облако в мире, а
 * флешбанг - мгновенный свет, бьющий по глазам. Сила берётся из пакета
 * ({@code warstuff:flash}): она тем больше, чем ближе игрок к подрыву и чем прямее он
 * смотрит в сторону вспышки.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class FlashOverlay {
    /** Полная длительность засветки, мс. */
    private static final long DURATION_MS = 1200L;
    /** Доля времени, которую пелена держится почти белой, прежде чем угаснуть. */
    private static final float HOLD = 0.07F;

    private static long startMs = -1L;
    private static float strength;

    private FlashOverlay() {
    }

    /** Запустить вспышку силой 0..1. Слабая вспышка не перебивает уже идущую сильную. */
    public static void trigger(float value) {
        float clamped = Mth.clamp(value, 0.0F, 1.0F);
        if (clamped <= 0.01F) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean active = startMs >= 0 && now - startMs < DURATION_MS;
        if (active && clamped < strength * 0.6F) {
            return;
        }
        startMs = now;
        strength = clamped;
    }

    /** Рисуется поверх всего интерфейса. */
    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (startMs < 0) {
            return;
        }
        long elapsed = System.currentTimeMillis() - startMs;
        if (elapsed >= DURATION_MS || strength <= 0.01F) {
            startMs = -1L;
            return;
        }
        float t = (float) elapsed / (float) DURATION_MS;
        float fade = t < HOLD ? 1.0F : (float) Math.pow((1.0F - t) / (1.0F - HOLD), 2.0);
        float alpha = strength * 0.95F * fade;
        if (alpha <= 0.004F) {
            return;
        }
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        // тёплый белый: в первый миг почти чистый белый, затем уходит в желтизну
        int rgb = t < HOLD ? 0xFFFFFF : 0xFFF6E0;
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (a << 24) | rgb);
    }

    /** Идентификатор слоя для {@code RegisterGuiLayersEvent}. */
    public static ResourceLocation layerId() {
        return ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "flash");
    }
}
