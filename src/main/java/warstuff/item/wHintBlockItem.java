package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import warstuff.block.CampItems;

/**
 * BlockItem с подсказкой в тултипе: палатки и бункеры («поставьте и нажмите ПКМ»),
 * углеволоконный светильник («ПКМ по блоку - переключить»).
 */
public class wHintBlockItem extends BlockItem {
    private final String[] tooltipKeys;

    public wHintBlockItem(Block block, Properties properties, String... tooltipKeys) {
        super(block, properties);
        this.tooltipKeys = tooltipKeys;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        for (String key : this.tooltipKeys) {
            tooltip.add(WTooltip.hint(key));
        }
        if (CampItems.isLooted(stack)) {
            tooltip.add(WTooltip.hint("tooltip.warstuff.camp_looted"));
        }
    }
}
