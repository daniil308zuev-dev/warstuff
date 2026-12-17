package warstuff.block;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import warstuff.registry.WTriggers;

/**
 * Ящик лагеря (палатки и бункер).
 *
 * <p>ПКМ по поставленному ящику разворачивает постройку волной (см. {@link CampDeployer}).
 * После разворачивания ящик исчезает вместе с остальной раскладкой: сворачивание делается
 * Shift+ПКМ по любому блоку оболочки лагеря (ткань, скат, камуфляж, бронеплиты, мешки, дверь).
 * Чтобы поставить блок вплотную к ящику, используйте приседание + ПКМ. Сломанный ящик
 * возвращает предмет лагеря.</p>
 */
abstract class wStructureBlock extends Block {
    private final int camo;

    protected wStructureBlock(Properties properties, int camo) {
        super(properties);
        this.camo = camo;
    }

    protected abstract CampType campType();

    private InteractionResult deploy(Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel serverLevel) {
            CampType type = this.campType();
            boolean started = CampDeployer.start(serverLevel, pos, type, this.camo);
            if (started) {
                WTriggers.fire(player, "camp_built", type.name().toLowerCase(Locale.ROOT));
            }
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
        InteractionResult result = deploy(level, pos, player);
        return result == InteractionResult.SUCCESS ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        return deploy(level, pos, player);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel serverLevel) {
            // Ящик помнит, был ли уже использован его сундук (см. CampItems/CampData).
            boolean looted = CampData.get(serverLevel).takePacked(pos);
            if (!player.isCreative()) {
                Block.popResource(level, pos, CampItems.create(this.campType(), this.camo, looted));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel) {
            CampData.get(serverLevel).setPacked(pos, CampItems.isLooted(stack));
        }
    }
}
