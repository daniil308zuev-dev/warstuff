package warstuff.block;

import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WTriggers;

/**
 * Содержимое и кодовый замок бронированного сейфа подземного комплекса.
 * Пока сейф заперт, таблица добычи опечатана — воронки и компараторы не получают содержимое.
 */
public final class ComplexSafeBlockEntity extends RandomizableContainerBlockEntity {
    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    private String code = "0451";
    private boolean locked = true;
    @Nullable
    private ResourceKey<LootTable> sealedLoot;
    private long sealedSeed;
    private String titleKey = "container.warstuff.complex_safe_armory";

    public ComplexSafeBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.COMPLEX_SAFE.get(), pos, state);
    }

    public void seal(String pin, ResourceKey<LootTable> loot, long seed, String titleKey) {
        this.code = (pin != null && pin.length() == 4) ? pin : "0451";
        this.sealedLoot = loot;
        this.sealedSeed = seed;
        this.titleKey = titleKey;
        this.locked = true;
        setChanged();
    }

    public boolean locked() {
        return locked;
    }

    public String code() {
        return code;
    }

    public String titleKey() {
        return titleKey;
    }

    public boolean tryUnlock(ServerPlayer player, String attempt) {
        if (!(level instanceof ServerLevel server) || player.isSpectator()) return false;
        if (!locked) {
            player.openMenu(this);
            return true;
        }
        if (player.distanceToSqr(worldPosition.getCenter()) > 64.0) return false;
        if (attempt == null || !attempt.equals(code)) {
            server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7F, 0.55F);
            server.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.65F, 0.7F);
            player.displayClientMessage(Component.translatable("message.warstuff.safe.wrong_code")
                    .withStyle(ChatFormatting.RED), true);
            ComplexGeneratorBlockEntity gen = ComplexGeneratorBlockEntity.covering(server, worldPosition);
            if (gen != null) gen.raiseAlarm(worldPosition);
            return false;
        }
        locked = false;
        if (sealedLoot != null) {
            setLootTable(sealedLoot, sealedSeed);
            sealedLoot = null;
            sealedSeed = 0L;
        }
        BlockState state = getBlockState();
        if (state.getBlock() instanceof ComplexSafeBlock && !state.getValue(ComplexSafeBlock.UNLOCKED)) {
            server.setBlock(worldPosition, state.setValue(ComplexSafeBlock.UNLOCKED, true), Block.UPDATE_ALL);
        }
        setChanged();
        server.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.9F, 0.85F);
        server.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.55F, 1.25F);
        WTriggers.fire(player, "complex_safe");
        player.displayClientMessage(Component.translatable("message.warstuff.safe.unlocked")
                .withStyle(ChatFormatting.GREEN), true);
        player.openMenu(this);
        player.awardStat(Stats.OPEN_BARREL);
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

    @Override
    public int getContainerSize() {
        return 27;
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
        return Component.translatable(titleKey);
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return ChestMenu.threeRows(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("SafeCode", code);
        tag.putBoolean("Locked", locked);
        tag.putString("TitleKey", titleKey);
        if (locked && sealedLoot != null) {
            tag.putString("SealedLoot", sealedLoot.location().toString());
            tag.putLong("SealedSeed", sealedSeed);
        }
        if (!trySaveLootTable(tag)) {
            ContainerHelper.saveAllItems(tag, items, registries);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        String loaded = tag.getString("SafeCode");
        if (loaded.length() == 4) code = loaded;
        locked = tag.contains("Locked") ? tag.getBoolean("Locked") : true;
        if (tag.contains("TitleKey")) titleKey = tag.getString("TitleKey");
        if (tag.contains("SealedLoot")) {
            ResourceLocation loc = ResourceLocation.tryParse(tag.getString("SealedLoot"));
            sealedLoot = loc != null ? ResourceKey.create(Registries.LOOT_TABLE, loc) : null;
            sealedSeed = tag.getLong("SealedSeed");
        } else {
            sealedLoot = null;
            sealedSeed = 0L;
        }
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(tag)) {
            ContainerHelper.loadAllItems(tag, items, registries);
        }
    }
}
