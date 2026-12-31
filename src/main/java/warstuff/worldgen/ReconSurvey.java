package warstuff.worldgen;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;
import warstuff.airdrop.RuinsLoot;
import warstuff.block.CampHatchBlock;
import warstuff.block.wSupplyCrateBlock;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.item.ReconIntel;
import warstuff.item.ReconNotes;
import warstuff.item.ReconNotes.Kind;
import warstuff.network.SurveyPayload;
import warstuff.registry.WTriggers;

/** По одному образцу на квадрат 2x2. Не загружаем чанки и не распаковываем лут. */
public final class ReconSurvey extends SavedData {
    private static final Factory<ReconSurvey> FACTORY = new Factory<>(ReconSurvey::new, ReconSurvey::load);
    private final Map<Long, byte[]> tiles = new HashMap<>();
    private record View(UUID id, int cx, int cz, int revision) {}
    private static final Map<ServerPlayer, View> SENT = new WeakHashMap<>();

    private static ReconSurvey load(CompoundTag tag, HolderLookup.Provider registries) {
        var survey = new ReconSurvey();
        long[] keys = tag.getLongArray("chunks");
        byte[] colors = tag.getByteArray("terrain");
        if (colors.length == 64L * keys.length) {
            for (int i = 0; i < keys.length; i++) {
                survey.tiles.put(keys[i], java.util.Arrays.copyOfRange(colors, i * 64, i * 64 + 64));
            }
        }
        return survey;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] keys = new long[tiles.size()];
        byte[] colors = new byte[keys.length * 64];
        int i = 0;
        for (var e : tiles.entrySet()) {
            keys[i] = e.getKey();
            System.arraycopy(e.getValue(), 0, colors, i * 64, 64);
            i++;
        }
        tag.putLongArray("chunks", keys);
        tag.putByteArray("terrain", colors);
        return tag;
    }

    public static void visit(ServerPlayer player, ItemStack map, UUID id, boolean held) {
        ServerLevel level = player.serverLevel();
        ReconSites.approachDrop(player, map);
        if (player.tickCount % 40 == 0) ReconSites.transfer(player, map);
        var survey = level.getDataStorage().computeIfAbsent(FACTORY, "warstuff_survey_" + id);
        int cx = player.getBlockX() >> 4, cz = player.getBlockZ() >> 4;
        // Обновляем ограниченное число новых участков за проход, начиная с центра.
        int budget = 32;
        for (int r = 0; r <= 6; r++) {
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r || dx * dx + dz * dz > 40) continue;
                long key = ChunkPos.asLong(cx + dx, cz + dz);
                boolean fresh = budget > 0 && !survey.tiles.containsKey(key);
                if (!fresh && r > 2) continue;
                var chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) continue;
                if (r <= 2) discover(player, map, chunk);
                if (fresh) {
                    survey.tiles.put(key, sample(chunk));
                    survey.setDirty();
                    budget--;
                }
            }
        }
        if (!held) {
            SENT.remove(player);
            return;
        }
        View next = new View(id, cx, cz, survey.tiles.size());
        if (!next.equals(SENT.put(player, next))) {
            PacketDistributor.sendToPlayer(player, survey.window(id, cx, cz));
        }
    }

    /** Объединяет изученный рельеф двух карт (без загрузки чанков и без выдачи достижений). */
    public static int merge(ServerLevel level, UUID sourceId, UUID targetId) {
        if (sourceId == null || targetId == null || sourceId.equals(targetId)) return 0;
        var src = level.getDataStorage().computeIfAbsent(FACTORY, "warstuff_survey_" + sourceId);
        var dst = level.getDataStorage().computeIfAbsent(FACTORY, "warstuff_survey_" + targetId);
        int added = 0;
        for (var entry : src.tiles.entrySet()) {
            if (!dst.tiles.containsKey(entry.getKey())) {
                dst.tiles.put(entry.getKey(), entry.getValue().clone());
                added++;
            }
        }
        if (added > 0) dst.setDirty();
        return added;
    }

    /** Снимает рельеф уже загруженных чанков вокруг точки (только рельеф, без открытий и достижений). */
    public static void sampleTerrainOnly(ServerLevel level, UUID id, BlockPos center) {
        var survey = level.getDataStorage().computeIfAbsent(FACTORY, "warstuff_survey_" + id);
        int cx = center.getX() >> 4, cz = center.getZ() >> 4;
        boolean dirty = false;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                long key = ChunkPos.asLong(cx + dx, cz + dz);
                if (survey.tiles.containsKey(key)) continue;
                var chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) continue;
                survey.tiles.put(key, sample(chunk));
                dirty = true;
            }
        }
        if (dirty) survey.setDirty();
    }

    /** Возвращает окно рельефа для показа на настенной разведкарте. */
    public static SurveyPayload snapshot(ServerLevel level, UUID id, BlockPos center) {
        var survey = level.getDataStorage().computeIfAbsent(FACTORY, "warstuff_survey_" + id);
        return survey.window(id, center.getX() >> 4, center.getZ() >> 4);
    }

    public static int tileCount(ServerLevel level, UUID id) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "warstuff_survey_" + id).tiles.size();
    }

    private SurveyPayload window(UUID id, int cx, int cz) {
        int w = SurveyPayload.WIDTH, h = SurveyPayload.HEIGHT;
        int startX = cx - w / 16, startZ = cz - h / 16;
        byte[] colors = new byte[w * h];
        for (int x = 0; x < w / 8; x++) for (int z = 0; z < h / 8; z++) {
            byte[] tile = tiles.get(ChunkPos.asLong(startX + x, startZ + z));
            if (tile == null) continue;
            for (int row = 0; row < 8; row++) {
                System.arraycopy(tile, row * 8, colors, (z * 8 + row) * w + x * 8, 8);
            }
        }
        return new SurveyPayload(id, startX << 4, startZ << 4, colors);
    }

    private static byte[] sample(LevelChunk chunk) {
        byte[] tile = new byte[64];
        var pos = new BlockPos.MutableBlockPos();
        int ox = chunk.getPos().getMinBlockX(), oz = chunk.getPos().getMinBlockZ();
        for (int x = 0; x < 16; x += 2) {
            for (int z = 0; z < 16; z += 2) {
                int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                pos.set(ox + x, y, oz + z);
                var state = chunk.getBlockState(pos);
                var color = state.getMapColor(chunk, pos);
                for (int i = 0; i < 4 && color == MapColor.NONE; i++) {
                    pos.move(0, -1, 0);
                    color = chunk.getBlockState(pos).getMapColor(chunk, pos);
                }
                // Старшие три бита: тип почвы. Младшие пять: высота для горизонталей.
                int type = color == MapColor.WATER ? 1 : color == MapColor.GRASS ? 2
                        : color == MapColor.PLANT ? 3 : color == MapColor.SAND ? 4
                        : color == MapColor.SNOW || color == MapColor.ICE ? 5
                        : color == MapColor.STONE || color == MapColor.DIRT ? 6 : 7;
                tile[(z >> 1) * 8 + (x >> 1)] = (byte)(type * 32 + (pos.getY() & 31));
            }
        }
        return tile;
    }

    private static void discover(ServerPlayer player, ItemStack map, LevelChunk chunk) {
        for (var site : ReconSites.inChunk(player.serverLevel(), chunk.getPos())) {
            Kind kind = site.kind();
            BlockPos point = site.pos();
            if (kind == Kind.DROP && !ReconIntel.read(map).contains(new ReconIntel.Lead(kind,
                    ReconIntel.center(point.getX()), ReconIntel.center(point.getZ())))) continue;
            if (kind == Kind.BUNKER && !(chunk.getBlockState(point).getBlock() instanceof CampHatchBlock)) continue;
            int radius = switch (kind) {
                case BUNKER -> 5;
                case COMPLEX -> 10;
                case BASE -> 24;
                default -> 16;
            };
            if (!point.closerThan(player.blockPosition(), radius)) continue;
            // Посещение личное, даже если на карте напарника уже есть отметка.
            String key = kind.name().toLowerCase(java.util.Locale.ROOT);
            if (kind.countsForRecon()) WTriggers.fire(player, "recon_visit", key);
            if (ReconNotes.add(map, kind, point.getX(), point.getZ())) {
                ReconIntel.clear(map, kind, point.getX(), point.getZ());
                ReconSites.pencil(player);
                var label = Component.translatable("gui.warstuff.map." + key);
                player.displayClientMessage(Component.translatable("message.warstuff.map.found", label), true);
            }
        }
    }

    static BlockPos point(RandomizableContainerBlockEntity chest, Kind kind) {
        BlockPos pos = chest.getBlockPos();
        if (kind == Kind.BUNKER) return pos.offset(-1, 3, 3);
        if (kind != Kind.COMPLEX) return pos;
        var state = chest.getBlockState();
        var facing = chest instanceof ChestBlockEntity ? state.getValue(ChestBlock.FACING)
                : state.getValue(wSupplyCrateBlock.FACING);
        return UndergroundComplexFeature.hatchFromStorage(pos, facing);
    }

    static Kind identify(RandomizableContainerBlockEntity chest) {
        if (!(chest instanceof wSupplyCrateBlockEntity || chest instanceof ChestBlockEntity)) return null;
        if (RuinsLoot.isRuins(chest)) return Kind.CAMP;
        if (chest instanceof wSupplyCrateBlockEntity && chest.getBlockState().getValue(wSupplyCrateBlock.STYLE)
                == wSupplyCrateBlock.Style.BUNKER) return Kind.BUNKER;
        // У сгенерированных контейнеров переводимое имя сохраняется и после открытия.
        var name = chest.getCustomName();
        if (name == null || !(name.getContents() instanceof TranslatableContents text)) return null;
        return switch (text.getKey()) {
            case "container.warstuff.field_medical_post" -> Kind.MEDICAL;
            case "container.warstuff.supply_post" -> Kind.SUPPLY;
            case "container.warstuff.helicopter_wreck" -> Kind.WRECK;
            case "container.warstuff.checkpoint" -> Kind.CHECKPOINT;
            case "container.warstuff.military_base_command" -> Kind.BASE;
            case "container.warstuff.radio_tower" -> Kind.TOWER;
            case "container.warstuff.underground_complex_storage" -> Kind.COMPLEX;
            default -> null;
        };
    }
}
