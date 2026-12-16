package warstuff.block;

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
 * Ящик лагеря (палатки и бункер).
 *
 * <p>ПКМ по поставленному ящику разворачивает постройку волной (см. {@link CampDeployer}).
 * В развёрнутом лагере тот же ящик стоит внутри у входа как маркер: ПКМ по нему сворачивает
 * лагерь обратно в предмет. Повреждённый лагерь свернуть нельзя - сначала нужно убрать
 * лишние/восстановить разрушенные блоки (целостность проверяет {@link CampDeployer}).</p>
 *
 * <p>Приседание + ПКМ пропускает действие, чтобы можно было поставить блок вплотную к ящику.
 * Сломанный ящик (свёрнутый или маркер) возвращает предмет лагеря.</p>
 */
abstract class wStructureBlock extends Block {
    private final int camo;

    protected wStructureBlock(Properties properties, int camo) {
        super(properties);
        this.camo = camo;
    }

    protected abstract CampType campType();

    private InteractionResult deployOrFold(Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel serverLevel) {
            CampType type = this.campType();
            if (CampDeployer.isCampMarker(serverLevel, pos, type, this.camo)) {
                boolean folded = CampDeployer.fold(serverLevel, pos, type, this.camo, player);
                return folded ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
            }
            boolean started = CampDeployer.start(serverLevel, pos, type, this.camo, player);
            return started ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        return InteractionResult.sidedSuccess(true);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isSecondaryUseActive()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        InteractionResult result = deployOrFold(level, pos, player);
        return result == InteractionResult.SUCCESS ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        return deployOrFold(level, pos, player);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative()) {
            Block.popResource(level, pos, new ItemStack(CampStructures.foldItem(this.campType(), this.camo)));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
