package warstuff.worldgen;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import warstuff.WarStuff;

/** Development survey. Use contiguous tiles by default or sample the nearest eligible chunks. */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class WorldgenSurvey {
    private static final int TILE = 7;
    private static final int TILES = 5;
    private static final int SLOTS = Integer.getInteger("warstuff.slots", 0);
    private static final int LIMIT = Integer.getInteger("warstuff.limit", SLOTS);
    private static final int RADIUS = SLOTS == 0 ? TILE / 2 : 1;
    private static final List<ChunkPos> targets = new ArrayList<>();
    private static final ConcurrentLinkedQueue<String> attempts = new ConcurrentLinkedQueue<>();
    private static final List<String> chunks = new ArrayList<>(List.of("cx\tcz\tbiome"));
    private static final java.util.Map<ChunkPos, String> kinds = new java.util.HashMap<>();
    private static ChunkPos tile;
    private static int index;
    private static final boolean TRUCKS = Boolean.getBoolean("warstuff.convoySurvey");
    private static final List<String> trucks = new ArrayList<>(List.of("wheelX\twheelZ\tcacheX\tcacheY\tcacheZ\tserial\tintact"));

    // The starter chain and the nearest grid cells. Cells without dry land are counted as
    // failed attempts, so the success share is not inflated by skipping them.
    private static void plan(net.minecraft.server.level.ServerLevel level, BlockPos spawn) {
        int sx = spawn.getX() >> 4, sz = spawn.getZ() >> 4;
        for (var site : SitePlanner.of(level).nearest(sx, sz, TRUCKS ? 3 * SLOTS : LIMIT)) {
            if (TRUCKS && !SiteLayout.allowsTruck(site.type())) continue;
            if (targets.size() >= LIMIT) break;
            kinds.put(new ChunkPos(site.x(), site.z()), site.type());
            if (site.land()) {
                targets.add(new ChunkPos(site.x(), site.z()));
            } else {
                attempts.add(site.type() + "\t" + (site.x() << 4) + "\t" + (site.z() << 4) + "\tno_land");
            }
        }
        if (targets.isEmpty()) throw new IllegalStateException("No sites near spawn");
    }

    private static boolean next(long seed) {
        if (SLOTS == 0) return index < TILES * TILES;
        if (index >= LIMIT) return false;
        while (!targets.isEmpty()) {
            var p = targets.getFirst();
            String kind = kinds.get(p);
            if (index < SLOTS || attempts.stream().noneMatch(row ->
                    row.startsWith(kind + "\t") && row.endsWith("\tok"))) return true;
            targets.removeFirst();
        }
        return false;
    }

    @SubscribeEvent
    public static void start(ServerAboutToStartEvent event) {
        if (!Boolean.getBoolean("warstuff.survey")) return;
        SiteFeature.observer = (site, pos, result) -> attempts.add(
                BuiltInRegistries.FEATURE.getKey(site).getPath() + "\t" + pos.getX() + "\t" + pos.getZ()
                        + "\t" + result.name().toLowerCase(Locale.ROOT));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (SiteFeature.observer == null) return;
        var level = event.getServer().overworld();
        var source = level.getChunkSource();
        BlockPos spawn = level.getSharedSpawnPos();
        if (tile == null) {
            if (SLOTS > 0) {
                if (index == 0) plan(level, spawn);
                tile = targets.removeFirst();
            } else {
                int row = index / TILES;
                int col = row % 2 == 0 ? index % TILES : TILES - 1 - index % TILES;
                tile = new ChunkPos((spawn.getX() >> 4) + (col - TILES / 2) * TILE,
                        (spawn.getZ() >> 4) + (row - TILES / 2) * TILE);
            }
            source.addRegionTicket(TicketType.FORCED, tile, RADIUS, tile);
            return;
        }
        var area = ChunkPos.rangeClosed(tile, RADIUS).toList();
        for (var p : area) {
            if (source.getChunkNow(p.x, p.z) == null) return;
        }
        for (var p : area) {
            if (TRUCKS) {
                var chunk = source.getChunkNow(p.x, p.z);
                for (var entity : chunk.getBlockEntities().values()) {
                    if (!(entity instanceof warstuff.block.ConvoyCacheEntity box)) continue;
                    var q = box.getBlockPos();
                    var r = java.util.Objects.requireNonNull(box.route(), "Cache has no route");
                    var w = r.wheel();
                    var expected = w.relative(r.right(), r.distance());
                    var locker = w.relative(r.right(), -1).relative(r.right().getCounterClockWise(), -1).above(2);
                    boolean intact = q.getX() == expected.getX() && q.getZ() == expected.getZ()
                            && net.minecraft.world.item.ItemStack.matches(box.getItem(13), r.paper(false))
                            && level.getBlockEntity(locker) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel
                            && net.minecraft.world.item.ItemStack.matches(barrel.getItem(11), r.paper(true))
                            && !level.isEmptyBlock(q.above());
                    trucks.add(w.getX()+"\t"+w.getZ()+"\t"+q.getX()+"\t"+q.getY()+"\t"+q.getZ()+"\t"+r.serial()+"\t"+intact);
                    WarStuff.LOGGER.info("SURVEY truck {} intact={}", w, intact);
                }
            }
            int x = p.getMiddleBlockX(), z = p.getMiddleBlockZ();
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            var biome = level.getBiome(new BlockPos(x, y, z)).unwrapKey().orElseThrow().location();
            chunks.add(p.x + "\t" + p.z + "\t" + biome);
        }
        source.removeRegionTicket(TicketType.FORCED, tile, RADIUS, tile);
        tile = null;
        WarStuff.LOGGER.info("SURVEY {} chunks, {} attempts including border", chunks.size() - 1, attempts.size());
        index++;
        if (next(level.getSeed())) return;

        SiteFeature.observer = null;
        try {
            Files.writeString(Path.of("spawn.tsv"), "seed\tx\tz\n" + level.getSeed() + "\t"
                    + spawn.getX() + "\t" + spawn.getZ() + "\n");
            Files.write(Path.of("chunks.tsv"), chunks);
            if (TRUCKS) Files.write(Path.of("trucks.tsv"), trucks);
            Files.writeString(Path.of("attempts.tsv"), "site\tx\tz\tresult\n"
                    + String.join("\n", attempts.stream().sorted().toList()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        event.getServer().halt(false);
    }
}
