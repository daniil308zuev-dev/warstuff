package warstuff.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import warstuff.block.CampHatchBlock;
import warstuff.item.ReconNotes;
import warstuff.registry.WBlocks;

/**
 * Поиск ближайшего замаскированного бункера (2.7). Используется креативной командой
 * {@code /warstuffbunker} и предметом «Детектор бункеров».
 *
 * <p>Проверяем известную разведке точку и загруженные чанки (в том числе старые
 * бункеры без кейса). Генерация всей области на серверном потоке прерывала игру
 * на десятки секунд даже при небольшом радиусе.</p>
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
        int blocks = radius * 16;
        Result best = null;
        // В индексе хранится люк, а не точка над ним. После разборки запись может устареть.
        // Для подтверждения можно загрузить один уже известный чанк.
        BlockPos hatch = ReconSites.nearest(level, ReconNotes.Kind.BUNKER, center, blocks);
        if (hatch != null) {
            int color = hatchColor(level.getBlockState(hatch));
            if (color >= 0) {
                BlockPos origin = hatch.above();
                best = new Result(origin, color, Math.sqrt(origin.distSqr(center)));
            }
        }
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(centerChunkX + dx, centerChunkZ + dz);
                if (chunk == null) {
                    continue;
                }
                scanned++;
                if (containsHatch(chunk)) {
                    Result found = scanChunk(chunk, center, blocks);
                    if (found != null && (best == null || found.distance() < best.distance())) {
                        best = found;
                    }
                }
            }
        }
        return new Search(best, scanned);
    }

    private static boolean containsHatch(LevelChunk chunk) {
        for (var section : chunk.getSections()) {
            if (section.maybeHas(state -> state.getBlock() instanceof CampHatchBlock)) {
                return true;
            }
        }
        return false;
    }

    private static Result scanChunk(LevelChunk chunk, BlockPos center, int blocks) {
        int minY = chunk.getMinBuildHeight();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = chunk.getPos().getMinBlockX() + lx;
                int wz = chunk.getPos().getMinBlockZ() + lz;
                double dx = wx - center.getX(), dz = wz - center.getZ();
                if (blocks > 0 && dx * dx + dz * dz > blocks * blocks) {
                    continue;
                }
                // В отличие от Level.getHeight, чанк возвращает Y верхнего блока.
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz);
                for (int k = 0; k < DEPTH; k++) {
                    int y = top - k;
                    if (y < minY) {
                        break;
                    }
                    pos.set(wx, y, wz);
                    int color = hatchColor(chunk.getBlockState(pos));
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
