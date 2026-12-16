package warstuff.registry;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import warstuff.WarStuff;

/**
 * Вкладка WarStuff.
 *
 * <p>Иконка — {@code WfBody}, как {@code wTab.getTabIconItem()} в 1.7.10. Содержимое — все 95 записей
 * в порядке регистрации оригинала. Ключ локализации сохранён из 1.7.10 ({@code itemGroup.wTab}).</p>
 */
public final class WCreativeTab {
    public static DeferredHolder<CreativeModeTab, CreativeModeTab> WARSTUFF;

    private WCreativeTab() {
    }

    public static void init() {
        WARSTUFF = WarStuff.CREATIVE_TABS.register("warstuff", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.wTab"))
                .icon(() -> new ItemStack(WItems.WF_BODY.get()))
                .displayItems((parameters, output) -> WItems.ALL.forEach(item -> output.accept(item.get())))
                .build());
    }
}
