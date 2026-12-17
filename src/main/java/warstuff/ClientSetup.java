package warstuff;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import warstuff.client.FlashOverlay;
import warstuff.client.FlashRingParticle;
import warstuff.client.FlashStarParticle;
import warstuff.client.ShrapnelParticle;
import warstuff.client.SmokeCloudParticle;
import warstuff.registry.WEntities;
import warstuff.client.SupplyDropRenderer;
import warstuff.client.PlaneShadowRenderer;
import warstuff.client.SignalFlareRenderer;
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
        event.registerEntityRenderer(WEntities.THROWN_KNIFE.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(WEntities.SIGNAL_FLARE.get(), SignalFlareRenderer::new);
        event.registerEntityRenderer(WEntities.SUPPLY_DROP.get(), SupplyDropRenderer::new);
        event.registerEntityRenderer(WEntities.PLANE_SHADOW.get(), PlaneShadowRenderer::new);
        WarStuff.LOGGER.info("WarStuff: рендереры зарегистрированы (бомба, динамит, граната, молотов, дымовая, флешбанг, нож, красная сигнальная ракета, ящик с парашютом, тень самолёта)");
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(WParticles.SHRAPNEL.get(), ShrapnelParticle.Provider::new);
        event.registerSpriteSet(WParticles.SMOKE.get(), SmokeCloudParticle.Provider::new);
        event.registerSpriteSet(WParticles.FLASH_RING.get(), FlashRingParticle.Provider::new);
        event.registerSpriteSet(WParticles.FLASH_STAR.get(), FlashStarParticle.Provider::new);
    }

    /** Слой экранной вспышки флешбанга: рисуется поверх всего интерфейса. */
    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(FlashOverlay.layerId(), FlashOverlay::render);
    }
}
