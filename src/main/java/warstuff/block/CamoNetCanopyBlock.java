package warstuff.block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import warstuff.registry.WItems;

/**
 * Навесной блок маскировочной сети (4.2.0): адаптируется под биом (лес/пустыня/снег),
 * пропускает игрока снизу; Shift + ПКМ сворачивает всю связанную сеть обратно в комплект.
 */
public final class CamoNetCanopyBlock extends Block {
    /** 0 — лес, 1 — пустыня, 2 — снег. */
    public static final IntegerProperty CAMO = IntegerProperty.create("camo", 0, 2);
    private static final VoxelShape SHAPE = Block.box(0.0, 13.5, 0.0, 16.0, 15.5, 16.0);

    public CamoNetCanopyBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CAMO, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CAMO);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        int camo = state.getValue(CAMO);
        Set<BlockPos> cluster = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        cluster.add(pos);
        queue.add(pos);
        while (!queue.isEmpty() && cluster.size() < 25) {
            BlockPos cur = queue.poll();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos next = cur.relative(dir);
                if (cluster.contains(next)) continue;
                BlockState ns = level.getBlockState(next);
                if (ns.is(this) && ns.getValue(CAMO) == camo) {
                    cluster.add(next);
                    queue.add(next);
                    if (cluster.size() >= 25) break;
                }
            }
        }
        for (BlockPos p : cluster) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (!player.getAbilities().instabuild) {
            Item kit = cluster.size() >= 17 ? WItems.CAMO_NET_LARGE.get()
                    : cluster.size() >= 6 ? WItems.CAMO_NET_MEDIUM.get()
                    : WItems.CAMO_NET_SMALL.get();
            ItemStack stack = new ItemStack(kit);
            if (!player.addItem(stack)) player.drop(stack, false);
        }
        level.playSound(null, pos, SoundEvents.GRASS_BREAK, SoundSource.BLOCKS, 0.85F, 1.05F);
        player.displayClientMessage(Component.translatable("message.warstuff.camo_net.folded")
                .withStyle(ChatFormatting.GRAY), true);
        return InteractionResult.CONSUME;
    }
}
