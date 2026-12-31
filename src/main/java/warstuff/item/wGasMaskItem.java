package warstuff.item;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import warstuff.registry.WItems;

/**
 * Противогаз (2.11 + 4.1.0): шлем, защищающий от дыма и ослабляющий флешбанг,
 * а также оснащённый сменным угольным фильтром против токсичного газа лаборатории.
 *
 * <p>Защита от дымовой гранаты и флешбанга ({@link #isWornBy}) намеренно НЕ зависит
 * от ресурса фильтра, чтобы вне химической лаборатории противогаз работал как прежде.</p>
 */
public class wGasMaskItem extends ArmorItem {
    public static final String SMOKE_KEY = "tooltip.warstuff.gas_mask";
    public static final String FLASH_KEY = "tooltip.warstuff.gas_mask_flash";
    public static final String SLOT_KEY = "tooltip.warstuff.gas_mask_slot";
    public static final String FILTER_KEY = "tooltip.warstuff.gas_mask_filter";
    public static final String FILTER_SWAP_KEY = "tooltip.warstuff.gas_mask_filter_swap";

    /** Запас нового сменного фильтра в секундах работы в облаке токсичного газа. */
    public static final int FILTER_CAPACITY = 180;
    private static final String FILTER_TAG = "warstuff_gas_filter";

    /** Множитель длительности эффектов флешбанга для того, кто в противогазе. */
    public static final float FLASH_DURATION_FACTOR = 1.0F / 3.0F;
    /** Множитель экранной засветки флешбанга для того, кто в противогазе. */
    public static final float FLASH_SCREEN_FACTOR = 0.35F;

    public wGasMaskItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    /** Надет ли противогаз (в слоте шлема) на это существо. Не зависит от ресурса фильтра. */
    public static boolean isWornBy(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(WItems.GAS_MASK.get());
    }

    public static int filterCharge(ItemStack stack) {
        if (!stack.is(WItems.GAS_MASK.get())) return 0;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(FILTER_TAG) ? Math.clamp(tag.getInt(FILTER_TAG), 0, FILTER_CAPACITY) : FILTER_CAPACITY;
    }

    public static void setFilterCharge(ItemStack stack, int seconds) {
        if (!stack.is(WItems.GAS_MASK.get())) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack,
                tag -> tag.putInt(FILTER_TAG, Math.clamp(seconds, 0, FILTER_CAPACITY)));
    }

    /** Есть ли на существе противогаз с непустым фильтром (требуется в токсичном газе). */
    public static boolean hasActiveFilter(LivingEntity entity) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        return head.is(WItems.GAS_MASK.get()) && filterCharge(head) > 0;
    }

    /** Расходует ресурс фильтра (в творческом режиме бесплатно) и возвращает остаток. */
    public static int drainFilter(LivingEntity entity, int seconds) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (!head.is(WItems.GAS_MASK.get())) return 0;
        int current = filterCharge(head);
        if (entity instanceof Player player && player.getAbilities().instabuild) {
            return current;
        }
        int next = Math.max(0, current - Math.max(0, seconds));
        if (next != current) {
            setFilterCharge(head, next);
        }
        return next;
    }

    /** Заменяет отработанный фильтр противогаза на свежий. */
    public static boolean replaceFilter(Player player, ItemStack maskStack, ItemStack filterStack) {
        if (!maskStack.is(WItems.GAS_MASK.get()) || !filterStack.is(WItems.GAS_FILTER.get())) {
            return false;
        }
        if (filterCharge(maskStack) >= FILTER_CAPACITY) {
            player.displayClientMessage(Component.translatable("message.warstuff.gasmask.filter_full")
                    .withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        setFilterCharge(maskStack, FILTER_CAPACITY);
        if (!player.getAbilities().instabuild) {
            filterStack.shrink(1);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(),
                SoundSource.PLAYERS, 0.75F, 1.25F);
        player.displayClientMessage(Component.translatable("message.warstuff.gasmask.filter_replaced",
                fmt2(FILTER_CAPACITY / 60), fmt2(FILTER_CAPACITY % 60))
                .withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    private static String fmt2(int value) {
        return String.format(Locale.ROOT, "%02d", value);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown()
                && player.getOffhandItem().is(WItems.GAS_FILTER.get())) {
            ItemStack mask = player.getItemInHand(hand);
            if (!level.isClientSide) {
                replaceFilter(player, mask, player.getOffhandItem());
            }
            return InteractionResultHolder.sidedSuccess(mask, level.isClientSide);
        }
        return super.use(level, player, hand);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return super.isBarVisible(stack) || filterCharge(stack) < FILTER_CAPACITY;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        if (filterCharge(stack) < FILTER_CAPACITY) {
            return Math.round(13.0F * filterCharge(stack) / FILTER_CAPACITY);
        }
        return super.getBarWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        if (filterCharge(stack) < FILTER_CAPACITY) {
            float ratio = (float) filterCharge(stack) / FILTER_CAPACITY;
            return Mth.hsvToRgb(ratio * 0.33F, 1.0F, 1.0F);
        }
        return super.getBarColor(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat(SMOKE_KEY));
        tooltip.add(WTooltip.stat(FLASH_KEY));
        int sec = filterCharge(stack);
        tooltip.add(WTooltip.stat(FILTER_KEY, fmt2(sec / 60), fmt2(sec % 60)));
        tooltip.add(WTooltip.hint(FILTER_SWAP_KEY));
        tooltip.add(WTooltip.hint(SLOT_KEY));
    }
}
