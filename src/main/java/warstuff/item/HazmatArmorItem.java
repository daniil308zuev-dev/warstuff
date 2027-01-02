package warstuff.item;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import warstuff.registry.WItems;

/**
 * Костюм химзащиты (4.1.0): куртка, штаны и сапоги.
 * Слот головы намеренно оставлен под противогаз со сменным фильтром.
 */
public final class HazmatArmorItem extends ArmorItem {
    public static final String TOOLTIP_KEY = "tooltip.warstuff.hazmat_piece";

    public HazmatArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    public static boolean isFullSuit(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.CHEST).is(WItems.HAZMAT_BODY.get())
                && entity.getItemBySlot(EquipmentSlot.LEGS).is(WItems.HAZMAT_LEGS.get())
                && entity.getItemBySlot(EquipmentSlot.FEET).is(WItems.HAZMAT_BOOTS.get());
    }

    public static int wornPieces(LivingEntity entity) {
        int count = 0;
        if (entity.getItemBySlot(EquipmentSlot.CHEST).is(WItems.HAZMAT_BODY.get())) count++;
        if (entity.getItemBySlot(EquipmentSlot.LEGS).is(WItems.HAZMAT_LEGS.get())) count++;
        if (entity.getItemBySlot(EquipmentSlot.FEET).is(WItems.HAZMAT_BOOTS.get())) count++;
        return count;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat(TOOLTIP_KEY));
    }
}
