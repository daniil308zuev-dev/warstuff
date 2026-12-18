package warstuff.airdrop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;
import warstuff.registry.WItems;

/**
 * Лут военного ящика сброса припасов (3.1, 3.3): набор из 7 или 8 стопок - еда, аптечки, бинты,
 * фляга и случайная взрывчатка/дымовые. Ракетницы в аэрдропе нет намеренно: иначе один
 * вызов ракетницы давал бы новую ракетницу, и сброс можно было бы вызывать бесконечно.
 * Один и тот же набор используется для ящика и для выпадения предметами, если ящик не
 * удалось поставить.
 */
public final class AirdropLoot {
    /** Метка в persistent data сундука: по ней достижение отличает ящик сброса от других. */
    public static final String AIRDROP_TAG = "warstuff_airdrop";

    private AirdropLoot() {
    }

    public static boolean isAirdrop(BlockEntity blockEntity) {
        return blockEntity != null && blockEntity.getPersistentData().getBoolean(AIRDROP_TAG);
    }

    /** Наполняет контейнер (сундук или военный ящик) лутом и помечает его как ящик сброса. */
    public static void fill(RandomizableContainerBlockEntity container, RandomSource random) {
        List<ItemStack> stacks = createLoot(random);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            slots.add(i);
        }
        Collections.shuffle(slots, new java.util.Random(random.nextLong()));
        for (int i = 0; i < stacks.size() && i < slots.size(); i++) {
            container.setItem(slots.get(i), stacks.get(i));
        }
        container.getPersistentData().putBoolean(AIRDROP_TAG, true);
        container.setChanged();
    }

    /** Запасной вариант, если сундук поставить некуда: выбрасывает тот же лут предметами. */
    public static void dropChestItems(ServerLevel level, Vec3 pos, RandomSource random) {
        for (ItemStack stack : createLoot(random)) {
            ItemEntity item = new ItemEntity(level, pos.x, pos.y + 0.3, pos.z, stack);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
    }

    private static List<ItemStack> createLoot(RandomSource random) {
        List<ItemStack> stacks = new ArrayList<>();
        stacks.add(stack(WItems.MRE.get(), 2 + random.nextInt(3)));
        stacks.add(stack(WItems.SMALL_MEDKIT.get(), 1 + random.nextInt(2)));
        stacks.add(stack(WItems.EMERGENCY_BANDAGE.get(), 1 + random.nextInt(3)));
        stacks.add(stack(WItems.WATER_CANTEEN_FULL.get(), 1));
        if (random.nextBoolean()) {
            stacks.add(stack(WItems.BIG_MEDKIT.get(), 1));
        } else {
            stacks.add(stack(WItems.PAINKILLER.get(), 1 + random.nextInt(2)));
        }
        Item[] pool = {
                WItems.GRENADE.get(), WItems.GRENADE_M67.get(), WItems.SMOKE_GRENADE.get(),
                WItems.FLASHBANG.get(), WItems.DYNAMITE.get(), WItems.MOLOTOV.get(),
                WItems.BOMB.get(), WItems.GRENADE_M67_GOLD.get(), WItems.DYNAMITE_BUNDLE.get()
        };
        int extra = 2 + random.nextInt(2);
        for (int i = 0; i < extra; i++) {
            Item item = pool[random.nextInt(pool.length)];
            stacks.add(stack(item, 1 + random.nextInt(2)));
        }
        return stacks;
    }

    private static ItemStack stack(Item item, int count) {
        ItemStack stack = new ItemStack(item);
        stack.setCount(Math.max(1, Math.min(count, stack.getMaxStackSize())));
        return stack;
    }
}
