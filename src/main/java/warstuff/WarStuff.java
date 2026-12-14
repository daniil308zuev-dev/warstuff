package warstuff;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * WarStuff: палатки, бункеры, камуфляж и снаряжение.
 *
 * <p>Порт 1:1 с Forge 1.7.10 (исходники утрачены, эталон восстановлен декомпиляцией
 * оригинального jar — см. {@code .legacy/}).</p>
 */
@Mod(WarStuff.MOD_ID)
public final class WarStuff {
    public static final String MOD_ID = "warstuff";
    public static final Logger LOGGER = LogUtils.getLogger();

    public WarStuff(IEventBus modBus, ModContainer container) {
        LOGGER.info("WarStuff {} загружается", container.getModInfo().getVersion());
    }
}
