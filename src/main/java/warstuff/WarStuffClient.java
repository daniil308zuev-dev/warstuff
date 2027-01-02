package warstuff;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Кнопка «Настройки» в списке модов. Отдельный класс, чтобы сервер не загружал экраны. */
@Mod(value = WarStuff.MOD_ID, dist = Dist.CLIENT)
public final class WarStuffClient {
    public WarStuffClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
