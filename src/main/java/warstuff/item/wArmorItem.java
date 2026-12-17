package warstuff.item;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Элемент комплекта брони WarStuff (2.10): обычная броня плюс строка тултипа о бонусе
 * полного комплекта. Бонусы самих комплектов считает {@link warstuff.armor.WArmorSets}.
 */
public class wArmorItem extends ArmorItem {
    public static final String FOREST_KEY = "tooltip.warstuff.set_forest";
    public static final String DESERT_KEY = "tooltip.warstuff.set_desert";
    public static final String SNOW_KEY = "tooltip.warstuff.set_snow";

    private final String bonusKey;

    public wArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties, String bonusKey) {
        super(material, type, properties);
        this.bonusKey = bonusKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat(this.bonusKey));
    }
}
