package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Большая палатка: 478 блоков, извлечённых из {@code wBigTent} 1.7.10 (включая сундук с лутом). */
public final class wBigTent extends wStructureBlock {
    public wBigTent(Properties properties, int camo) {
        super(properties, camo);
    }

    @Override
    protected int[] parts() {
        return WStructures.BIG_TENT_PARTS;
    }

    @Override
    protected float deployVolume() {
        return 1.0F;
    }

    @Override
    protected float deployPitch() {
        return 0.90F;
    }

    /**
     * Лут сундука из оригинала: 2 кровати, 4 двери, 16 угля, 8 свинины, 16 факелов.
     * Сундук стоит в самом блоке-палатке {@code (0, 0, 0)}; слоты как в
     * {@code TileEntityChest.setInventorySlotContents} 1.7.10.
     */
    @Override
    protected void fillLoot(ServerLevel level, BlockPos origin) {
        if (level.getBlockEntity(origin) instanceof ChestBlockEntity chest) {
            chest.setItem(19, new ItemStack(Items.RED_BED));
            chest.setItem(20, new ItemStack(Items.RED_BED));
            chest.setItem(21, new ItemStack(Items.OAK_DOOR));
            chest.setItem(22, new ItemStack(Items.OAK_DOOR));
            chest.setItem(23, new ItemStack(Items.OAK_DOOR));
            chest.setItem(24, new ItemStack(Items.OAK_DOOR));
            chest.setItem(25, new ItemStack(Items.COAL, 16));
            chest.setItem(26, new ItemStack(Items.PORKCHOP, 8));
            chest.setItem(18, new ItemStack(Items.TORCH, 16));
        }
    }
}
