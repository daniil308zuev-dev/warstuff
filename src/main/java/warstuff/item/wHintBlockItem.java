package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * BlockItem с подсказкой в тултипе: палатки и бункеры («поставьте и нажмите ПКМ»),
 * углеволоконный светильник («ПКМ по блоку - переключить»).
 */
public class wHintBlockItem extends BlockItem {
    private final String tooltipKey;

    public wHintBlockItem(Block block, Properties properties, String tooltipKey) {
        super(block, properties);
        this.tooltipKey = tooltipKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.hint(this.tooltipKey));
    }
}
