package warstuff.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.LevelReader;
import warstuff.block.wSupplyCrateBlock;

public final class KeycardItem extends Item {
    public enum Tier {
        GREEN("green", ChatFormatting.GREEN),
        YELLOW("yellow", ChatFormatting.YELLOW),
        RED("red", ChatFormatting.RED);

        public final String name;
        public final ChatFormatting color;

        Tier(String name, ChatFormatting color) {
            this.name = name;
            this.color = color;
        }

        public String id() {
            return "wkeycard_" + name;
        }
    }

    private final Tier tier;

    public KeycardItem(Properties props, Tier tier) {
        super(props.stacksTo(16));
        this.tier = tier;
    }

    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        return level.getBlockState(pos).getBlock() instanceof wSupplyCrateBlock;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.warstuff.keycard." + tier.name).withStyle(tier.color));
        tooltip.add(Component.translatable("tooltip.warstuff.keycard.use").withStyle(ChatFormatting.GRAY));
    }
}
