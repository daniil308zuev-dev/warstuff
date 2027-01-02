package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WBlocks;

/** Хранилище армейского шкафчика на 27 слотов с синхронным открыванием створок. */
public final class ArmyLockerBlockEntity extends BaseContainerBlockEntity {
    public static final int SIZE = 27;
    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private int openers;

    public ArmyLockerBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.ARMY_LOCKER.get(), pos, state);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.warstuff.army_locker");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return ChestMenu.threeRows(id, inventory, this);
    }

    @Override
    public void startOpen(Player player) {
        if (player.isSpectator() || level == null || level.isClientSide) return;
        if (openers++ == 0) {
            setOpenState(true);
            level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.7F, 1.15F);
        }
    }

    @Override
    public void stopOpen(Player player) {
        if (player.isSpectator() || level == null || level.isClientSide) return;
        openers = Math.max(0, openers - 1);
        if (openers == 0) {
            setOpenState(false);
            level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 1.15F);
        }
    }

    private void setOpenState(boolean open) {
        if (level == null) return;
        BlockState lower = level.getBlockState(worldPosition);
        if (lower.is(WBlocks.ARMY_LOCKER.get())) {
            level.setBlock(worldPosition, lower.setValue(ArmyLockerBlock.OPEN, open), Block.UPDATE_ALL);
        }
        BlockPos upPos = worldPosition.above();
        BlockState upper = level.getBlockState(upPos);
        if (upper.is(WBlocks.ARMY_LOCKER.get())) {
            level.setBlock(upPos, upper.setValue(ArmyLockerBlock.OPEN, open), Block.UPDATE_ALL);
        }
    }
}
