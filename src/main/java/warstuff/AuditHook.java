package warstuff;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Приёмочная сверка реестров против 1.7.10.
 *
 * <p>Включается только с {@code -Dwarstuff.audit=true} (Gradle: {@code ./gradlew runServer -PwarstuffAudit}).
 * Печатает все id мода и останавливает сервер, чтобы проверку можно было прогнать скриптом
 * {@code .legacy/tools/compare_registry.py}.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class AuditHook {
    private static final List<String> IGNORED = List.of("air");

    private AuditHook() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!Boolean.getBoolean("warstuff.audit")) {
            return;
        }

        BuiltInRegistries.BLOCK.keySet().stream()
                .filter(id -> id.getNamespace().equals(WarStuff.MOD_ID))
                .map(ResourceLocation::getPath)
                .sorted()
                .forEach(path -> System.out.println("WARSTUFF-AUDIT block " + path));

        BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> id.getNamespace().equals(WarStuff.MOD_ID))
                .map(ResourceLocation::getPath)
                .filter(path -> !IGNORED.contains(path))
                .sorted()
                .forEach(path -> System.out.println("WARSTUFF-AUDIT item " + path));

        System.out.println("WARSTUFF-AUDIT done");
        event.getServer().halt(false);
    }
}
