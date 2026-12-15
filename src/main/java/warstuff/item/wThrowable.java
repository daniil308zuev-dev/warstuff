package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.entity.wFuseProjectile;

/**
 * Метательный заряд (бомба, динамит, граната, дымовая).
 *
 * <p>1.7.10 разбрасывал три одинаковых класса {@code wBomb}/{@code wDynamite}/{@code wGrenade},
 * отличавшихся только типом сущности; здесь это один класс с фабрикой сущности. Скорость и
 * разброс совпадают с {@code EntityThrowable}: 1.5 блока за тик, разброс 1.0. Предмет
 * расходуется и в творческом режиме — как в оригинале.</p>
 *
 * <p>В тултипе показываются характеристики: время фитиля, радиус взрыва (если он есть) и
 * дополнительные строки, которые передаёт предмет (осколки у гранат, дым у дымовой).</p>
 */
public class wThrowable extends Item {
    private final float damage;
    private final ProjectileFactory factory;
    private final TooltipAppender extraTooltip;

    public wThrowable(Properties properties, float damage, ProjectileFactory factory) {
        this(properties, damage, factory, null);
    }

    public wThrowable(Properties properties, float damage, ProjectileFactory factory,
            TooltipAppender extraTooltip) {
        super(properties);
        this.damage = damage;
        this.factory = factory;
        this.extraTooltip = extraTooltip;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            wFuseProjectile projectile = this.factory.create(level, player, this.damage);
            // Снаряд несёт брошенный предмет, чтобы рисоваться его летящей текстурой.
            projectile.setItem(stack);
            projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
            level.addFreshEntity(projectile);
            stack.shrink(1);
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.stat("tooltip.warstuff.fuse", WTooltip.num(wFuseProjectile.FUSE_TICKS / 20.0)));
        if (this.damage > 0.0F) {
            tooltip.add(WTooltip.stat("tooltip.warstuff.blast_radius", WTooltip.num(this.damage)));
        }
        if (this.extraTooltip != null) {
            this.extraTooltip.append(tooltip);
        }
        tooltip.add(WTooltip.hint("tooltip.warstuff.throwable"));
    }

    @FunctionalInterface
    public interface ProjectileFactory {
        wFuseProjectile create(Level level, Player thrower, float damage);
    }

    /** Дополнительные строки тултипа под конкретный снаряд. */
    @FunctionalInterface
    public interface TooltipAppender {
        void append(List<Component> tooltip);
    }
}
