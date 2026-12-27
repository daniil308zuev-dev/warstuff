package warstuff.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import warstuff.item.ReconNotes.Kind;
import warstuff.registry.WTriggers;
import warstuff.worldgen.ReconSites;

public final class MilitaryPaper extends Item {
    public enum Sheet {
        TOPO("wtopographic"), INTEL("wrecondata"), PLAN("wofficerplan"),
        ORDER("worder", Kind.CHECKPOINT), LOG("wsignallog", Kind.TOWER),
        ROUTE("wpatrolroute", Kind.WRECK), FLIGHT("wflightlog", Kind.BASE),
        REPORT("wclassified", Kind.COMPLEX);

        public final String id;
        public final Kind target;

        Sheet(String id) {
            this(id, null);
        }

        Sheet(String id, Kind target) {
            this.id = id;
            this.target = target;
        }
    }

    public static final List<Sheet> PARTS = List.of(Sheet.TOPO, Sheet.INTEL, Sheet.PLAN);
    public final Sheet sheet;

    public MilitaryPaper(Properties props, Sheet sheet) {
        super(props.stacksTo(1));
        this.sheet = sheet;
    }

    public static boolean fragment(ItemStack stack) {
        return stack.getItem() instanceof MilitaryPaper paper && paper.sheet.target == null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (sheet.target == null) {
            player.displayClientMessage(Component.translatable("tooltip.warstuff.recon.fragment"), true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (level.dimension() != Level.OVERWORLD) {
            player.displayClientMessage(Component.translatable("message.warstuff.map.dimension"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (player instanceof ServerPlayer server && !server.isSpectator()) {
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            player.getCooldowns().addCooldown(this, 10);
            ReconSites.readDocument(server, sheet.target);
            WTriggers.fire(server, "recon_read", sheet.id);
        }
        player.playSound(SoundEvents.BOOK_PAGE_TURN, .65F, .85F);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (sheet.target == null) {
            tooltip.add(WTooltip.stat("gui.warstuff.recon.source." + sheet.id));
            tooltip.add(WTooltip.hint("tooltip.warstuff.recon.fragment"));
        } else {
            tooltip.add(WTooltip.hint("tooltip.warstuff.recon.read"));
        }
    }
}
