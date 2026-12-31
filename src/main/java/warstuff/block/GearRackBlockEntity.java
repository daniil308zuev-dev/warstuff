package warstuff.block;

import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.item.BackpackItem;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WTriggers;

/**
 * Слоты стойки для снаряжения (0=голова, 1=торс/рюкзак, 2=ноги, 3=обувь, 4=оружие, 5=прибор).
 * Синхронизируется на клиент для 3D-рендера в {@link warstuff.client.GearRackRenderer}.
 */
public final class GearRackBlockEntity extends BlockEntity implements Container {
    public static final int SLOT_HEAD = 0;
    public static final int SLOT_CHEST = 1;
    public static final int SLOT_LEGS = 2;
    public static final int SLOT_FEET = 3;
    public static final int SLOT_WEAPON = 4;
    public static final int SLOT_SIDE = 5;
    public static final int SIZE = 6;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    public GearRackBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.GEAR_RACK.get(), pos, state);
    }

    /** Мгновенный обмен всех 4 слотов брони + основного предмета в руке игрока со стойкой! */
    public void swapLoadout(ServerPlayer player) {
        boolean anyMoved = false;
        for (int i = 0; i < 4; i++) {
            ItemStack worn = player.getItemBySlot(ARMOR_SLOTS[i]).copy();
            ItemStack stored = items.get(i).copy();
            if (!worn.isEmpty() || !stored.isEmpty()) {
                player.setItemSlot(ARMOR_SLOTS[i], stored);
                items.set(i, worn);
                anyMoved = true;
            }
        }
        ItemStack held = player.getMainHandItem().copy();
        ItemStack rackWeapon = items.get(SLOT_WEAPON).copy();
        if (!held.isEmpty() || !rackWeapon.isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, rackWeapon);
            items.set(SLOT_WEAPON, held);
            anyMoved = true;
        }
        if (anyMoved) {
            sync();
            WTriggers.fire(player, "field_base_rack");
            player.level().playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_IRON.value(),
                    SoundSource.BLOCKS, 0.85F, 1.05F);
            player.displayClientMessage(Component.translatable("message.warstuff.rack.swapped")
                    .withStyle(ChatFormatting.GREEN), true);
        } else {
            player.displayClientMessage(Component.translatable("message.warstuff.rack.empty")
                    .withStyle(ChatFormatting.GRAY), true);
        }
    }

    /** Помещает или меняет один предмет в подходящем слоте стойки. */
    public void interactItem(ServerPlayer player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            takeOne(player);
            return;
        }
        int slot = targetSlotFor(held);
        ItemStack existing = items.get(slot).copy();
        ItemStack toStore = held.copyWithCount(1);
        items.set(slot, toStore);
        if (held.getCount() == 1) {
            player.setItemInHand(hand, existing);
        } else {
            held.shrink(1);
            if (!existing.isEmpty() && !player.addItem(existing)) {
                player.drop(existing, false);
            }
        }
        sync();
        player.level().playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_GENERIC.value(),
                SoundSource.BLOCKS, 0.75F, 1.1F);
        player.displayClientMessage(Component.translatable("message.warstuff.rack.stored", toStore.getHoverName())
                .withStyle(ChatFormatting.YELLOW), true);
    }

    /** Снимает верхний доступный предмет со стойки в руку игрока. */
    public void takeOne(ServerPlayer player) {
        int[] order = {SLOT_WEAPON, SLOT_SIDE, SLOT_HEAD, SLOT_CHEST, SLOT_LEGS, SLOT_FEET};
        for (int slot : order) {
            ItemStack st = items.get(slot);
            if (!st.isEmpty()) {
                items.set(slot, ItemStack.EMPTY);
                if (!player.addItem(st.copy())) {
                    player.drop(st.copy(), false);
                }
                sync();
                player.level().playSound(null, worldPosition, SoundEvents.ITEM_PICKUP,
                        SoundSource.BLOCKS, 0.65F, 1.1F);
                player.displayClientMessage(Component.translatable("message.warstuff.rack.taken", st.getHoverName())
                        .withStyle(ChatFormatting.GRAY), true);
                return;
            }
        }
        player.displayClientMessage(Component.translatable("message.warstuff.rack.empty")
                .withStyle(ChatFormatting.GRAY), true);
    }

    private int targetSlotFor(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) {
            return switch (armor.getType()) {
                case HELMET -> SLOT_HEAD;
                case CHESTPLATE, BODY -> SLOT_CHEST;
                case LEGGINGS -> SLOT_LEGS;
                case BOOTS -> SLOT_FEET;
            };
        }
        if (stack.getItem() instanceof BackpackItem) {
            return SLOT_CHEST;
        }
        if (!items.get(SLOT_WEAPON).isEmpty() && items.get(SLOT_SIDE).isEmpty()) {
            return SLOT_SIDE;
        }
        return SLOT_WEAPON;
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState st = getBlockState();
            level.sendBlockUpdated(worldPosition, st, st, Block.UPDATE_ALL);
        }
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
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public int getContainerSize() { return SIZE; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return slot >= 0 && slot < SIZE ? items.get(slot) : ItemStack.EMPTY; }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(items, slot, amount);
        if (!res.isEmpty()) sync();
        return res;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < SIZE) {
            items.set(slot, stack);
            sync();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
        sync();
    }
}
