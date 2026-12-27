package warstuff.block;

import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.item.KeycardItem.Tier;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WItems;
import warstuff.worldgen.MilitaryBaseFeature;
import warstuff.worldgen.UndergroundComplexFeature;

/**
 * Содержимое военного ящика снабжения (3.1): 27 слотов, открывается как сундук, лут
 * раскладывает {@link warstuff.airdrop.AirdropLoot}. Метка {@code warstuff_airdrop} в
 * persistent data позволяет достижению отличить ящик сброса от обычных контейнеров.
 */
public class wSupplyCrateBlockEntity extends RandomizableContainerBlockEntity implements LidBlockEntity {
    // Только новые объекты получают пломбу. В запертом кейсе нет доступной
    // таблицы лута, даже если воронка или компаратор запросит содержимое.
    @Nullable private Tier tier;
    private boolean locked;
    private long sealedSeed;
    private int retractTicks;

    public void setSiteLoot(ResourceKey<LootTable> loot, long seed) {
        if (loot.equals(MilitaryBaseFeature.BARRACKS_LOOT)) tier = Tier.GREEN;
        else if (loot.equals(MilitaryBaseFeature.ARMORY_LOOT)) tier = Tier.YELLOW;
        else if (loot.equals(UndergroundComplexFeature.WORKSHOP_LOOT)) tier = Tier.RED;
        else {
            setLootTable(loot, seed);
            return;
        }
        locked = true;
        sealedSeed = seed;
        setChanged();
    }

    @Nullable
    public Tier tier() {
        return tier;
    }

    public boolean locked() {
        return locked;
    }

    public boolean tryUnlock(Player player) {
        if (!locked || !(level instanceof ServerLevel server) || player.isSpectator()) return false;
        ItemStack card = player.getMainHandItem();
        var required = WItems.CARDS.get(tier).get();
        if (!card.is(required)) card = player.getOffhandItem();
        if (!card.is(required)) {
            player.displayClientMessage(Component.translatable("message.warstuff.keycard.required",
                    Component.translatable(required.getDescriptionId()).withStyle(tier.color)), true);
            playSound(getBlockState(), SoundEvents.IRON_DOOR_CLOSE);
            return false;
        }
        ResourceKey<LootTable> loot = switch (tier) {
            case GREEN -> MilitaryBaseFeature.BARRACKS_LOOT;
            case YELLOW -> MilitaryBaseFeature.ARMORY_LOOT;
            case RED -> UndergroundComplexFeature.WORKSHOP_LOOT;
        };
        locked = false;
        setLootTable(loot, sealedSeed);
        sealedSeed = 0;
        card.consume(1, player);
        setChanged();
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        playSound(getBlockState(), SoundEvents.IRON_TRAPDOOR_OPEN);
        player.displayClientMessage(Component.translatable("message.warstuff.keycard.unlocked").withStyle(
                ChatFormatting.GREEN), true);
        return true;
    }

