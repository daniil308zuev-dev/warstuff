package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import warstuff.WarStuff;
import warstuff.entity.EntityPlaneShadow;

/**
 * Рисует тень самолёта-сбросчика (3.1) как горизонтальный тёмный силуэт на фоне мягкой
 * облачной подложки. Две текстуры-маски: {@code textures/entity/plane_cloud.png} (белое
 * полупрозрачное облако, чуть выше и шире) и {@code textures/entity/plane_shadow.png}
 * (силуэт четырёхмоторного самолёта). Обе рисуются без отсечения сторон и с полной
 * яркостью, поэтому тень читается и днём, и в сумерках, и в суперфлэте, где облачный слой
 * далеко от земли.
 */
public class PlaneShadowRenderer extends EntityRenderer<EntityPlaneShadow> {
    private static final ResourceLocation SHADOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "textures/entity/plane_shadow.png");
    private static final ResourceLocation CLOUD_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "textures/entity/plane_cloud.png");
    /** Полуразмер тени самолёта в блоках (квад 20x20). */
    private static final float SHADOW_HALF_SIZE = 10.0F;
    /** Полуразмер облачной подложки в блоках (квад 28x28). */
    private static final float CLOUD_HALF_SIZE = 14.0F;

    public PlaneShadowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(EntityPlaneShadow entity) {
        return SHADOW_TEXTURE;
    }

    @Override
    public void render(EntityPlaneShadow entity, float entityYaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        float age = entity.age() + partialTicks;
        poseStack.pushPose();
        DistantEffectHelper.pullWithinFog(entity, partialTicks, poseStack);
        poseStack.translate(0.0, Mth.sin(age * 0.22F) * 0.25F, 0.0);
        PoseStack.Pose pose = poseStack.last();

        // Облачная подложка: чуть выше тени, чтобы снизу она читалась как облако под самолётом.
        VertexConsumer cloud = buffer.getBuffer(RenderType.entityTranslucent(CLOUD_TEXTURE));
        addQuad(cloud, pose, CLOUD_HALF_SIZE, 1.0F, 0.93F, 0.96F, 1.0F, 0.78F);

        // Тёмный силуэт самолёта.
        VertexConsumer shadow = buffer.getBuffer(RenderType.entityTranslucent(SHADOW_TEXTURE));
        addQuad(shadow, pose, SHADOW_HALF_SIZE, 0.0F, 0.10F, 0.11F, 0.13F, 0.88F);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    /** Горизонтальный квад, нос самолёта смотрит в +X (по направлению полёта), крылья - по Z. */
    private static void addQuad(VertexConsumer consumer, PoseStack.Pose pose, float halfSize, float y,
            float r, float g, float b, float a) {
        consumer.addVertex(pose, halfSize, y, -halfSize).setColor(r, g, b, a).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, -1.0F, 0.0F);
        consumer.addVertex(pose, halfSize, y, halfSize).setColor(r, g, b, a).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, -1.0F, 0.0F);
        consumer.addVertex(pose, -halfSize, y, halfSize).setColor(r, g, b, a).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, -1.0F, 0.0F);
        consumer.addVertex(pose, -halfSize, y, -halfSize).setColor(r, g, b, a).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, -1.0F, 0.0F);
    }
}
