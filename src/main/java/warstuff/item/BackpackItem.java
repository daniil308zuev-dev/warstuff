package warstuff.item;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import warstuff.block.BackpackMenu;

public final class BackpackItem extends BlockItem implements Equipable {
    public BackpackItem(Block block, Properties properties) {
        super(block, properties.stacksTo(1).component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.CHEST;
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive()) return InteractionResultHolder.pass(player.getItemInHand(hand));
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return context.isSecondaryUseActive() ? super.useOn(context) : InteractionResult.PASS;
    }

    public static void openWorn(Player player) {
        var pack = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!(pack.getItem() instanceof BackpackItem) || !player.isAlive() || player.isSpectator()
                || player.containerMenu != player.inventoryMenu) return;

        // Записываем каждое изменение сразу, в том числе при переносе через Shift.
        // Сам нагрудный слот не входит в открытое меню.
        var storage = new SimpleContainer(BackpackMenu.SIZE) {
            @Override
            public boolean stillValid(Player wearer) {
                return wearer == player && wearer.isAlive() && wearer.getItemBySlot(EquipmentSlot.CHEST) == pack;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                pack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(getItems()));
            }
        };
        pack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(storage.getItems());
        player.openMenu(new SimpleMenuProvider((id, inventory, owner) ->
                new BackpackMenu(id, inventory, storage), pack.getHoverName()));
        player.playNotifySound(SoundEvents.BUNDLE_INSERT, player.getSoundSource(), .7F, .9F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var stored = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        lines.add(WTooltip.stat("tooltip.warstuff.pack.count", stored.nonEmptyStream().count(), BackpackMenu.SIZE));
        lines.add(WTooltip.hint("tooltip.warstuff.pack.wear", Component.keybind("key.warstuff.backpack")));
        lines.add(WTooltip.hint("tooltip.warstuff.pack.place"));
    }
}
