package warstuff.weapon;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import warstuff.registry.WItems;

/**
 * M32 из 1.7.10.
 *
 * <p>Стреляет, если игрок в творческом режиме или в инвентаре есть патрон
 * ({@code consumeInventoryItem(wM32Bullet)}); патрон тратится, звук — {@code random.bow},
 * громкость 0.5, высота {@code 0.4 / (rand * 0.4 + 0.8)}. В 1.21.1 этот звук называется
 * {@code minecraft:entity.arrow.shoot}.</p>
 */
public class itemRifle extends Item {
    public itemRifle(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            // Клиент решает, будет ли взмах руки, как оригинал (creative || есть патрон).
            boolean canFire = player.getAbilities().instabuild
                    || player.getInventory().contains(new ItemStack(WItems.M32_BULLET.get()));
            return canFire ? InteractionResultHolder.success(stack) : InteractionResultHolder.pass(stack);
        }

        if (!player.getAbilities().instabuild && !consumeBullet(player)) {
            return InteractionResultHolder.pass(stack);
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT,
                SoundSource.PLAYERS, 0.5F, 0.4F / (level.random.nextFloat() * 0.4F + 0.8F));

        EntityBullet bullet = new EntityBullet(level, player);
        bullet.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
        level.addFreshEntity(bullet);

        return InteractionResultHolder.success(stack);
    }

    private static boolean consumeBullet(Player player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack candidate = player.getInventory().getItem(slot);
            if (candidate.is(WItems.M32_BULLET.get())) {
                candidate.shrink(1);
                return true;
            }
        }

        return false;
    }
}
