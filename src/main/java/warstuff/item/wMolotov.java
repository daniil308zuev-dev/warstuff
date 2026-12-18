package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.entity.EntityMolotov;
import warstuff.registry.WSounds;

/**
 * Коктейль Молотова - метательный предмет.
 *
 * <p>Новинка 2.1: в 1.7.10 такого предмета не было. Бросается как граната (скорость 1.5,
 * разброс 1.0), но не имеет фитиля - снаряд разбивается о первое препятствие
 * ({@link EntityMolotov}).</p>
 */
public class wMolotov extends Item {
    public wMolotov(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ThrowHelper.beginUse(player, hand);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return ThrowHelper.TICKS;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (remaining > 0) {
            ThrowHelper.finish(level, entity, stack, this::launch);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        return ThrowHelper.finish(level, entity, stack, this::launch);
    }

    private void launch(Level level, Player player, ItemStack stack) {
        EntityMolotov molotov = new EntityMolotov(level, player);
        molotov.setItem(stack);
        molotov.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
        level.addFreshEntity(molotov);
        // Свой звук броска: короткий свист, не выстрел из лука.
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                WSounds.MOLOTOV_THROW.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        stack.shrink(1);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.stat("tooltip.warstuff.impact_break"));
        tooltip.add(WTooltip.stat("tooltip.warstuff.fire_radius", WTooltip.num(EntityMolotov.RADIUS)));
        tooltip.add(WTooltip.stat("tooltip.warstuff.fire_damage", WTooltip.num(EntityMolotov.MAX_DAMAGE)));
        tooltip.add(WTooltip.stat("tooltip.warstuff.burn_time", WTooltip.num(EntityMolotov.BURN_TICKS / 20.0)));
        tooltip.add(WTooltip.hint("tooltip.warstuff.throwable"));
    }
}
