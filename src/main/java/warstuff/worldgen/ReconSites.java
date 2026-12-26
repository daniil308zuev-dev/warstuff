package warstuff.worldgen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import warstuff.WarStuff;
import warstuff.item.ReconIntel;
import warstuff.item.ReconNotes;
import warstuff.item.ReconNotes.Kind;
import warstuff.registry.WSounds;

/** Реальные объекты из уже созданных чанков. На клиент отправляем только район поиска. */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class ReconSites extends SavedData {
    private static final Factory<ReconSites> FACTORY = new Factory<>(ReconSites::new, ReconSites::load);
    private static final String FILE = "warstuff_recon_sites";
    private static final String PENDING = "warstuff_reports";
    private final Map<Kind, Set<BlockPos>> sites = new EnumMap<>(Kind.class);

    // Даже если другой игрок забрал ящик, разведка всё ещё может подтвердить саму постройку.
    record Site(Kind kind, BlockPos pos) {}
    private final Map<Long, List<Site>> byChunk = new HashMap<>();

    static List<Site> inChunk(ServerLevel level, ChunkPos chunk) {
        return data(level).byChunk.getOrDefault(chunk.toLong(), List.of());
    }

    private static ReconSites data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    private static ReconSites load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new ReconSites();
        for (Kind kind : Kind.values()) {
            for (long value : tag.getLongArray(kind.name())) data.add(kind, BlockPos.of(value));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        sites.forEach((kind, positions) -> tag.putLongArray(kind.name(),
                positions.stream().mapToLong(BlockPos::asLong).toArray()));
        return tag;
    }

    private boolean add(Kind kind, BlockPos pos) {
        var point = pos.immutable();
        if (!sites.computeIfAbsent(kind, unused -> new HashSet<>()).add(point)) return false;
        byChunk.computeIfAbsent(ChunkPos.asLong(point), unused -> new ArrayList<>()).add(new Site(kind, point));
        return true;
    }

    @SubscribeEvent
    public static void loaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (var entity : chunk.getBlockEntities().values()) {
            if (entity instanceof RandomizableContainerBlockEntity chest) register(level, chest);
        }
    }

    public static void register(ServerLevel level, RandomizableContainerBlockEntity chest) {
        if (level.dimension() != Level.OVERWORLD) return;
        Kind kind = ReconSurvey.identify(chest);
        if (kind == null) return;
        BlockPos point = ReconSurvey.point(chest, kind);
        level.getServer().execute(() -> {
            var data = data(level);
            if (data.add(kind, point)) data.setDirty();
        });
    }

    @Nullable
    public static BlockPos nearest(ServerLevel level, Kind kind, BlockPos origin, int radius) {
        if (level.dimension() != Level.OVERWORLD) return null;
        BlockPos best = null;
        double min = (double)radius * radius;
        for (BlockPos pos : data(level).sites.getOrDefault(kind, Set.of())) {
            double dx = pos.getX() - origin.getX(), dz = pos.getZ() - origin.getZ();
            double d = dx * dx + dz * dz;
            if (d <= min && level.getWorldBorder().isWithinBounds(pos)) {
                min = d;
                best = pos;
            }
        }
        return best;
    }

    /** Документ остаётся у игрока. Если район ещё не создан, запоминаем исходную точку запроса. */
    public static void readDocument(ServerPlayer player, Kind kind) {
        var tag = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var pending = tag.getCompound(PENDING);
        pending.putLong(kind.name(), player.blockPosition().asLong());
        tag.put(PENDING, pending);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, tag);
        transfer(player, ReconNotes.find(player));
    }

    public static void transfer(ServerPlayer player, ItemStack map) {
        if (map.isEmpty() || player.level().dimension() != Level.OVERWORLD) return;
        var saved = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!saved.contains(PENDING)) return;
        var pending = saved.getCompound(PENDING);
        for (var kind : Kind.values()) {
            if (!pending.contains(kind.name())) continue;
            var source = BlockPos.of(pending.getLong(kind.name()));
            var target = nearest(player.serverLevel(), kind, source, 2048);
            if (target == null) continue;
            hint(player, map, kind, target);
            pending.remove(kind.name());
        }
        if (pending.isEmpty()) saved.remove(PENDING);
    }

    public static boolean hint(ServerPlayer player, ItemStack map, Kind kind, BlockPos target) {
        if (!ReconIntel.hint(map, kind, target.getX(), target.getZ())) return false;
        pencil(player);
        return true;
    }

    public static void pencil(ServerPlayer player) {
        player.playNotifySound(WSounds.PENCIL.get(), SoundSource.PLAYERS, .65F, 1F);
    }

    /** Бинокль распознаёт видимые части наземных объектов. Люки не выдают себя через оптику. */
    public static boolean observe(ServerPlayer player, ItemStack map, BlockPos hit) {
        var level = player.serverLevel();
        Kind match = null;
        BlockPos target = null;
        double distance = Double.MAX_VALUE;
        for (var kind : Kind.values()) {
            if (kind.isManual() || kind == Kind.BUNKER || kind == Kind.COMPLEX) continue;
            var pos = nearest(level, kind, hit, kind == Kind.BASE ? 17 : 10);
            if (pos == null || Math.abs(pos.getY() - hit.getY()) > (kind == Kind.TOWER ? 22 : 8)) continue;
            double d = pos.distSqr(hit);
            if (d < distance) {
                distance = d;
                match = kind;
                target = pos;
            }
        }
        return target != null && hint(player, map, match, target);
    }
}
