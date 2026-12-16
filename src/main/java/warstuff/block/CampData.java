package warstuff.block;

import java.util.ArrayList;
import java.util.List;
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
    /** Развёрнутый лагерь: тип, цвет и точка установки (origin). */
    record Camp(CampType type, int color, BlockPos origin) {
    }

    private static final String FILE_ID = "warstuff_camps";

    private final List<Camp> camps = new ArrayList<>();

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
            data.camps.add(new Camp(type, entry.getInt("color"), BlockPos.of(entry.getLong("origin"))));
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
            list.add(entry);
        }
        tag.put("camps", list);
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
}
