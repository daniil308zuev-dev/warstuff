package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import warstuff.registry.WBlocks;
import warstuff.registry.WSounds;

/**
 * Общая часть палаток и бункеров: по клику разворачивают зашитую структуру из блоков камуфляжа.
 *
 * <p>В 1.7.10 это был {@code onBlockActivated}, который срабатывал независимо от предмета в руке,
 * поэтому здесь перекрыты и {@link #useItemOn}, и {@link #useWithoutItem} — иначе с блоком в руке
 * игра поставила бы блок вместо разворачивания палатки.</p>
 */
abstract class wStructureBlock extends Block {
    private final int camo;

    protected wStructureBlock(Properties properties, int camo) {
        super(properties);
        this.camo = camo;
    }

    protected abstract int[] parts();

    /** Звук разворота; бункер подменяет его на более тяжёлый. */
    protected Holder<SoundEvent> deploySound() {
        return WSounds.TENT_DEPLOY;
    }

    /** Громкость звука разворота (большая палатка громче). */
    protected float deployVolume() {
        return 0.9F;
    }

    /** Высота звука разворота (большая палатка звучит ниже). */
    protected float deployPitch() {
        return 1.0F;
    }

    private Block camoBlock() {
        return switch (this.camo) {
            case 0 -> WBlocks.FCAMO.get();
            case 1 -> WBlocks.DCAMO.get();
            case 2 -> WBlocks.SCAMO.get();
            default -> throw new IllegalStateException("Неизвестный индекс камуфляжа: " + this.camo);
        };
    }

    private InteractionResult deploy(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            WStructures.place(serverLevel, pos, parts(), camoBlock());
            fillLoot(serverLevel, pos);
            serverLevel.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    this.deploySound().value(), SoundSource.BLOCKS, this.deployVolume(), this.deployPitch());
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Наполняет сундук структуры лутом, как оригинал делал через {@code TileEntityChest}
     * сразу после установки блока сундука. По умолчанию сундуков нет (бункер).
     */
    protected void fillLoot(ServerLevel level, BlockPos origin) {
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        // Как в 1.7.10: сидя с предметом в руке, игрок ставит предмет, а не разворачивает палатку.
        if (player.isSecondaryUseActive()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        InteractionResult result = deploy(level, pos);
        return result == InteractionResult.SUCCESS ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return deploy(level, pos);
    }
}
