package warstuff.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import warstuff.registry.WBlocks;

/**
 * Поиск ближайшего замаскированного бункера (2.7). Используется креативной командой
 * {@code /warstuffbunker} и предметом «Детектор бункеров».
 *
 * <p>Бункер ищется по блоку люка: он лежит заподлицо с поверхностью, поэтому в колонке
 * люка это самый верхний твёрдый блок (высота по {@code WORLD_SURFACE} минус один). Чтобы
 * не пропустить бункер под нависающими листьями или снегом, от верха колонки вниз
 * проверяется до {@value #DEPTH} блоков. Обход идёт кольцами чанков от центра: сначала
 * ближние чанки, потом дальше; чанки при необходимости загружаются/генерируются, поэтому
 * команда находит и те бункеры, которые ещё не были сгенерированы до этого момента.</p>
 */
public final class BunkerLocator {
    /** Радиус поиска по умолчанию, в чанках (12 чанков = 192 блока). */
    public static final int DEFAULT_RADIUS_CHUNKS = 12;
    /** Максимальный радиус поиска, в чанках. */
    public static final int MAX_RADIUS_CHUNKS = 48;
    /** Сколько блоков сверху вниз проверять в колонке (листва/снег над люком). */
    private static final int DEPTH = 10;

    private static final String[] DIRECTIONS = {
            "north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"
    };

    private BunkerLocator() {
    }

    /** Найденный бункер: точка установки (уровень поверхности), цвет и расстояние до центра поиска. */
    public record Result(BlockPos origin, int color, double distance) {
    }

    /** Итог поиска: найденный бункер (или null) и сколько чанков пришлось просмотреть. */
    public record Search(Result found, int scannedChunks) {
    }

    public static Search findNearest(ServerLevel level, BlockPos center, int radiusChunks) {
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        int radius = Math.max(0, Math.min(radiusChunks, MAX_RADIUS_CHUNKS));
        int scanned = 0;

        for (int ring = 0; ring <= radius; ring++) {
            Result best = null;
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    int chunkX = centerChunkX + dx;
                    int chunkZ = centerChunkZ + dz;
                    // Загрузка/генерация чанка: для новых чанков сработает и генерация бункера.
                    level.getChunk(chunkX, chunkZ);
                    scanned++;
                    Result found = scanChunk(level, chunkX, chunkZ, center);
                    if (found != null && (best == null || found.distance() < best.distance())) {
                        best = found;
                    }
                }
            }
            if (best != null) {
                return new Search(best, scanned);
            }
        }
        return new Search(null, scanned);
    }

    /** Ищет люк в чанке и возвращает первый найденный бункер (origin - на уровень выше люка). */
    private static Result scanChunk(ServerLevel level, int chunkX, int chunkZ, BlockPos center) {
        int minY = level.getMinBuildHeight();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = (chunkX << 4) + lx;
                int wz = (chunkZ << 4) + lz;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
                for (int k = 0; k < DEPTH; k++) {
                    int y = top - 1 - k;
                    if (y < minY) {
                        break;
                    }
                    pos.set(wx, y, wz);
                    int color = hatchColor(level.getBlockState(pos));
                    if (color >= 0) {
                        BlockPos origin = new BlockPos(wx, y + 1, wz);
                        return new Result(origin, color, Math.sqrt(origin.distSqr(center)));
                    }
                }
            }
        }
        return null;
    }

    /** Цвет камуфляжа по блоку люка: 0 - лес, 1 - пустыня, 2 - снег; -1 - не люк. */
    public static int hatchColor(BlockState state) {
        if (state.is(WBlocks.WCAMOHATCH_F.get())) {
            return 0;
        }
        if (state.is(WBlocks.WCAMOHATCH_D.get())) {
            return 1;
        }
        if (state.is(WBlocks.WCAMOHATCH_S.get())) {
            return 2;
        }
        return -1;
    }

    /** Ключ направления от центра к цели: north/northeast/east/... (север - отрицательный Z). */
    public static String directionKey(BlockPos center, BlockPos target) {
        double dx = target.getX() - center.getX();
        double dz = target.getZ() - center.getZ();
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        int index = (int) Math.floor(((angle + 22.5 + 360.0) % 360.0) / 45.0);
        return DIRECTIONS[index % 8];
    }

    /** Ключ цвета камуфляжа: forest/desert/snow. */
    public static String colorKey(int color) {
        return switch (color) {
            case 1 -> "desert";
            case 2 -> "snow";
            default -> "forest";
        };
    }

    /** Строка «Ближайший бункер: x, y, z (примерно N блоков, направление: ..., камуфляж: ...)». */
    public static Component describe(Result result, BlockPos center) {
        BlockPos origin = result.origin();
        String coords = origin.getX() + ", " + origin.getY() + ", " + origin.getZ();
        String distance = Integer.toString((int) Math.round(result.distance()));
        Component direction = Component.translatable("command.warstuff.bunker.dir." + directionKey(center, origin));
        Component color = Component.translatable("command.warstuff.bunker.color." + colorKey(result.color()));
        return Component.translatable("command.warstuff.bunker.found", coords, distance, direction, color);
    }
}
