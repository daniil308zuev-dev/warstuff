package warstuff.registry;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import warstuff.WarStuff;
import warstuff.block.wBunker;

/**
 * Вкладка WarStuff.
 * <p>В порядке регистрации, без старых ящиков бункеров.</p>
 */
public final class WCreativeTab {
    public static DeferredHolder<CreativeModeTab, CreativeModeTab> WARSTUFF;

    private WCreativeTab() {
    }

    public static void init() {
        WARSTUFF = WarStuff.CREATIVE_TABS.register("warstuff", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.wTab"))
                .icon(() -> new ItemStack(WItems.WF_BODY.get()))
                .displayItems((parameters, output) -> WItems.ALL.forEach(holder -> {
                    var item = holder.get();
                    if (!(item instanceof BlockItem block && block.getBlock() instanceof wBunker)) {
                        output.accept(item);
                    }
                }))
                .build());
    }
}
