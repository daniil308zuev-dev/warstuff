package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public final class BinocularsItem extends Item {
    public static final int USE_DURATION = 72000;
    public static final int MIN_ZOOM_STEP = 1;
    public static final int MAX_ZOOM_STEP = 6;

    public BinocularsItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.playSound(SoundEvents.SPYGLASS_USE, .65F, .9F);
        player.awardStat(Stats.ITEM_USED.get(this));
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        entity.playSound(SoundEvents.SPYGLASS_STOP_USING, .55F, .9F);
        return stack;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        entity.playSound(SoundEvents.SPYGLASS_STOP_USING, .55F, .9F);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPYGLASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.hint("tooltip.warstuff.binoculars"));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    public static int clampZoom(int step) {
        return Mth.clamp(step, MIN_ZOOM_STEP, MAX_ZOOM_STEP);
    }

    public static int zoomMultiplier(int step) {
        return clampZoom(step) * 2;
    }

    public static double fovForZoom(double multiplier, double baseFov) {
        double halfBase = Math.toRadians(baseFov * .5);
        return Math.toDegrees(Math.atan(Math.tan(halfBase) / multiplier) * 2);
    }

    public static int headingFromYaw(float yaw) {
        return Math.floorMod(Math.round(yaw + 180F), 360);
    }
}