    @Override
    public boolean canOpen(Player player) {
        return !locked && super.canOpen(player);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return !locked && super.canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItem(Container target, int slot, ItemStack stack) {
        return !locked && super.canTakeItem(target, slot, stack);
    }

    private void writeReader(CompoundTag tag) {
        if (tier != null) {
            tag.putString("CardTier", tier.name);
            tag.putBoolean("Sealed", locked);
        }
    }

    private void readReader(CompoundTag tag) {
        boolean wasLocked = locked;
        tier = null;
        String id = tag.getString("CardTier");
        for (Tier t : Tier.values()) if (id.equals(t.name)) tier = t;
        locked = tier != null && tag.getBoolean("Sealed");
        if (wasLocked && !locked && tier != null && level != null && level.isClientSide) retractTicks = 5;
    }

    public float boltExtension(float partialTick) {
        return locked ? 1F : Math.max(0F, (retractTicks - partialTick) / 5F);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeReader(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        readReader(tag);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    private final ChestLidController lid = new ChestLidController();
    private final ContainerOpenersCounter openersCounter = new ContainerOpenersCounter() {
        @Override
        protected void onOpen(Level level, BlockPos pos, BlockState state) {
            wSupplyCrateBlockEntity.this.playSound(state, SoundEvents.BARREL_OPEN);
        }

        @Override
        protected void onClose(Level level, BlockPos pos, BlockState state) {
            wSupplyCrateBlockEntity.this.playSound(state, SoundEvents.BARREL_CLOSE);
        }

        @Override
        protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int oldCount, int newCount) {
            boolean open = newCount > 0;
            if (state.getValue(wSupplyCrateBlock.OPEN) != open) {
                level.setBlock(pos, state.setValue(wSupplyCrateBlock.OPEN, open), Block.UPDATE_ALL);
            }
        }

        @Override
        protected boolean isOwnContainer(Player player) {
            if (player.containerMenu instanceof ChestMenu menu) {
                Container container = menu.getContainer();
                return container == wSupplyCrateBlockEntity.this;
            }
            return false;
        }
    };

    public wSupplyCrateBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.SUPPLY_CRATE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel server) warstuff.worldgen.ReconSites.register(server, this);
        // В сохранении ящик мог быть открыт. После загрузки проверяем, есть ли ещё зрители.
        if (this.level instanceof ServerLevel server && this.getBlockState().getValue(wSupplyCrateBlock.OPEN)) {
            server.scheduleTick(this.worldPosition, this.getBlockState().getBlock(), 1);
        }
    }

    static void animateLid(Level level, BlockPos pos, BlockState state, wSupplyCrateBlockEntity crate) {
        if (crate.retractTicks > 0) crate.retractTicks--;
        crate.lid.shouldBeOpen(state.getValue(wSupplyCrateBlock.OPEN));
        crate.lid.tickLid();
    }

    @Override
    public float getOpenNess(float partialTick) {
        return this.lid.getOpenness(partialTick);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeReader(tag);
        if (locked) tag.putLong("SealedSeed", sealedSeed);
        if (!this.trySaveLootTable(tag)) {
            ContainerHelper.saveAllItems(tag, this.items, registries);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readReader(tag);
        sealedSeed = tag.getLong("SealedSeed");
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        if (!this.tryLoadLootTable(tag)) {
            ContainerHelper.loadAllItems(tag, this.items, registries);
        }
    }

    @Override
    public int getContainerSize() {
        return 27;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable(getBlockState().getValue(wSupplyCrateBlock.STYLE).translationKey());
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return ChestMenu.threeRows(containerId, inventory, this);
    }

    @Override
    public void startOpen(Player player) {
        if (!this.remove && !player.isSpectator()) {
            this.openersCounter.incrementOpeners(player, this.getLevel(), this.getBlockPos(), this.getBlockState());
        }
    }

    @Override
    public void stopOpen(Player player) {
        if (!this.remove && !player.isSpectator()) {
            this.openersCounter.decrementOpeners(player, this.getLevel(), this.getBlockPos(), this.getBlockState());
        }
    }

    public void recheckOpen() {
        if (!this.remove) {
            this.openersCounter.recheckOpeners(this.getLevel(), this.getBlockPos(), this.getBlockState());
        }
    }

    void playSound(BlockState state, SoundEvent sound) {
        if (this.level == null) {
            return;
        }
        Vec3i normal = state.getValue(wSupplyCrateBlock.FACING).getNormal();
        double x = this.worldPosition.getX() + 0.5 + normal.getX() / 2.0;
        double y = this.worldPosition.getY() + 0.5 + normal.getY() / 2.0;
        double z = this.worldPosition.getZ() + 0.5 + normal.getZ() / 2.0;
        this.level.playSound(null, x, y, z, sound, SoundSource.BLOCKS, 0.55F,
                this.level.random.nextFloat() * 0.1F + 0.9F);
    }
}
