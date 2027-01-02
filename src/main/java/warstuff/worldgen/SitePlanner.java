package warstuff.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import warstuff.WConfig;

/**
 * Выбирает чанк для каждой постройки до генерации местности. Рельеф и биом считаются по шуму,
 * поэтому ответ одинаков для любого порядка загрузки чанков и не требует соседей.
 *
 * <p>Основной чанк ячейки сетки часто попадает в реку, на берег или на склон. Тогда проверяем
 * соседние чанки в пределах {@link SiteLayout#REACH} и берём первый подходящий, а если такого
 * нет, самый ровный из сухих. Вокруг спавна вместо сетки стоит первая цепочка построек.
 */
final class SitePlanner {
    /** Выбранный чанк. При land == false сухого места рядом нет, и постройка не появится. */
    record Site(int x, int z, String type, boolean land) {}

    private record Ring(String type, int min, int max) {}

    /** Порядок выбора важен: сначала самые требовательные к месту. Радиусы в чанках. */
    private static final List<Ring> STARTER = List.of(
            new Ring("military_base", 12, 22),
            new Ring("underground_complex", 14, 26),
            new Ring("checkpoint", 6, 14),
            new Ring("radio_tower", 10, 22),
            new Ring("abandoned_camp", 5, 12),
            new Ring("helicopter_wreck", 10, 24));
    private static final int STARTER_GAP = 7;
    private static final int STARTER_TRIES = 90;
    /** Ближе к центру первой цепочки сетка ничего не ставит. */
    private static final int STARTER_CLEAR = 36;
    private static final int UNFIT = 1000;

    private static volatile SitePlanner current;

    private final long seed;
    private final int step = WConfig.siteSpacing();
    private final int reach = Math.min(SiteLayout.REACH, (step - 8) / 2);
    private final ChunkGenerator generator;
    private final RandomState random;
    private final LevelHeightAccessor heights;
    private final Map<Long, Site> resolved = new ConcurrentHashMap<>();
    private final Map<Long, Integer> samples = new ConcurrentHashMap<>();
    private final int centerX;
    private final int centerZ;
    private final List<Site> starters;

