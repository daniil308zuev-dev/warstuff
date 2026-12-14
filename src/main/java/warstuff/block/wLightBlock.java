package warstuff.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Углеродный светильник: по клику переключается на парный блок.
 *
 * <p>1.7.10 ставил замену с флагом 0 (без обновления соседей) — здесь это {@link Block#UPDATE_NONE}.</p>
 */
public final class wLightBlock extends Block {
    private final Supplier<Block> replacement;

    public wLightBlock(Properties properties, Supplier<Block> replacement) {
        super(properties);
        this.replacement = replacement;
    }

    private void toggle(Level level, BlockPos pos) {
        if (level instanceof ServerLevel) {
            level.setBlock(pos, this.replacement.get().defaultBlockState(), Block.UPDATE_NONE);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        toggle(level, pos);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        toggle(level, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
