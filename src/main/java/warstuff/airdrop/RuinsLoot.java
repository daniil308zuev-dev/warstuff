package warstuff.airdrop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import warstuff.registry.WItems;

/**
 * Лут сундука заброшенного лагеря (2.15): походные припасы, камуфляжная ткань цвета лагеря,
 * иногда ракетница и взрывчатка/мина. Сундук помечается в persistent data, чтобы достижение
 * "ruins_looted" отличало его от сундуков лагерей, бункеров и сброса.
 */
public final class RuinsLoot {
    public static final String RUINS_TAG = "warstuff_ruins";

    private RuinsLoot() {
    }

    public static boolean isRuins(BlockEntity chest) {
        return chest.getPersistentData().getBoolean(RUINS_TAG);
    }

    public static void fill(RandomizableContainerBlockEntity chest, RandomSource random, int color) {
        List<ItemStack> stacks = createLoot(random, color);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < chest.getContainerSize(); i++) {
            slots.add(i);
        }
        Collections.shuffle(slots, new java.util.Random(random.nextLong()));
        for (int i = 0; i < stacks.size() && i < slots.size(); i++) {
            chest.setItem(slots.get(i), stacks.get(i));
        }
        chest.getPersistentData().putBoolean(RUINS_TAG, true);
        chest.setChanged();
    }

    private static List<ItemStack> createLoot(RandomSource random, int color) {
        List<ItemStack> stacks = new ArrayList<>();
        stacks.add(stack(WItems.PAPERS.get(warstuff.item.MilitaryPaper.Sheet.ORDER).get(), 1));
        stacks.add(stack(WItems.MRE.get(), 1 + random.nextInt(3)));
        stacks.add(stack(WItems.EMERGENCY_BANDAGE.get(), 1 + random.nextInt(2)));
        if (random.nextBoolean()) {
            stacks.add(stack(WItems.SMALL_MEDKIT.get(), 1));
        }
        if (random.nextBoolean()) {
            stacks.add(stack(WItems.PAINKILLER.get(), 1 + random.nextInt(2)));
        }
        Item cloth = switch (color) {
            case 1 -> WItems.D_CAMO_CLOTH.get();
            case 2 -> WItems.S_CAMO_CLOTH.get();
            default -> WItems.F_CAMO_CLOTH.get();
        };
        stacks.add(stack(cloth, 2 + random.nextInt(3)));
        if (random.nextBoolean()) {
            stacks.add(stack(WItems.FLARE_GUN.get(), 1));
        }
        Item[] pool = {
                WItems.GRENADE.get(), WItems.SMOKE_GRENADE.get(), WItems.FLASHBANG.get(),
                WItems.DYNAMITE.get(), WItems.WMINE.get(), WItems.MOLOTOV.get(), WItems.BOMB.get()
        };
        int extra = 1 + random.nextInt(2);
        for (int i = 0; i < extra; i++) {
            stacks.add(stack(pool[random.nextInt(pool.length)], 1 + random.nextInt(2)));
        }
        return stacks;
    }

    private static ItemStack stack(Item item, int count) {
        ItemStack stack = new ItemStack(item);
        stack.setCount(Math.max(1, Math.min(count, stack.getMaxStackSize())));
        return stack;
    }
}
