package warstuff;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import warstuff.client.ShrapnelParticle;
import warstuff.client.SmokeCloudParticle;
import warstuff.registry.WEntities;
import warstuff.registry.WParticles;

/**
 * Клиентская регистрация рендереров (в 1.7.10 — {@code ClientProxy.registerRenderers}).
 *
 * <p>Снаряды мода несут предмет и рисуются его летящей текстурой ({@link ThrownItemRenderer}),
 * как ванильные снежок/яйцо. В 1.7.10 они были невидимыми; здесь видны в полёте.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WEntities.BOMB.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(WEntities.DYNAMITE.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(WEntities.GRENADE.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(WEntities.MOLOTOV.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(WEntities.SMOKE_GRENADE.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(WEntities.FLASHBANG.get(), ThrownItemRenderer::new);
        WarStuff.LOGGER.info("WarStuff: рендереры летящих предметов зарегистрированы (бомба, динамит, граната, молотов, дымовая, флешбанг)");
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(WParticles.SHRAPNEL.get(), ShrapnelParticle.Provider::new);
        event.registerSpriteSet(WParticles.SMOKE.get(), SmokeCloudParticle.Provider::new);
    }
}
