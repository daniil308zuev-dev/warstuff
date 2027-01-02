package warstuff.item;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import warstuff.worldgen.ReconSurvey;

public final class ReconMapItem extends Item {
    private static final String ID = "ws_recon_id";

    public ReconMapItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Nullable
    public static UUID id(ItemStack stack) {
        var tag = ReconNotes.getTag(stack);
        return tag.hasUUID(ID) ? tag.getUUID(ID) : null;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer player) || player.isSpectator() || level.dimension() != Level.OVERWORLD
                || player.tickCount % 8 != 0 || ReconNotes.find(player) != stack) return;
        if (player.tickCount % 40 == 0) ConvoyLog.transfer(player, stack);
        UUID id = id(stack);
        if (id == null) {
            UUID generated = UUID.randomUUID();
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(ID, generated));
            id = generated;
        }
        ReconSurvey.visit(player, stack, id, selected || player.getOffhandItem() == stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.dimension() != Level.OVERWORLD) {
            player.displayClientMessage(Component.translatable("message.warstuff.map.dimension"), true);
            return InteractionResultHolder.fail(stack);
        }
        player.playSound(SoundEvents.BOOK_PAGE_TURN, .65F, .9F);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(WTooltip.stat("tooltip.warstuff.map.count", ReconIntel.progress(stack)));
        tooltip.add(WTooltip.hint("tooltip.warstuff.map.open"));
        if (!ConvoyLog.routes(stack).isEmpty()) tooltip.add(WTooltip.hint("convoy.warstuff.toggle"));
        tooltip.add(WTooltip.hint("tooltip.warstuff.map.sight", Component.keybind("key.warstuff.sight")));
    }
}
