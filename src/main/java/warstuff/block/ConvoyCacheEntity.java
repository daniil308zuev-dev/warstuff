package warstuff.block;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.item.ConvoyLog.Route;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WItems;

public final class ConvoyCacheEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    private Route route;

    public ConvoyCacheEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.CONVOY_CACHE.get(), pos, state);
    }

    public Route route() { return route; }

    public void stock(Route origin) {
        if (route != null) return;
        route = origin;
        setItem(13, route.paper(false));
        setItem(10, new ItemStack(WItems.MRE.get(), 2 + route.serial() % 3));
        setItem(16, switch (route.role()) {
            case DRIVER -> new ItemStack(WItems.WATER_CANTEEN_FULL.get());
            case COMMANDER -> new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3);
            case SIGNAL -> new ItemStack(net.minecraft.world.item.Items.COPPER_INGOT, 4);
            case SCOUT -> new ItemStack(net.minecraft.world.item.Items.SPYGLASS);
        });
        if (route.role() == warstuff.item.ConvoyLog.Role.SIGNAL) setItem(15, new ItemStack(net.minecraft.world.item.Items.REDSTONE, 3));
        if (route.role() == warstuff.item.ConvoyLog.Role.COMMANDER) setItem(11, new ItemStack(WItems.EMERGENCY_BANDAGE.get(), 2));
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        ContainerHelper.saveAllItems(tag, items, provider);
        if (route != null) tag.put("Convoy", route.save());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        items = NonNullList.withSize(27, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, provider);
        route = tag.contains("Convoy") ? Route.load(tag.getCompound("Convoy")) : null;
    }

    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> value) { items = value; }
    @Override public int getContainerSize() { return items.size(); }
    @Override protected Component getDefaultName() { return getBlockState().getBlock().getName(); }
    @Override protected ChestMenu createMenu(int id, Inventory inventory) {
        return ChestMenu.threeRows(id, inventory, this);
    }

    @Override public int[] getSlotsForFace(Direction side) { return new int[0]; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }
}
