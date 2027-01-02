package warstuff.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.block.HazardBarrelBlock;
import warstuff.block.HazardBarrelBlockEntity;
import warstuff.registry.WTriggers;

/**
 * Портативный газоанализатор (4.1.0).
 * Засекает утечки повреждённых химических бочек в радиусе 14 блоков даже через стены,
 * меняет свечение шкалы на 3D-модели и подаёт звуковое предупреждение.
 */
public final class GasAnalyzerItem extends Item {
    public static final String TOOLTIP_KEY = "tooltip.warstuff.gas_analyzer";
    public static final int RANGE = 14;
    private static final int VERTICAL_RANGE = 8;

    public record Reading(int level, double distance) {
        public static final Reading CLEAN = new Reading(0, Double.POSITIVE_INFINITY);
    }

    public GasAnalyzerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** Ищет ближайшую протекающую химическую бочку в загруженных чанках. */
    public static Reading scan(Level level, BlockPos origin) {
        double bestSq = RANGE * RANGE + 0.001;
        for (int cx = (origin.getX() - RANGE) >> 4; cx <= (origin.getX() + RANGE) >> 4; cx++) {
            for (int cz = (origin.getZ() - RANGE) >> 4; cz <= (origin.getZ() + RANGE) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (var be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof HazardBarrelBlockEntity barrel) || barrel.isRemoved()) continue;
                    BlockStateCheck: {
                        var st = barrel.getBlockState();
                        if (!(st.getBlock() instanceof HazardBarrelBlock) || !st.getValue(HazardBarrelBlock.LEAKING)) {
                            break BlockStateCheck;
                        }
                        BlockPos bp = barrel.getBlockPos();
                        if (Math.abs(bp.getY() - origin.getY()) > VERTICAL_RANGE) break BlockStateCheck;
                        double dSq = bp.distSqr(origin);
                        if (dSq < bestSq) bestSq = dSq;
                    }
                }
            }
        }
        if (bestSq > RANGE * RANGE) {
            return Reading.CLEAN;
        }
        double dist = Math.sqrt(bestSq);
        int lvl = dist <= HazardBarrelBlockEntity.GAS_RADIUS ? 3 : dist <= 8.5 ? 2 : 1;
        return new Reading(lvl, dist);
    }

    /** Значение клиентского предиката {@code warstuff:hazard_level} для переключения шкалы 3D-модели. */
    public static float propertyValue(Level level, BlockPos origin) {
        return switch (scan(level, origin).level()) {
            case 1 -> 0.35F;
            case 2 -> 0.70F;
            case 3 -> 1.0F;
            default -> 0.0F;
        };
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer sp)) return;
        if (!isSelected && sp.getOffhandItem() != stack) return;
        if (sp.tickCount % 10 != 0) return;

        Reading reading = scan(level, sp.blockPosition());
        if (reading.level() == 0) return;
        WTriggers.fire(sp, "hazard_detect");

        int beepPeriod = switch (reading.level()) {
            case 1 -> 30;
            case 2 -> 20;
            default -> 10;
        };
        if (sp.tickCount % beepPeriod == 0) {
            level.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(),
                    SoundSource.PLAYERS, 0.42F, 0.92F + reading.level() * 0.32F);
        }
        if (reading.level() == 3 || sp.tickCount % 20 == 0) {
            sp.displayClientMessage(statusMessage(reading), true);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            Reading reading = scan(level, player.blockPosition());
            player.displayClientMessage(statusMessage(reading), true);
            level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(),
                    SoundSource.PLAYERS, 0.5F, reading.level() == 0 ? 0.8F : 0.95F + reading.level() * 0.3F);
            if (reading.level() > 0 && player instanceof ServerPlayer sp) {
                WTriggers.fire(sp, "hazard_detect");
            }
            player.getCooldowns().addCooldown(this, 10);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static Component statusMessage(Reading reading) {
        int meters = Math.max(1, (int) Math.round(reading.distance()));
        return switch (reading.level()) {
            case 1 -> Component.translatable("message.warstuff.analyzer.trace", meters).withStyle(ChatFormatting.YELLOW);
            case 2 -> Component.translatable("message.warstuff.analyzer.danger", meters).withStyle(ChatFormatting.GOLD);
            case 3 -> Component.translatable("message.warstuff.analyzer.critical")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            default -> Component.translatable("message.warstuff.analyzer.clean").withStyle(ChatFormatting.GREEN);
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat(TOOLTIP_KEY));
    }
}