    private SitePlanner(ServerLevel level) {
        this.seed = level.getSeed();
        this.generator = level.getChunkSource().getGenerator();
        this.random = level.getChunkSource().randomState();
        this.heights = LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight());
        BlockPos spawn = this.random.sampler().findSpawnPosition();
        this.centerX = spawn.getX() >> 4;
        this.centerZ = spawn.getZ() >> 4;
        this.starters = WConfig.starterChain() ? starterChain() : List.of();
        this.samples.clear();
    }

    static SitePlanner of(ServerLevel level) {
        RandomState random = level.getChunkSource().randomState();
        SitePlanner planner = current;
        if (planner != null && planner.random == random) return planner;
        synchronized (SitePlanner.class) {
            if (current == null || current.random != random) current = new SitePlanner(level);
            return current;
        }
    }

    /** Место из первой цепочки: ради него можно выровнять землю. */
    boolean isStarter(int chunkX, int chunkZ) {
        for (Site site : this.starters) {
            if (site.x() == chunkX && site.z() == chunkZ) return true;
        }
        return false;
    }

    /** Какую постройку ставить в этом чанке, или null. */
    String typeAt(int chunkX, int chunkZ) {
        for (Site site : this.starters) {
            if (site.x() == chunkX && site.z() == chunkZ) return site.type();
        }
        SiteLayout.Slot slot = SiteLayout.near(this.seed, this.step, this.reach, chunkX, chunkZ);
        if (slot == null) return null;
        Site site = resolve(slot);
        return site != null && site.land() && site.x() == chunkX && site.z() == chunkZ ? site.type() : null;
    }

    /** Ближайшие к чанку места, включая ячейки без суши. Нужен для замеров. */
    List<Site> nearest(int chunkX, int chunkZ, int count) {
        List<SiteLayout.Slot> slots = new ArrayList<>();
        int radius = this.step * (4 + (int) Math.sqrt(count));
        for (int x = chunkX - radius; x <= chunkX + radius; x++) {
            for (int z = chunkZ - radius; z <= chunkZ + radius; z++) {
                SiteLayout.Slot slot = SiteLayout.near(this.seed, this.step, 0, x, z);
                if (slot != null) slots.add(slot);
            }
        }
        slots.sort(Comparator.comparingDouble(s -> Math.hypot(s.x() - chunkX, s.z() - chunkZ)));
        List<Site> out = new ArrayList<>(this.starters);
        for (SiteLayout.Slot slot : slots) {
            if (out.size() >= count) break;
            Site site = resolve(slot);
            if (site != null) out.add(site);
        }
        return out;
    }

    /** null означает, что ячейку вытеснила первая цепочка. */
    private Site resolve(SiteLayout.Slot slot) {
        if (!this.starters.isEmpty() && Math.hypot(slot.x() - this.centerX, slot.z() - this.centerZ) < STARTER_CLEAR) {
            return null;
        }
        long key = key(slot.x(), slot.z());
        Site known = this.resolved.get(key);
        if (known == null) {
            List<int[]> places = new ArrayList<>();
            for (int dx = -this.reach; dx <= this.reach; dx += 2) {
                for (int dz = -this.reach; dz <= this.reach; dz += 2) {
                    places.add(new int[]{slot.x() + dx, slot.z() + dz});
                }
            }
            places.sort(Comparator.comparingInt(p -> Math.abs(p[0] - slot.x()) + Math.abs(p[1] - slot.z())));
            int[] best = choose(slot.type(), places, List.of());
            known = best == null ? new Site(slot.x(), slot.z(), slot.type(), false)
                    : new Site(best[0], best[1], slot.type(), true);
            this.resolved.put(key, known);
        }
        return known;
    }

    private List<Site> starterChain() {
        List<Site> chosen = new ArrayList<>();
        for (Ring ring : STARTER) {
            List<int[]> places = new ArrayList<>();
            for (int dx = -ring.max(); dx <= ring.max(); dx++) {
                for (int dz = -ring.max(); dz <= ring.max(); dz++) {
                    double distance = Math.hypot(dx, dz);
                    if (distance >= ring.min() && distance <= ring.max()) {
                        places.add(new int[]{this.centerX + dx, this.centerZ + dz});
                    }
                }
            }
            long salt = this.seed ^ ring.type().hashCode() * 0x9E3779B97F4A7C15L;
            places.sort(Comparator.comparingLong(p -> SiteLayout.mix(salt, p[0], p[1])));
            int[] best = choose(ring.type(), places.subList(0, Math.min(places.size(), STARTER_TRIES)), chosen);
            // На островном спавне девяноста проб может не хватить, тогда смотрим всё кольцо.
            if (best == null && places.size() > STARTER_TRIES) {
                best = choose(ring.type(), places.subList(STARTER_TRIES, places.size()), chosen);
            }
            if (best != null) chosen.add(new Site(best[0], best[1], ring.type(), true));
        }
        return List.copyOf(chosen);
    }

    /** Первое хорошее место в порядке списка, иначе лучшее из сухих, иначе null. */
    private int[] choose(String type, List<int[]> places, List<Site> taken) {
        int[] best = null;
        int bestCost = UNFIT;
        for (int[] place : places) {
            boolean crowded = false;
            for (Site site : taken) {
                crowded |= Math.hypot(site.x() - place[0], site.z() - place[1]) < STARTER_GAP;
            }
            if (crowded) continue;
            int cost = cost(type, place[0], place[1]);
            if (cost == 0) return place;
            if (cost < bestCost) {
                best = place;
                bestCost = cost;
            }
        }
        return best;
    }

    /** 0 для ровного открытого места, больше для склона и густого леса, UNFIT для воды. */
    private int cost(String type, int chunkX, int chunkZ) {
        int x = (chunkX << 4) + 8, z = (chunkZ << 4) + 8;
        int center = height(x, z);
        if (center < this.generator.getSeaLevel()) return UNFIT;
        int thickets = 0;
        int spread = switch (type) {
            case "military_base" -> 12;
            case "radio_tower", "underground_complex", "helicopter_wreck" -> 7;
            default -> 5;
        };
        int slope = switch (type) {
            case "military_base" -> 5;
            case "radio_tower", "helicopter_wreck" -> 2;
            default -> 1;
        };
        int low = center, high = center;
        // Базе нужна ровная площадка целиком, остальным хватает девяти проб.
        int gap = spread > 10 ? spread / 2 : spread;
        for (int dx = -spread; dx <= spread; dx += gap) {
            for (int dz = -spread; dz <= spread; dz += gap) {
                Holder<Biome> biome = this.generator.getBiomeSource().getNoiseBiome(
                        QuartPos.fromBlock(x + dx), QuartPos.fromBlock(center), QuartPos.fromBlock(z + dz),
                        this.random.sampler());
                if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) {
                    return UNFIT;
                }
                if (biome.is(BiomeTags.IS_JUNGLE) || biome.is(Biomes.DARK_FOREST) || biome.is(Biomes.SWAMP)
                        || biome.is(Biomes.MANGROVE_SWAMP) || biome.is(Biomes.WOODED_BADLANDS)
                        || biome.is(Biomes.ICE_SPIKES) || biome.is(Biomes.LUSH_CAVES)) {
                    thickets = 4;
                }
                int y = height(x + dx, z + dz);
                if (y < this.generator.getSeaLevel()) return UNFIT;
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
        }
        return Math.max(0, high - low - slope) + thickets;
    }

    private int height(int x, int z) {
        long key = key(x, z);
        Integer known = this.samples.get(key);
        if (known != null) return known;
        int y = this.generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, this.heights, this.random);
        // Пробы одной ячейки почти не пригодятся другой, поэтому память не растёт без предела.
        if (this.samples.size() > 4096) this.samples.clear();
        this.samples.put(key, y);
        return y;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}
