package warstuff.item;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import warstuff.registry.WItems;

public final class FlashlightItem extends Item {
    private static final String SWITCH = "warstuff_flashlight";

    public FlashlightItem(Properties properties) {
        super(properties);
    }

    public static boolean isLit(ItemStack stack) {
        return stack.is(WItems.FLASHLIGHT.get())
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(SWITCH);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            boolean lit = !isLit(stack);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                if (lit) {
                    tag.putBoolean(SWITCH, true);
                } else {
                    tag.remove(SWITCH);
                }
            });
            level.playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS,
                    0.55F, lit ? 1.2F : 0.85F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.hint("tooltip.warstuff.flashlight_switch"));
        tooltip.add(WTooltip.hint(isLit(stack) ? "tooltip.warstuff.flashlight_on" : "tooltip.warstuff.flashlight_off"));
    }
}
