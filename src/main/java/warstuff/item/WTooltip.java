package warstuff.item;

import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * Единый стиль строк тултипов.
 *
 * <p>Характеристики - серым ({@link #stat}), подсказки по управлению - тёмно-серым курсивом
 * ({@link #hint}). Числа форматируются через {@link #num}: целые без дробной части
 * (6.0 -> "6"), дробные с одним знаком (2.5 -> "2.5").</p>
 */
public final class WTooltip {
    private WTooltip() {
    }

    public static Component stat(String key, Object... args) {
        return Component.translatable(key, args).withStyle(ChatFormatting.GRAY);
    }

    public static Component hint(String key, Object... args) {
        return Component.translatable(key, args).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
    }

    /** Число для подстановки в строку перевода. */
    public static String num(double value) {
        if (Math.abs(value - Math.rint(value)) < 1e-6) {
            return Integer.toString((int) Math.rint(value));
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
