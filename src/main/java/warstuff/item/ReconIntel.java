package warstuff.item;

import java.util.ArrayList;
import java.util.List;
import warstuff.registry.WItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class ReconIntel {
    private ReconIntel() {}

    private static final String KEY = "ws_recon_leads";
    private static final String STATIONS = "ws_recon_stations";
    private static final int CAP = 32;

    public record Lead(ReconNotes.Kind kind, int x, int z) {}

    public static boolean received(ItemStack map, BlockPos station) {
        for (long pos : ReconNotes.getTag(map).getLongArray(STATIONS)) {
            if (pos == station.asLong()) return true;
        }
        return false;
    }

    public static boolean intercept(ItemStack map, BlockPos station, Lead lead) {
        if (received(map, station) || !hint(map, lead.kind(), lead.x(), lead.z(), true)) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, map, tag -> {
            long[] previous = tag.getLongArray(STATIONS);
            long[] updated = java.util.Arrays.copyOf(previous, previous.length + 1);
            updated[previous.length] = station.asLong();
            tag.putLongArray(STATIONS, updated);
        });
        return true;
    }

    public static int center(int n) {
        return Math.floorDiv(n, 64) * 64 + 32;
    }

    private static boolean validKind(ReconNotes.Kind k) {
        return k != null && !k.isManual();
    }

    private static List<Lead> parse(long[] arr) {
        List<Lead> out = new ArrayList<>();
        for (int i = 0; i < arr.length; i++) {
            long v = arr[i];
            int x = BlockPos.getX(v);
            int y = BlockPos.getY(v);
            int z = BlockPos.getZ(v);
            ReconNotes.Kind k = ReconNotes.Kind.byOrdinal(y);
            if (!validKind(k)) continue;
            out.add(new Lead(k, x, z));
        }
        return out;
    }

    private static void write(ItemStack map, List<Lead> leads) {
        long[] arr = new long[leads.size()];
        for (int i = 0; i < leads.size(); i++) {
            Lead l = leads.get(i);
            arr[i] = BlockPos.asLong(l.x(), l.kind().ordinal(), l.z());
        }
        CustomData.update(DataComponents.CUSTOM_DATA, map, tag -> tag.putLongArray(KEY, arr));
    }

    public static List<Lead> read(ItemStack map) {
        if (map == null || !map.is(WItems.RECON_MAP.get())) return List.of();
        CompoundTag tag = ReconNotes.getTag(map);
        if (!tag.contains(KEY)) return List.of();
        return List.copyOf(parse(tag.getLongArray(KEY)));
    }

    public static boolean hint(ItemStack map, ReconNotes.Kind kind, int targetX, int targetZ) {
        return hint(map, kind, targetX, targetZ, false);
    }

    private static boolean hint(ItemStack map, ReconNotes.Kind kind, int targetX, int targetZ, boolean station) {
        if (map == null || !map.is(WItems.RECON_MAP.get())) return false;
        if (!validKind(kind)) return false;
        int cx = center(targetX);
        int cz = center(targetZ);
        for (ReconNotes.Mark m : ReconNotes.read(map)) {
            if (m.kind() == kind && center(m.x()) == cx && center(m.z()) == cz) return false;
        }
        List<Lead> leads = parse(ReconNotes.getTag(map).getLongArray(KEY));
        // Одноразовый сигнал не вытесняет зацепки из документов на полной карте.
        if (!station && leads.size() >= CAP) return false;
        for (Lead l : leads) {
            if (l.kind() == kind && l.x() == cx && l.z() == cz) return false;
        }
        leads.add(new Lead(kind, cx, cz));
        write(map, leads);
        return true;
    }

    public static boolean clear(ItemStack map, ReconNotes.Kind kind, int targetX, int targetZ) {
        if (map == null || !map.is(WItems.RECON_MAP.get())) return false;
        if (!validKind(kind)) return false;
        int cx = center(targetX);
        int cz = center(targetZ);
        List<Lead> leads = parse(ReconNotes.getTag(map).getLongArray(KEY));
        boolean removed = leads.removeIf(l -> l.kind() == kind && l.x() == cx && l.z() == cz);
        if (!removed) return false;
        write(map, leads);
        return true;
    }

    public static int progress(ItemStack map) {
        if (map == null || !map.is(WItems.RECON_MAP.get())) return 0;
        boolean[] seen = new boolean[ReconNotes.Kind.values().length];
        for (ReconNotes.Mark m : ReconNotes.read(map)) {
            if (m.kind() != null && !m.kind().isManual() && m.kind() != ReconNotes.Kind.DROP) {
                seen[m.kind().ordinal()] = true;
            }
        }
        int n = 0;
        for (boolean b : seen) if (b) n++;
        return n;
    }
}
