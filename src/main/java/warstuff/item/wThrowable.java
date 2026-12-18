package warstuff.item;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.entity.ThrowStats;
import warstuff.entity.wFuseProjectile;

/**
 * Метательный заряд (бомба, динамит, граната, дымовая).
 *
 * <p>1.7.10 разбрасывал три одинаковых класса {@code wBomb}/{@code wDynamite}/{@code wGrenade},
 * отличавшихся только типом сущности; здесь это один класс с фабрикой сущности. Скорость и
 * разброс совпадают с {@code EntityThrowable}: 1.5 блока за тик, разброс 1.0. Предмет
 * расходуется и в творческом режиме — как в оригинале.</p>
 *
 * <p>Характеристики приходят из {@link ThrowStats}: из них же строятся строки тултипа
 * (фитиль, радиус взрыва, осколки), поэтому подсказка всегда совпадает с поведением.</p>
 */
public class wThrowable extends Item {
    private final ThrowStats stats;
    private final ProjectileFactory factory;
    private final TooltipAppender extraTooltip;
    private final Holder<SoundEvent> throwSound;

    public wThrowable(Properties properties, ThrowStats stats, ProjectileFactory factory) {
        this(properties, stats, factory, null, null);
    }

    public wThrowable(Properties properties, ThrowStats stats, ProjectileFactory factory,
            TooltipAppender extraTooltip) {
        this(properties, stats, factory, extraTooltip, null);
    }

    public wThrowable(Properties properties, ThrowStats stats, ProjectileFactory factory,
            TooltipAppender extraTooltip, Holder<SoundEvent> throwSound) {
        super(properties);
        this.stats = stats;
        this.factory = factory;
        this.extraTooltip = extraTooltip;
        this.throwSound = throwSound;
    }

    /** Характеристики снаряда (используются в том числе аудитом). */
    public ThrowStats stats() {
        return this.stats;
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
        wFuseProjectile projectile = this.factory.create(level, player, this.stats);
        // Снаряд несёт брошенный предмет, чтобы сохранить его модель в полёте.
        projectile.setItem(stack);
        projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
        level.addFreshEntity(projectile);
        if (this.throwSound != null) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    this.throwSound.value(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
        stack.shrink(1);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.stat("tooltip.warstuff.fuse", WTooltip.num(this.stats.fuseTicks() / 20.0)));
        if (this.stats.hasBlast()) {
            tooltip.add(WTooltip.stat("tooltip.warstuff.blast_radius", WTooltip.num(this.stats.blastRadius())));
        }
        if (this.stats.hasFragments()) {
            tooltip.add(WTooltip.stat("tooltip.warstuff.fragments",
                    WTooltip.num(this.stats.fragmentDamage()), WTooltip.num(this.stats.fragmentRadius())));
        }
        if (this.extraTooltip != null) {
            this.extraTooltip.append(tooltip);
        }
        tooltip.add(WTooltip.hint("tooltip.warstuff.throwable"));
    }

    @FunctionalInterface
    public interface ProjectileFactory {
        wFuseProjectile create(Level level, Player thrower, ThrowStats stats);
    }

    /** Дополнительные строки тултипа под конкретный снаряд. */
    @FunctionalInterface
    public interface TooltipAppender {
        void append(List<Component> tooltip);
    }
}
