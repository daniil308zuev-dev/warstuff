package warstuff.block;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Предметы лагерей (ящики палаток и бункеров).
 *
 * <p>Сундук с припасами наполняется только у «свежего» ящика. После сворачивания ящик
 * возвращается с меткой {@code looted}: при повторной установке сундук остаётся пустым,
 * иначе один и тот же предмет можно было бы бесконечно разворачивать и сворачивать,
 * каждый раз получая новый лут (дюп). Метка хранится в {@code custom_data} предмета.</p>
 */
public final class CampItems {
    private static final String LOOTED_TAG = "looted";

    private CampItems() {
    }

    /** Ящик лагеря; looted=true - сундук уже был обыскан (повторный лут не выдаётся). */
    public static ItemStack create(CampType type, int color, boolean looted) {
        ItemStack stack = new ItemStack(CampStructures.foldItem(type, color));
        if (looted) {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean(LOOTED_TAG, true);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }

    /** Помечен ли ящик как уже использованный (сундук больше не наполняется). */
    public static boolean isLooted(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(LOOTED_TAG);
    }
}
