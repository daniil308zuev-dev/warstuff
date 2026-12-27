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

/** Only compiled by the survey init script. Load one 7x7 tile at a time, in a snake. */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class WorldgenSurvey {
    private static final int TILE = 7;
    private static final int TILES = 5;
    private static final int RADIUS = TILE / 2;
    private static final ConcurrentLinkedQueue<String> attempts = new ConcurrentLinkedQueue<>();
    private static final List<String> chunks = new ArrayList<>(List.of("cx\tcz\tbiome"));
    private static ChunkPos tile;
    private static int index;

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
            int row = index / TILES;
            int col = row % 2 == 0 ? index % TILES : TILES - 1 - index % TILES;
            tile = new ChunkPos((spawn.getX() >> 4) + (col - TILES / 2) * TILE,
                    (spawn.getZ() >> 4) + (row - TILES / 2) * TILE);
            source.addRegionTicket(TicketType.FORCED, tile, RADIUS, tile);
            return;
        }
        var area = ChunkPos.rangeClosed(tile, RADIUS).toList();
        for (var p : area) {
            if (source.getChunkNow(p.x, p.z) == null) return;
        }
        for (var p : area) {
            int x = p.getMiddleBlockX(), z = p.getMiddleBlockZ();
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            var biome = level.getBiome(new BlockPos(x, y, z)).unwrapKey().orElseThrow().location();
            chunks.add(p.x + "\t" + p.z + "\t" + biome);
        }
        source.removeRegionTicket(TicketType.FORCED, tile, RADIUS, tile);
        tile = null;
        WarStuff.LOGGER.info("SURVEY {} chunks, {} attempts including border", chunks.size() - 1, attempts.size());
        if (++index < TILES * TILES) return;

        SiteFeature.observer = null;
        try {
            Files.writeString(Path.of("spawn.tsv"), "seed\tx\tz\n" + level.getSeed() + "\t"
                    + spawn.getX() + "\t" + spawn.getZ() + "\n");
            Files.write(Path.of("chunks.tsv"), chunks);
            Files.writeString(Path.of("attempts.tsv"), "site\tx\tz\tresult\n"
                    + String.join("\n", attempts.stream().sorted().toList()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        event.getServer().halt(false);
    }
}
