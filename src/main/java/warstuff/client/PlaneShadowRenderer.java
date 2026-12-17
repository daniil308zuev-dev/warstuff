package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import warstuff.WarStuff;
import warstuff.entity.EntityPlaneShadow;

/**
 * Рисует тень самолёта-сбросчика (3.1) как горизонтальный тёмный силуэт на высоте
 * облаков. Текстура-маска {@code textures/entity/plane_shadow.png} белая с мягкой альфой,
 * цвет затемняется до сине-серого; рендер без отсечения сторон, с полной яркостью, чтобы
 * силуэт читался и днём, и в сумерках.
 */
public class PlaneShadowRenderer extends EntityRenderer<EntityPlaneShadow> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "textures/entity/plane_shadow.png");
    private static final float HALF_SIZE = 9.0F;

    public PlaneShadowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(EntityPlaneShadow entity) {
        return TEXTURE;
    }

    @Override
    public void render(EntityPlaneShadow entity, float entityYaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        float age = entity.age() + partialTicks;
        poseStack.pushPose();
        poseStack.translate(0.0, Mth.sin(age * 0.22F) * 0.25F, 0.0);
        PoseStack.Pose pose = poseStack.last();
        var consumer = buffer.getBuffer(RenderType.entityTranslucent(TEXTURE));
        float r = 0.10F;
        float g = 0.11F;
        float b = 0.13F;
        float a = 0.82F;
        // Нос самолёта смотрит в +X (по направлению полёта), крылья - по Z.
        addVertex(consumer, pose, HALF_SIZE, 0.0F, -HALF_SIZE, 0.0F, 0.0F, r, g, b, a);
        addVertex(consumer, pose, HALF_SIZE, 0.0F, HALF_SIZE, 1.0F, 0.0F, r, g, b, a);
        addVertex(consumer, pose, -HALF_SIZE, 0.0F, HALF_SIZE, 1.0F, 1.0F, r, g, b, a);
        addVertex(consumer, pose, -HALF_SIZE, 0.0F, -HALF_SIZE, 0.0F, 1.0F, r, g, b, a);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static void addVertex(com.mojang.blaze3d.vertex.VertexConsumer consumer, PoseStack.Pose pose,
            float x, float y, float z, float u, float v, float r, float g, float b, float a) {
        consumer.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, -1.0F, 0.0F);
    }
}
