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
import net.minecraft.world.entity.Entity;
import warstuff.entity.EntitySignalFlare;

/**
 * Рендер сигнальной ракеты (3.3): яркий красный билборд с ракетой, белой полосой,
 * пламенем и красным ореолом, а под ним - вытянутый светящийся красно-оранжевый след
 * ({@code flare_trail.png}) длиной ~11 блоков, чтобы подъём ракеты на 120 блоков был
 * хорошо виден с земли. Текстуры эмиссивные (не зависят от освещения) и повёрнуты к
 * камере. После взрыва вместо ракеты на ~2.2 секунды разворачивается большая красная
 * звезда-вспышка ({@code flare_burst.png}) с белым ядром и второй пульсацией-мерцанием;
 * дальше остаются только частицы залпа и падающие угольки.
 *
 * <p>Пока ракета ближе 6 блоков к камере (старт у игрока), билборды не рисуются: иначе
 * камера оказывается внутри квада и полэкрана заливается красным.</p>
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
    /** Не рисуем билборд ракеты, пока камера ближе 6 блоков (старт у игрока). */
    private static final double MIN_CAMERA_DIST_SQ = 36.0;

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
        Entity cameraEntity = this.entityRenderDispatcher.camera.getEntity();
        boolean close = cameraEntity != null && cameraEntity.distanceToSqr(entity) < MIN_CAMERA_DIST_SQ;
        if (!entity.isBurst()) {
            if (!close) {
                renderRocket(entity, partialTicks, poseStack, buffer);
            }
            return;
        }
        if (close) {
            return;
        }
        int t = entity.age() - (EntitySignalFlare.RISE_TICKS + 1);
        if (t < 0 || t > BURST_RENDER_TICKS) {
            return;
        }
        float f = t + partialTicks;
        poseStack.pushPose();
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        // Основная красная звезда: растёт и гаснет примерно за 1.7 секунды.
        float fade1 = Math.max(0.0F, 1.0F - f / 34.0F);
        if (fade1 > 0.02F) {
            float grow = 1.0F + 0.85F * (f / 34.0F);
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(f * 1.8F));
            poseStack.scale(9.0F * grow, 9.0F * grow, 1.0F);
            int alpha = Mth.clamp((int) (255.0F * (float) Math.pow(fade1, 1.15)), 0, 255);
            quad(buffer.getBuffer(BURST_TYPE), poseStack.last(), 255, 220, 200, alpha);
            poseStack.popPose();
        }
        // Белое ядро в первые 0.6 секунды.
        if (f < 12.0F) {
            float fade = 1.0F - f / 12.0F;
            float size = 4.2F * (1.0F + 0.75F * (f / 12.0F));
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(38.0F + f * 3.0F));
            poseStack.scale(size, size, 1.0F);
            quad(buffer.getBuffer(BURST_TYPE), poseStack.last(), 255, 255, 255,
                    Mth.clamp((int) (255.0F * fade), 0, 255));
            poseStack.popPose();
        }
        // Вторая пульсация-мерцание через 0.6-2 секунды после взрыва.
        if (f >= 12.0F && f <= 40.0F) {
            float g = (f - 12.0F) / 28.0F;
            float fade = Math.max(0.0F, 1.0F - g);
            float size = 6.5F * (1.0F + 0.5F * g);
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(75.0F + g * 30.0F));
            poseStack.scale(size, size, 1.0F);
            quad(buffer.getBuffer(BURST_TYPE), poseStack.last(), 255, 200, 160,
                    Mth.clamp((int) (255.0F * (float) Math.pow(fade, 1.4)), 0, 255));
            poseStack.popPose();
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private void renderRocket(EntitySignalFlare entity, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffer) {
        float flicker = 0.93F + 0.07F * Mth.sin((entity.tickCount + partialTicks) * 1.9F);
        poseStack.pushPose();
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        // Светящийся след под ракетой (сверху яркий, к низу прозрачный).
        poseStack.pushPose();
        poseStack.translate(0.0, -5.2, 0.0);
        poseStack.scale(2.2F * flicker, 11.4F, 1.0F);
        quad(buffer.getBuffer(TRAIL_TYPE), poseStack.last(), 255, 255, 255, 255);
        poseStack.popPose();
        // Сама ракета.
        poseStack.pushPose();
        poseStack.translate(0.0, 0.55, 0.0);
        poseStack.scale(2.0F * flicker, 3.8F * flicker, 1.0F);
        quad(buffer.getBuffer(ROCKET_TYPE), poseStack.last(), 255, 255, 255, 255);
        poseStack.popPose();
        poseStack.popPose();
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
                .setNormal(pose, 0.0F, 0.0F, 1.0F);
    }
}
