package warstuff.worldgen;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class ConvoyHistory extends SavedData {
    private final Set<Long> removed = new HashSet<>();

    public static ConvoyHistory get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(ConvoyHistory::new, ConvoyHistory::load), "warstuff_convoys");
    }

    private static ConvoyHistory load(CompoundTag tag, HolderLookup.Provider provider) {
        ConvoyHistory data = new ConvoyHistory();
        for (long wheel : tag.getLongArray("Removed")) data.removed.add(wheel);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putLongArray("Removed", removed.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }

    public void remove(long wheel) {
        if (removed.add(wheel)) setDirty();
    }

    public boolean destroyed(long wheel) { return removed.contains(wheel); }
}
