package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import warstuff.block.wMineBlock;

/**
 * Предмет мины (2.12): block item с тултипом - радиус взрыва, время взвода, цепная реакция
 * и подсказка про обезвреживание ножом.
 */
public class wMineItem extends BlockItem {
    public static final String ARM_KEY = "tooltip.warstuff.mine_arm";
    public static final String CHAIN_KEY = "tooltip.warstuff.mine_chain";
    public static final String DEFUSE_KEY = "tooltip.warstuff.mine_defuse";

    public wMineItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WTooltip.stat("tooltip.warstuff.blast_radius", WTooltip.num(wMineBlock.BLAST_RADIUS)));
        tooltip.add(WTooltip.stat(ARM_KEY, WTooltip.num(wMineBlock.ARM_TICKS / 20.0)));
        tooltip.add(WTooltip.hint(CHAIN_KEY));
        tooltip.add(WTooltip.hint(DEFUSE_KEY));
    }
}
