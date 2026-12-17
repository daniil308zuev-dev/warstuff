package warstuff.item;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.registry.WTriggers;

/**
 * Аптечка 1.7.10: мгновенно лечит на {@code heal} и вешает регенерацию на {@code 20 * heal} тиков.
 *
 * <p>Оригинал уменьшал стак всегда, включая творческий режим, — поведение сохранено.</p>
 */
public class wMedKit extends Item {
    private final int heal;

    public wMedKit(Properties properties, int heal) {
        super(properties);
        this.heal = heal;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            player.heal(this.heal);
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * this.heal, 0));
        }

        stack.shrink(1);
        if (player instanceof ServerPlayer serverPlayer) {
            String detail = BuiltInRegistries.ITEM.getKey(this).getPath();
            WTriggers.fire(serverPlayer, "medkit_used", detail);
        }
        // success, а не consume: оригинал возвращал стак и делал взмах руки.
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.stat("tooltip.warstuff.heal", WTooltip.num(this.heal)));
        tooltip.add(WTooltip.stat("tooltip.warstuff.regen", WTooltip.num(this.heal)));
        tooltip.add(WTooltip.hint("tooltip.warstuff.use"));
    }
}
