package warstuff.worldgen;

import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import warstuff.WarStuff;

/** Индекс реальных входов. Замер не запрашивает загрузку или генерацию чанков. */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class ComplexSignals extends SavedData {
    public static final int RANGE = 512;
    private static final Factory<ComplexSignals> FACTORY = new Factory<>(ComplexSignals::new, ComplexSignals::load);
    private static final Component STORAGE_NAME = Component.translatable("container.warstuff.underground_complex_storage");
    private final Set<BlockPos> entrances = new HashSet<>();

    private static ComplexSignals data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "warstuff_complex_signals");
    }

    private static ComplexSignals load(CompoundTag tag, HolderLookup.Provider registries) {
        ComplexSignals result = new ComplexSignals();
        for (long pos : tag.getLongArray("entrances")) {
            result.entrances.add(BlockPos.of(pos));
        }
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("entrances", entrances.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    static void register(ServerLevel level, BlockPos hatch) {
        // Feature.place может выполняться на потоке генерации мира.
        level.getServer().execute(() -> {
            ComplexSignals signals = data(level);
            if (signals.entrances.add(hatch)) {
                signals.setDirty();
            }
        });
    }

    @SubscribeEvent
    public static void loadOldComplex(ChunkEvent.Load event) {
        if (event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD || !(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }
        // В мирах 3.5.0 после открытия сундука остаётся его переводимое имя.
        for (var entity : chunk.getBlockEntities().values()) {
            if (entity instanceof ChestBlockEntity chest && (UndergroundComplexFeature.STORAGE_LOOT.equals(chest.getLootTable())
                    || STORAGE_NAME.equals(chest.getCustomName()))) {
                var forward = chest.getBlockState().getValue(ChestBlock.FACING);
                register(level, UndergroundComplexFeature.hatchFromStorage(chest.getBlockPos(), forward));
            }
        }
    }

    @Nullable
    public static BlockPos nearest(ServerLevel level, BlockPos origin) {
        if (level.dimension() != Level.OVERWORLD) {
            return null;
        }
        ComplexSignals signals = data(level);
        BlockPos best = null;
        double min = RANGE * RANGE;
        for (var it = signals.entrances.iterator(); it.hasNext();) {
            BlockPos hatch = it.next();
            double dx = hatch.getX() - origin.getX();
            double dz = hatch.getZ() - origin.getZ();
            double distance = dx * dx + dz * dz;
            if (distance > min || !level.getWorldBorder().isWithinBounds(hatch)) {
                continue;
            }
            var chunk = level.getChunkSource().getChunkNow(hatch.getX() >> 4, hatch.getZ() >> 4);
            if (chunk != null && !chunk.getBlockState(hatch).is(Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR)) {
                it.remove();
                signals.setDirty();
                continue;
            }
            min = distance;
            best = hatch;
        }
        return best;
    }
}
