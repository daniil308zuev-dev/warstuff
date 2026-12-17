package warstuff.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import warstuff.registry.WTriggers;

/**
 * Углеродный светильник: по клику переключается на парный блок.
 *
 * <p>1.7.10 ставил замену с флагом 0 и полагался на то, что {@code onBlockActivated}
 * выполнялся и на клиенте (клиент сам менял свой блок). В 1.21.1 переключение идёт только
 * на сервере, поэтому с флагом 0 клиент не получил бы обновление и светильник «не менялся»
 * бы глазами. Здесь {@link Block#UPDATE_CLIENTS}: блок синхронизируется клиентам и свет
 * пересчитывается, соседи не будятся — как и задумывал оригинал.</p>
 */
public final class wLightBlock extends Block {
    private final Supplier<Block> replacement;

    public wLightBlock(Properties properties, Supplier<Block> replacement) {
        super(properties);
        this.replacement = replacement;
    }

    private void toggle(Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel) {
            level.setBlock(pos, this.replacement.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            if (player instanceof ServerPlayer serverPlayer) {
                WTriggers.fire(serverPlayer, "light_toggled");
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        // Как в 1.7.10: сидя с предметом в руке, игрок ставит предмет, а не переключает светильник.
        if (player.isSecondaryUseActive()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        toggle(level, pos, player);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        toggle(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
