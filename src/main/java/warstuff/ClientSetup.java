package warstuff;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import warstuff.registry.WEntities;
import warstuff.weapon.RenderBullet;

/** Клиентская регистрация рендереров (в 1.7.10 — {@code ClientProxy.registerRenderers}). */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WEntities.BULLET.get(), RenderBullet::new);
    }
}
