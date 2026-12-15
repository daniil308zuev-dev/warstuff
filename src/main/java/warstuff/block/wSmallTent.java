package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;

/** Палатка 5x7x3: 144 блока, извлечённых из {@code wSmallTent} 1.7.10 (включая сундук с лутом). */
public final class wSmallTent extends wStructureBlock {
    public wSmallTent(Properties properties, int camo) {
        super(properties, camo);
    }

    @Override
    protected int[] parts() {
        return WStructures.SMALL_TENT_PARTS;
    }

    /**
     * Лут сундука из оригинала: кровать, 2 двери, 16 угля, 8 свинины, 16 факелов.
     * Сундук с лутом стоит в {@code (0, 0, +1)}, пустой — в {@code (-1, 0, +1)}; слоты как в
     * {@code TileEntityChest.setInventorySlotContents} 1.7.10.
     */
    @Override
    protected void fillLoot(ServerLevel level, BlockPos origin) {
        BlockPos lootChestPos = origin.offset(0, 0, 1);
        BlockPos emptyChestPos = origin.offset(-1, 0, 1);
        if (level.getBlockEntity(lootChestPos) instanceof ChestBlockEntity chest) {
            chest.setItem(20, new ItemStack(Items.RED_BED));
            chest.setItem(21, new ItemStack(Items.OAK_DOOR));
            chest.setItem(22, new ItemStack(Items.OAK_DOOR));
            chest.setItem(23, new ItemStack(Items.COAL, 16));
            chest.setItem(24, new ItemStack(Items.PORKCHOP, 8));
            chest.setItem(13, new ItemStack(Items.TORCH, 16));
        }

        // В 1.7.10 TileEntityChest сам склеивал соседние сундуки в двойной на первом тике.
        // В 1.21.1 setBlock оставляет их одиночными, поэтому соединяем явно: западный — LEFT,
        // восточный (с лутом) — RIGHT, оба смотрят на север, как в оригинале (meta 2).
        BlockState emptyState = level.getBlockState(emptyChestPos);
        BlockState lootState = level.getBlockState(lootChestPos);
        if (emptyState.getBlock() instanceof ChestBlock && lootState.getBlock() instanceof ChestBlock) {
            level.setBlock(emptyChestPos, emptyState
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                    .setValue(BlockStateProperties.CHEST_TYPE, ChestType.LEFT), Block.UPDATE_CLIENTS);
            level.setBlock(lootChestPos, lootState
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                    .setValue(BlockStateProperties.CHEST_TYPE, ChestType.RIGHT), Block.UPDATE_CLIENTS);
        }
    }
}
