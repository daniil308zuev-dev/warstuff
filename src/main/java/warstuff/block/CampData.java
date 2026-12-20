package warstuff.block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Сохранённые в мире развёрнутые лагеря (2.2).
 *
 * <p>Нужны, чтобы сворачивать лагерь без оставленного внутри блока-маркера: Shift+ПКМ по
 * любому блоку оболочки ищет лагерь по координате, проверяет целостность и убирает постройку.
 * Данные лежат в {@code data/warstuff_camps.dat} мира и переживают перезапуск.</p>
 */
final class CampData extends SavedData {
    /** Развёрнутый лагерь и его сохранённая раскладка. */
    record Camp(CampType type, int color, BlockPos origin, CampStructures.Layout layout) {
    }

    private static final String FILE_ID = "warstuff_camps";

    private final List<Camp> camps = new ArrayList<>();
    /** Поставленные, но ещё не развёрнутые ящики: {@code looted} - сундук уже использован. */
    private final Map<BlockPos, Boolean> packed = new HashMap<>();

    static CampData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CampData::new, CampData::load), FILE_ID);
    }

    private static CampData load(CompoundTag tag, HolderLookup.Provider registries) {
        CampData data = new CampData();
        ListTag list = tag.getList("camps", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            CampType type;
            try {
                type = CampType.valueOf(entry.getString("type"));
            } catch (IllegalArgumentException e) {
                continue;
            }
            // В сохранениях до 3.5.0 у лагеря не было поля layout.
            CampStructures.Layout layout;
            try {
                layout = CampStructures.Layout.valueOf(entry.getString("layout"));
            } catch (IllegalArgumentException e) {
                layout = CampStructures.Layout.LEGACY;
            }
            data.camps.add(new Camp(type, entry.getInt("color"), BlockPos.of(entry.getLong("origin")), layout));
        }
        ListTag packedList = tag.getList("packed", Tag.TAG_COMPOUND);
        for (int i = 0; i < packedList.size(); i++) {
            CompoundTag entry = packedList.getCompound(i);
            data.packed.put(BlockPos.of(entry.getLong("pos")), entry.getBoolean("looted"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Camp camp : this.camps) {
            CompoundTag entry = new CompoundTag();
            entry.putString("type", camp.type().name());
            entry.putInt("color", camp.color());
            entry.putLong("origin", camp.origin().asLong());
            entry.putString("layout", camp.layout().name());
            list.add(entry);
        }
        tag.put("camps", list);
        ListTag packedList = new ListTag();
        for (Map.Entry<BlockPos, Boolean> entry : this.packed.entrySet()) {
            CompoundTag packedTag = new CompoundTag();
            packedTag.putLong("pos", entry.getKey().asLong());
            packedTag.putBoolean("looted", entry.getValue());
            packedList.add(packedTag);
        }
        tag.put("packed", packedList);
        return tag;
    }

    void add(Camp camp) {
        this.camps.add(camp);
        this.setDirty();
    }

    void remove(Camp camp) {
        if (this.camps.remove(camp)) {
            this.setDirty();
        }
    }

    /** Убирает записи о лагерях в этой же точке (например, от старой версии постройки). */
    void removeAt(BlockPos origin) {
        if (this.camps.removeIf(camp -> camp.origin().equals(origin))) {
            this.setDirty();
        }
    }

    List<Camp> camps() {
        return this.camps;
    }

    /** Запоминает поставленный ящик: понадобится при разворачивании и при поломке. */
    void setPacked(BlockPos pos, boolean looted) {
        this.packed.put(pos, looted);
        this.setDirty();
    }

    /** Забирает данные поставленного ящика (по умолчанию - свежий, с лутом). */
    boolean takePacked(BlockPos pos) {
        Boolean looted = this.packed.remove(pos);
        if (looted != null) {
            this.setDirty();
            return looted;
        }
        return false;
    }
}
