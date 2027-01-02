package warstuff;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import warstuff.block.wSupplyCrateBlock;
import warstuff.registry.WItems;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import warstuff.client.ThrownEquipmentRenderer;
import warstuff.client.FlashOverlay;
import warstuff.client.SquadSignalHud;
import warstuff.client.FlashRingParticle;
import warstuff.client.FlashStarParticle;
import warstuff.client.ShrapnelParticle;
import warstuff.client.SmokeCloudParticle;
import warstuff.client.ToxicGasParticle;
import warstuff.item.GasAnalyzerItem;
import warstuff.registry.WEntities;
import warstuff.client.SupplyDropRenderer;
import warstuff.client.SupplyCrateRenderer;
import warstuff.client.GearRackRenderer;
import warstuff.client.WallReconMapRenderer;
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
        event.registerBlockEntityRenderer(WBlockEntities.GEAR_RACK.get(), GearRackRenderer::new);
        event.registerBlockEntityRenderer(WBlockEntities.WALL_RECON_MAP.get(), WallReconMapRenderer::new);
        event.registerEntityRenderer(WEntities.PLANE_SHADOW.get(), PlaneShadowRenderer::new);
        WarStuff.LOGGER.info("WarStuff: рендереры зарегистрированы (бомба, динамит, граната, молотов, дымовая, флешбанг, нож, красная сигнальная ракета, ящик с парашютом, тень самолёта)");
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        SupplyCrateRenderer.registerModels(event);
    }

    @SubscribeEvent
    public static void registerCaseProperty(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(WItems.METAL_DETECTOR.get(),
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "signal"),
                (stack, level, entity, seed) -> entity != null && entity.getUseItem() == stack
                        ? (1 + warstuff.item.MetalDetector.scan(entity.level(), entity.blockPosition())) / 5F : 0F));
        event.enqueueWork(() -> ItemProperties.register(WItems.GAS_ANALYZER.get(),
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "hazard_level"),
                (stack, level, entity, seed) -> entity != null && entity.level() != null
                        ? GasAnalyzerItem.propertyValue(entity.level(), entity.blockPosition()) : 0F));
        // ItemProperties clamps the result to [0,1]. Keep thresholds in sync with tools/cases.py.
        event.enqueueWork(() -> ItemProperties.register(WItems.WSUPPLYCRATE.get(),
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "case_style"),
                (stack, level, entity, seed) -> wSupplyCrateBlock.Style.fromStack(stack).ordinal() / 16F));
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(WParticles.SHRAPNEL.get(), ShrapnelParticle.Provider::new);
        event.registerSpriteSet(WParticles.SMOKE.get(), SmokeCloudParticle.Provider::new);
        event.registerSpriteSet(WParticles.FLASH_RING.get(), FlashRingParticle.Provider::new);
        event.registerSpriteSet(WParticles.FLASH_STAR.get(), FlashStarParticle.Provider::new);
        event.registerSpriteSet(WParticles.TOXIC_GAS.get(), ToxicGasParticle.Provider::new);
    }

    /** Слои интерфейса: HUD сигналов отряда и экранная вспышка флешбанга. */
    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(SquadSignalHud.layerId(), SquadSignalHud::render);
        event.registerAboveAll(FlashOverlay.layerId(), FlashOverlay::render);
    }
}
