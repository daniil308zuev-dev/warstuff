package warstuff.item;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import warstuff.registry.WItems;
import warstuff.registry.WMaterials;
import warstuff.registry.WSounds;

/** Заряд в секундах. Состояние очков синхронизируется вместе с экипировкой. */
public final class NightVisionItem extends ArmorItem {
    public static final int CAPACITY = 900;
    public static final int PER_DUST = 300;
    private static final String CHARGE = "warstuff_nvg_charge";
    private static final String ACTIVE = "warstuff_nvg_active";

    public NightVisionItem(Item.Properties props) {
        super(WMaterials.NIGHT_VISION, Type.HELMET, props.stacksTo(1));
    }

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static int charge(ItemStack stack) {
        if (!stack.is(WItems.NIGHT_VISION.get())) return 0;
        CompoundTag tag = data(stack);
        return tag.contains(CHARGE) ? Math.clamp(tag.getInt(CHARGE), 0, CAPACITY) : CAPACITY;
    }

    public static void setCharge(ItemStack stack, int value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt(CHARGE, Math.clamp(value, 0, CAPACITY));
            if (value <= 0) tag.remove(ACTIVE);
        });
    }

    public static boolean isActive(ItemStack stack) {
        if (!stack.is(WItems.NIGHT_VISION.get())) return false;
        CompoundTag tag = data(stack);
        return tag.getBoolean(ACTIVE) && (!tag.contains(CHARGE) || tag.getInt(CHARGE) > 0);
    }

    private static void sound(ServerPlayer player, boolean on) {
        player.level().playSound(null, player.blockPosition(), on ? WSounds.NVG_ON.get() : WSounds.NVG_OFF.get(),
                SoundSource.PLAYERS, .65F, 1F);
    }

    public static void toggle(ServerPlayer player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!head.is(WItems.NIGHT_VISION.get()) || !player.isAlive() || player.isSpectator()
                || player.getCooldowns().isOnCooldown(head.getItem())) return;
        player.getCooldowns().addCooldown(head.getItem(), 8);
        if (charge(head) == 0) {
            player.displayClientMessage(Component.translatable("message.warstuff.nvg.depleted"), true);
            return;
        }
        boolean on = !isActive(head);
        CustomData.update(DataComponents.CUSTOM_DATA, head, tag -> tag.putBoolean(ACTIVE, on));
        sound(player, on);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()) {
            return super.use(level, player, hand);
        }
        ItemStack stack = player.getItemInHand(hand);
        ItemStack off = player.getOffhandItem();
        if (!level.isClientSide()) {
            if (charge(stack) == CAPACITY) {
                player.displayClientMessage(Component.translatable("message.warstuff.nvg.full"), true);
            } else if (!off.is(Items.REDSTONE)) {
                player.displayClientMessage(Component.translatable("message.warstuff.nvg.need_redstone"), true);
            } else {
                setCharge(stack, charge(stack) + PER_DUST);
                if (!player.getAbilities().instabuild) off.shrink(1);
                player.displayClientMessage(Component.translatable("message.warstuff.nvg.recharged", charge(stack)), true);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!(entity instanceof ServerPlayer player) || !isActive(stack)) return;
        if (player.getItemBySlot(EquipmentSlot.HEAD) != stack || !player.isAlive() || player.isSpectator()) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(ACTIVE));
            return;
        }
        // Не рассылаем обновления слота и атрибутов каждый тик.
        if (player.getAbilities().instabuild || player.tickCount % 20 != 0) return;
        int next = charge(stack) - 1;
        setCharge(stack, next);
        if (next == 0) {
            sound(player, false);
            player.displayClientMessage(Component.translatable("message.warstuff.nvg.depleted"), true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        int seconds = charge(stack);
        tooltip.add(WTooltip.stat("tooltip.warstuff.nvg.charge", seconds / 60, seconds % 60));
        tooltip.add(WTooltip.hint("tooltip.warstuff.nvg.toggle", Component.keybind("key.warstuff.nvg")));
        tooltip.add(WTooltip.hint("tooltip.warstuff.nvg.recharge"));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return charge(stack) < CAPACITY;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * charge(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float f = (float) charge(stack) / CAPACITY;
        return net.minecraft.util.Mth.hsvToRgb(f / 3.0F, 1.0F, 1.0F);
    }
}
