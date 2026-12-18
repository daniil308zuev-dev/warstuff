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

/**
 * Рендер сигнальной ракеты (3.3): яркий красный билборд с ракетой, белой полосой,
 * пламенем и красным ореолом, а под ним - вытянутый светящийся красно-оранжевый след
 * ({@code flare_trail.png}) длиной до 11 блоков, чтобы подъём ракеты на 120 блоков был
 * хорошо виден с земли. Текстуры эмиссивные (не зависят от освещения) и повёрнуты к
 * камере. После взрыва вместо ракеты на ~2.2 секунды разворачивается большая красная
 * звезда-вспышка ({@code flare_burst.png}) с белым ядром и второй пульсацией-мерцанием;
 * дальше остаются только частицы залпа и падающие угольки.
 *
 * <p>На старте размер и яркость зависят от расстояния до фактической камеры.</p>
 */
public class SignalFlareRenderer extends EntityRenderer<EntitySignalFlare> {
    private static final ResourceLocation ROCKET_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("warstuff", "textures/entity/flare_rocket.png");
    private static final ResourceLocation BURST_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("warstuff", "textures/entity/flare_burst.png");
    private static final ResourceLocation TRAIL_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("warstuff", "textures/entity/flare_trail.png");
    private static final RenderType ROCKET_TYPE = RenderType.entityTranslucentEmissive(ROCKET_TEXTURE);
    private static final RenderType BURST_TYPE = RenderType.entityTranslucentEmissive(BURST_TEXTURE);
    private static final RenderType TRAIL_TYPE = RenderType.entityTranslucentEmissive(TRAIL_TEXTURE);
    private static final int FULL_BRIGHT = 15728880;
    /** Сколько тиков рисуется звезда взрыва (остальное - частицы). */
    private static final int BURST_RENDER_TICKS = 45;

    public SignalFlareRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(EntitySignalFlare entity) {
        return ROCKET_TEXTURE;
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
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        if (entity.isBurst()) {
            float age = entity.age() - (EntitySignalFlare.RISE_TICKS + 1) + partialTicks;
            if (age >= 0 && age < BURST_RENDER_TICKS) {
                renderBurst(age, nearFade, poseStack, buffer);
            }
        } else {
            renderRocket(entity, partialTicks, poseStack, buffer, nearFade, distance);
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

    private static void renderRocket(EntitySignalFlare entity, float partialTicks, PoseStack stack,
            MultiBufferSource buffer, float nearFade, float distance) {
        float flicker = 0.93F + 0.07F * Mth.sin((entity.tickCount + partialTicks) * 1.9F);
        float scale = flicker * nearFade;
        float trail = smoothStep((distance - 8.0F) / 30.0F);
        if (trail > 0) {
            stack.pushPose();
            stack.translate(0.0, -0.75F * scale, 0.0);
            stack.scale(1.25F * flicker * trail, 10.5F * trail, 1.0F);
            // Узкое начало под соплом и плавный переход к полной ширине шлейфа.
            VertexConsumer tail = buffer.getBuffer(TRAIL_TYPE);
            int alpha = Math.round(225 * trail);
            PoseStack.Pose pose = stack.last();
            vertex(tail, pose, -0.5F, -1, 0, 1, 255, 255, 255, alpha);
            vertex(tail, pose, 0.5F, -1, 1, 1, 255, 255, 255, alpha);
            vertex(tail, pose, 0.18F, 0, 1, 0, 255, 255, 255, alpha);
            vertex(tail, pose, -0.18F, 0, 0, 0, 255, 255, 255, alpha);
            stack.popPose();
        }
        stack.pushPose();
        stack.translate(0.0, 0.55F * scale, 0.0);
        stack.scale(2.0F * scale, 3.8F * scale, 1.0F);
        quad(buffer.getBuffer(ROCKET_TYPE), stack.last(), 255, 255, 255, Math.round(255 * nearFade));
        stack.popPose();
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
