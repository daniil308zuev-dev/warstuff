package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.entity.EntityThrownKnife;
import warstuff.registry.WTriggers;

/**
 * Боевой нож WarStuff (2.13): остаётся рубящим оружием (как в 1.7.10), но ПКМ бросает его
 * метательным снарядом. Брошенный нож наносит свой урон, втыкается/падает на месте
 * попадания и его можно подобрать; при попадании в моба срабатывает достижение
 * "knife_thrown_kill", сам бросок - "knife_thrown". В креативе нож тоже расходуется из
 * стака и возвращается предметом на земле, чтобы не было бесконечного дюпа.
 */
public class wKnifeItem extends SwordItem {
    public static final String THROW_DAMAGE_KEY = "tooltip.warstuff.throw_damage";
    public static final String THROW_HINT_KEY = "tooltip.warstuff.knife_throw";
    /** Скорость полёта брошенного ножа (как у снежка/яйца, чуть быстрее). */
    public static final float THROW_SPEED = 1.8F;
    /** Разброс при броске. */
    public static final float THROW_INACCURACY = 0.7F;

    private final float throwDamage;

    public wKnifeItem(Tier tier, Item.Properties properties, float throwDamage) {
        super(tier, properties);
        this.throwDamage = throwDamage;
    }

    public float throwDamage() {
        return this.throwDamage;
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
        EntityThrownKnife knife = new EntityThrownKnife(level, player, stack.copyWithCount(1), this.throwDamage);
        knife.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F,
                THROW_SPEED, THROW_INACCURACY);
        level.addFreshEntity(knife);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.7F, 1.35F);
        WTriggers.fire(player, "knife_thrown");
        stack.shrink(1);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat(THROW_DAMAGE_KEY, WTooltip.num(this.throwDamage)));
        tooltip.add(WTooltip.hint(THROW_HINT_KEY));
    }
}
