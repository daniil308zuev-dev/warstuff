package warstuff.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import warstuff.entity.wFuseProjectile;

/**
 * Метательный заряд (бомба, динамит, граната).
 *
 * <p>1.7.10 разбрасывал три одинаковых класса {@code wBomb}/{@code wDynamite}/{@code wGrenade},
 * отличавшихся только типом сущности; здесь это один класс с фабрикой сущности. Скорость и
 * разброс совпадают с {@code EntityThrowable}: 1.5 блока за тик, разброс 1.0. Предмет
 * расходуется и в творческом режиме — как в оригинале.</p>
 */
public class wThrowable extends Item {
    private final float damage;
    private final ProjectileFactory factory;

    public wThrowable(Properties properties, float damage, ProjectileFactory factory) {
        super(properties);
        this.damage = damage;
        this.factory = factory;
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

    @FunctionalInterface
    public interface ProjectileFactory {
        wFuseProjectile create(Level level, Player thrower, float damage);
    }
}
