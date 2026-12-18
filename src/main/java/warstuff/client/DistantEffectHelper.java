package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import warstuff.WarStuff;
import warstuff.entity.EntityPlaneShadow;
import warstuff.entity.EntitySignalFlare;
import warstuff.entity.EntitySupplyDrop;

/** Сохраняет угловой размер дальних моделей при малой дальности прорисовки. */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class DistantEffectHelper {
    private DistantEffectHelper() {}

    /** LevelRenderer пропускает даже отслеживаемые сущности в неподготовленных секциях неба. */
    @SubscribeEvent
    public static void renderMissingSections(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var dispatcher = mc.getEntityRenderDispatcher();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof EntityPlaneShadow || entity instanceof EntitySignalFlare
                    || entity instanceof EntitySupplyDrop)) {
                continue;
            }
            // Повторяем только пропущенный случай. За границей мира движок рисует сам.
            if (mc.level.isOutsideBuildHeight(entity.blockPosition())
                    || event.getLevelRenderer().isSectionCompiled(entity.blockPosition())
                    || !dispatcher.shouldRender(entity, event.getFrustum(), camera.x, camera.y, camera.z)) {
                continue;
            }
            Vec3 offset = entity.getPosition(partial).subtract(camera);
            dispatcher.render(entity, offset.x, offset.y, offset.z, entity.getViewYRot(partial), partial,
                    event.getPoseStack(), mc.renderBuffers().bufferSource(), dispatcher.getPackedLightCoords(entity, partial));
        }
    }

    static void pullWithinFog(Entity entity, float partialTicks, PoseStack poseStack) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 offset = entity.getPosition(partialTicks).subtract(camera);
        double distance = offset.length();
        // Оставляем запас до границы тумана для краёв облака и купола.
        double limit = mc.gameRenderer.getRenderDistance() * 0.78;
        if (limit <= 0.0 || distance <= limit) {
            return;
        }
        // Сжатие глубины в дальней зоне оставляет самолёт позади вспышки.
        double projected = limit + (distance - limit) * limit / (4.0 * distance);
        float scale = (float) (projected / distance);
        Vec3 delta = offset.scale(scale - 1.0);
        poseStack.translate(delta.x, delta.y, delta.z);
        poseStack.scale(scale, scale, scale);
    }
}
