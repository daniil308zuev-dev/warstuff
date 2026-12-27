package warstuff.block;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;

/** Одинаковые правила вложения для рюкзака на спине и на земле. */
public final class BackpackMenu extends ChestMenu {
    public static final int SIZE = 18;

    public BackpackMenu(int id, Inventory inventory, Container storage) {
        super(MenuType.GENERIC_9x2, id, inventory, storage, SIZE / 9);
    }

    @Override
    protected Slot addSlot(Slot slot) {
        if (slot.container instanceof Inventory) return super.addSlot(slot);
        return super.addSlot(new ShulkerBoxSlot(slot.container, slot.getContainerSlot(), slot.x, slot.y));
    }
}
