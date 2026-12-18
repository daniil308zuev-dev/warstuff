package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import warstuff.entity.EntitySignalFlare;

/** Корпус направлен вверх, только вспышка в зените поворачивается к камере. */
public class SignalFlareRenderer extends EntityRenderer<EntitySignalFlare> {
    private static final ResourceLocation BURST_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("warstuff", "textures/entity/flare_burst.png");
    private static final RenderType BURST_TYPE = RenderType.entityTranslucentEmissive(BURST_TEXTURE);
    private static final int FULL_BRIGHT = 15728880;
    /** Сколько тиков рисуется звезда взрыва (остальное - частицы). */
    private static final int BURST_RENDER_TICKS = 45;

    public SignalFlareRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(EntitySignalFlare entity) {
        return entity.isBurst() ? BURST_TEXTURE : RocketMesh.TEXTURE;
    }

    @Override
    public void render(EntitySignalFlare entity, float entityYaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        Vec3 camera = this.entityRenderDispatcher.camera.getPosition();
        float distance = (float) entity.getPosition(partialTicks).distanceTo(camera);
        float nearFade = smoothStep((distance - 4.0F) / 14.0F);
        if (nearFade <= 0.0F) {
            return;
        }
        poseStack.pushPose();
        DistantEffectHelper.pullWithinFog(entity, partialTicks, poseStack);
        if (entity.isBurst()) {
            poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
            float age = entity.age() - (EntitySignalFlare.RISE_TICKS + 1) + partialTicks;
            if (age >= 0 && age < BURST_RENDER_TICKS) {
                renderBurst(age, nearFade, poseStack, buffer);
            }
        } else {
            RocketMesh.draw(poseStack, buffer, nearFade, distance, entity.age() + partialTicks);
        }
        poseStack.popPose();
    }

    private static float smoothStep(float value) {
        float t = Mth.clamp(value, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static void renderBurst(float age, float nearFade, PoseStack stack, MultiBufferSource buffer) {
        // Между пиками оставляем спад яркости. Вторая вспышка гаснет к 45-му тику.
        float first = 1.0F - smoothStep(age / 14.0F);
        float second = smoothStep((age - 12) / 6) * (1.0F - (age - 18) / (BURST_RENDER_TICKS - 18));
        float brightness = nearFade * Math.max(first, second);
        float size = (9.5F + 0.15F * age) * nearFade;
        VertexConsumer star = buffer.getBuffer(BURST_TYPE);
        stack.pushPose();
        stack.mulPose(Axis.ZP.rotationDegrees(age * 2.2F));
        stack.scale(size, size, 1);
        quad(star, stack.last(), 255, 230, 215, Math.round(255 * brightness));
        stack.popPose();

        float core = nearFade * Math.max(1.0F - smoothStep(age / 9), second * second);
        if (core > 0) {
            stack.pushPose();
            stack.mulPose(Axis.ZP.rotationDegrees(38 + age * 3));
            float radius = 5.2F * nearFade * (1.0F + second * 0.35F);
            stack.scale(radius, radius, 1);
            quad(star, stack.last(), 255, 255, 255, Math.round(255 * core));
            stack.popPose();
        }
    }

    private static void quad(VertexConsumer consumer, PoseStack.Pose pose, int r, int g, int b, int a) {
        vertex(consumer, pose, -0.5F, -0.5F, 0.0F, 1.0F, r, g, b, a);
        vertex(consumer, pose, 0.5F, -0.5F, 1.0F, 1.0F, r, g, b, a);
        vertex(consumer, pose, 0.5F, 0.5F, 1.0F, 0.0F, r, g, b, a);
        vertex(consumer, pose, -0.5F, 0.5F, 0.0F, 0.0F, r, g, b, a);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float u, float v,
            int r, int g, int b, int a) {
        consumer.addVertex(pose, x, y, 0.0F)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                // Светлая сторона всегда обращена вверх, независимо от наклона камеры.
                .setNormal(0.0F, 1.0F, 0.0F);
    }
}
