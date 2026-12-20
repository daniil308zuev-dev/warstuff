package warstuff;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import warstuff.client.ThrownEquipmentRenderer;
import warstuff.client.FlashOverlay;
import warstuff.client.FlashRingParticle;
import warstuff.client.FlashStarParticle;
import warstuff.client.ShrapnelParticle;
import warstuff.client.SmokeCloudParticle;
import warstuff.registry.WEntities;
import warstuff.client.SupplyDropRenderer;
import warstuff.client.SupplyCrateRenderer;
import warstuff.client.PlaneShadowRenderer;
import warstuff.client.SignalFlareRenderer;
import warstuff.registry.WParticles;
import warstuff.registry.WBlockEntities;

/** Клиентские модели и эффекты. */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WEntities.BOMB.get(), ThrownEquipmentRenderer::new);
        event.registerEntityRenderer(WEntities.DYNAMITE.get(), ThrownEquipmentRenderer::new);
        event.registerEntityRenderer(WEntities.GRENADE.get(), ThrownEquipmentRenderer::new);
        event.registerEntityRenderer(WEntities.MOLOTOV.get(), ThrownEquipmentRenderer::new);
        event.registerEntityRenderer(WEntities.SMOKE_GRENADE.get(), ThrownEquipmentRenderer::new);
        event.registerEntityRenderer(WEntities.FLASHBANG.get(), ThrownEquipmentRenderer::new);
        event.registerEntityRenderer(WEntities.THROWN_KNIFE.get(), ThrownEquipmentRenderer::new);
        event.registerEntityRenderer(WEntities.SIGNAL_FLARE.get(), SignalFlareRenderer::new);
        event.registerEntityRenderer(WEntities.SUPPLY_DROP.get(), SupplyDropRenderer::new);
        event.registerBlockEntityRenderer(WBlockEntities.SUPPLY_CRATE.get(), SupplyCrateRenderer::new);
        event.registerEntityRenderer(WEntities.PLANE_SHADOW.get(), PlaneShadowRenderer::new);
        WarStuff.LOGGER.info("WarStuff: рендереры зарегистрированы (бомба, динамит, граната, молотов, дымовая, флешбанг, нож, красная сигнальная ракета, ящик с парашютом, тень самолёта)");
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(SupplyCrateRenderer.LID_MODEL);
        event.register(SupplyCrateRenderer.CLOSED_MODEL);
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
