package warstuff.item;

import java.util.List;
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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.block.CamoNetCanopyBlock;
import warstuff.registry.WBlocks;

/**
 * Комплект развёртываемой маскировочной сети (2x2, 3x3 или 5x5) для укрытия
 * полевой базы и техники с автоподбором камуфляжа под биом.
 */
public final class CamoNetKitItem extends Item {
    public static final String TOOLTIP_KEY = "tooltip.warstuff.camo_net_kit";
    private final int span;

    public CamoNetKitItem(Properties properties, int span) {
        super(properties.stacksTo(8));
        this.span = span;
    }

    public int span() {
        return span;
    }

    public static int camoForBiome(Level level, BlockPos pos) {
        Biome biome = level.getBiome(pos).value();
        float temp = biome.getBaseTemperature();
        if (temp <= 0.15F) return 2; // snow
        if (temp >= 1.5F && !biome.hasPrecipitation()) return 1; // desert
        return 0; // forest
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        // Клик по земле разворачивает навес на высоте 3 блоков (под ним свободно проходит игрок).
        BlockPos center = face == Direction.UP ? clicked.above(3) : clicked.relative(face);
        int start = -(span / 2);
        int end = start + span - 1;
        int camo = camoForBiome(level, center);
        BlockState netState = WBlocks.CAMO_NET_CANOPY.get().defaultBlockState()
                .setValue(CamoNetCanopyBlock.CAMO, camo);

        int placed = 0;
        for (int dx = start; dx <= end; dx++) {
            for (int dz = start; dz <= end; dz++) {
                BlockPos target = center.offset(dx, 0, dz);
                if (!level.isInWorldBounds(target)) continue;
                if (level.getBlockState(target).canBeReplaced()) {
                    if (!level.isClientSide) {
                        level.setBlock(target, netState, Block.UPDATE_ALL);
                    }
                    placed++;
                }
            }
        }
        if (placed == 0) {
            if (!level.isClientSide && player != null) {
                player.displayClientMessage(Component.translatable("message.warstuff.camo_net.no_space")
                        .withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            if (player != null && !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
            level.playSound(null, center, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.9F, 0.95F);
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.warstuff.camo_net.deployed", span, span)
                        .withStyle(ChatFormatting.GREEN), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat(TOOLTIP_KEY, span, span));
    }
}
