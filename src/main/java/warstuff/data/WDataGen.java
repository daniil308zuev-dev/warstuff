package warstuff.data;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import warstuff.WarStuff;

/**
 * Точка входа датагена: {@code ./gradlew runData} пишет данные мода в {@code src/main/generated}.
 *
 * <p>В 1.7.10 рецепты регистрировались в рантайме ({@code GameRegistry.addRecipe}), в 1.21.1 это
 * датапак, поэтому 90 рецептов собираются этим провайдером.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class WDataGen {
    private WDataGen() {
    }

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        event.getGenerator().addProvider(event.includeServer(),
                new WRecipeProvider(event.getGenerator().getPackOutput(), event.getLookupProvider()));
    }
}
