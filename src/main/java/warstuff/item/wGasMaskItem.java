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
 * Противогаз (2.11): шлем, защищающий от дыма и ослабляющий флешбанг.
 *
 * <p>Занят слот шлема, поэтому вместе с ним полный комплект брони не собирается - это
 * осознанный выбор между защитой от дыма/вспышки и бонусом сета. Защиту применяют
 * {@link warstuff.entity.EntitySmokeGrenade} (не накладывает слепоту и «В дыму») и
 * {@link warstuff.entity.EntityFlashbang} (без слепоты, тошнота и оглушение втрое короче,
 * экранная засветка слабее).</p>
 */
public class wGasMaskItem extends ArmorItem {
    public static final String SMOKE_KEY = "tooltip.warstuff.gas_mask";
    public static final String FLASH_KEY = "tooltip.warstuff.gas_mask_flash";
    public static final String SLOT_KEY = "tooltip.warstuff.gas_mask_slot";

    /** Множитель длительности эффектов флешбанга для того, кто в противогазе. */
    public static final float FLASH_DURATION_FACTOR = 1.0F / 3.0F;
    /** Множитель экранной засветки флешбанга для того, кто в противогазе. */
    public static final float FLASH_SCREEN_FACTOR = 0.35F;

    public wGasMaskItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    /** Надет ли противогаз (в слоте шлема) на это существо. */
    public static boolean isWornBy(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(WItems.GAS_MASK.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat(SMOKE_KEY));
        tooltip.add(WTooltip.stat(FLASH_KEY));
        tooltip.add(WTooltip.hint(SLOT_KEY));
    }
}
