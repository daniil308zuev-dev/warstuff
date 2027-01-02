package warstuff.worldgen;

/**
 * Одна ячейка на квадрат STEP×STEP чанков. Ряды сдвинуты независимо и не требуют загрузки соседей.
 * Здесь только арифметика: какой чанк ячейки основной и какая постройка ей назначена.
 * Подходящее место рядом с основным чанком выбирает {@link SitePlanner}.
 */
final class SiteLayout {
    /** Шаг сетки по умолчанию, в чанках. Меняется настройкой site_spacing. */
    static final int STEP = 34;
    /** Проб точки внутри выбранного чанка. */
    static final int TRIALS = 64;
    /** На сколько чанков постройку можно сдвинуть от основного чанка ячейки. */
    static final int REACH = 6;

    /** Основной чанк ячейки и тип её постройки. */
    record Slot(int x, int z, String type) {}

    private SiteLayout() {}

    // Only this parity group is eligible. The nearest other slot in the same
    // group is at least 68 chunks away, even across independently shifted rows.
    static boolean allowsTruck(String type) {
        return "military_base".equals(type) || "radio_tower".equals(type) || "underground_complex".equals(type);
    }

    static int wheelOffset(int step) {
        return switch (step & 3) { case 0 -> -3; case 1 -> 1; case 2 -> -7; default -> -1; };
    }

    static int lateralOffset(int step) {
        return switch (step >> 2) { case 0 -> 0; case 1 -> -6; case 2 -> 6; default -> 3; };
    }

    static String selectType(long seed, int chunkX, int chunkZ) {
        Slot slot = near(seed, STEP, 0, chunkX, chunkZ);
        return slot == null ? null : slot.type();
    }

    /** Ячейка, чей основной чанк лежит не дальше reach чанков по каждой оси, или null. */
    static Slot near(long seed, int step, int reach, int chunkX, int chunkZ) {
        // Фаза по Z общая для мира, по X общая для ряда. Ближайшие края основных чанков
        // разделены 34×16−15 = 529 блоками, для одной группы 68×16−15 = 1073. Сдвиг до
        // REACH чанков с обеих сторон уменьшает эти зазоры до 337 и 881 блока.
        int phaseZ = Math.floorMod(mix(seed, 0, 0), 2 * step);
        int cellZ = Math.floorDiv(chunkZ - phaseZ + reach, step);
        int z = cellZ * step + phaseZ;
        if (chunkZ - z > reach) return null;
        int phaseX = Math.floorMod(mix(seed ^ 0x632BE59BD9B4E019L, 0, cellZ), 2 * step);
        int cellX = Math.floorDiv(chunkX - phaseX + reach, step);
        int x = cellX * step + phaseX;
        if (chunkX - x > reach) return null;
        return new Slot(x, z, type(seed, cellX, cellZ));
    }

    private static String type(long seed, int cellX, int cellZ) {
        // Внутри каждой группы места вдоль ряда получают чередующиеся
        // назначения. Начало цикла зависит от сида и ряда, включая отрицательные X.
        int index = Math.floorDiv(cellX, 2);
        int phase = Math.floorMod(mix(seed ^ 0xD1B54A32D192ED03L, cellX & 1, cellZ), 12);
        int slot = index + phase;
        if ((cellZ & 1) == 0) {
            if ((cellX & 1) == 0) {
                return slot % 3 == 0 ? "camp_bunker" : "abandoned_camp";
            }
            return (slot & 1) == 0 ? "field_medical_post" : "supply_post";
        }
        if ((cellX & 1) == 0) {
            return (slot & 1) == 0 ? "helicopter_wreck" : "checkpoint";
        }
        // База требует сухого участка 23×21, поэтому получает два шанса из четырёх.
        return switch (slot & 3) {
            case 0 -> "radio_tower";
            case 2 -> "underground_complex";
            default -> "military_base";
        };
    }

    // Чётные биты номера пробы задают X, нечётные задают Z. Сначала шаг 8,
    // затем шаги 4 и 2. Все точки остаются в исходном чанке.
    static int retryCoord(int start, int step) {
        int offset = (step & 1) * 8 + (step & 4) + ((step & 16) >> 3);
        return (start & ~15) + ((start + offset) & 15);
    }

    static long mix(long seed, int a, int b) {
        long h = seed;
        h ^= a * 0x9E3779B97F4A7C15L;
        h = Long.rotateLeft(h, 27);
        h ^= b * 0xC2B2AE3D27D4EB4FL;
        h = Long.rotateLeft(h, 31);
        h ^= (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h ^= (h >>> 33);
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= (h >>> 33);
        return h;
    }
}
