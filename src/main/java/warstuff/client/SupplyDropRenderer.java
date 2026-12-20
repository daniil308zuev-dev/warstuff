package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.block.wSupplyCrateBlock;
import warstuff.entity.EntitySupplyDrop;
import warstuff.registry.WBlocks;

/**
 * Рендер ящика сброса припасов (3.1, 3.3): настоящий военный ящик (блок {@code wsupplycrate})
 * с большим куполом парашюта ({@code wparachute}) на стропах. Вся связка плавно покачивается,
 * покачивается вверх-вниз и поворачивается вокруг вертикали, как груз под парашютом; купол
 * отмасштабирован в 5 блоков в ширину и ~1 блока в высоту (заметно шире ящика) и поднят над
 * ним на стропах, чтобы сброс было видно с земли на высоте 100+ блоков.
 */
public class SupplyDropRenderer extends EntityRenderer<EntitySupplyDrop> {
    private static final ResourceLocation DUMMY_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/chest/normal.png");
    private static final RenderType ROPE_TYPE = RenderType.entityCutoutNoCull(
            ResourceLocation.fromNamespaceAndPath("warstuff", "textures/block/wparachute_rope.png"));
    private static final float CANOPY_WIDTH = 5.0F;
    private static final float CANOPY_HEIGHT = 2.6F;
    // Нижняя грань модели wparachute находится на 10/16 высоты блока.
    private static final float ATTACH_Y = 1.0F + CANOPY_HEIGHT * 10.0F / 16.0F;
    private final BlockRenderDispatcher blockRenderer;

    public SupplyDropRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    public ResourceLocation getTextureLocation(EntitySupplyDrop entity) {
        return DUMMY_TEXTURE;
    }

    @Override
    public void render(EntitySupplyDrop entity, float entityYaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        float age = entity.age() + partialTicks;
        int light = this.getPackedLightCoords(entity, partialTicks);
        float yawSway = Mth.sin(age * 0.085F) * 8.0F;
        float tilt = Mth.cos(age * 0.07F) * 3.5F;
        float bob = Mth.sin(age * 0.11F) * 0.08F;

        poseStack.pushPose();
        DistantEffectHelper.pullWithinFog(entity, partialTicks, poseStack);
        poseStack.translate(0.0F, bob, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(yawSway));
        poseStack.mulPose(Axis.ZP.rotationDegrees(tilt));

        BlockState crateState = WBlocks.WSUPPLYCRATE.get().defaultBlockState()
                .setValue(wSupplyCrateBlock.FACING, Direction.NORTH);
        poseStack.pushPose();
        poseStack.translate(-0.5, 0.0, -0.5);
        SupplyCrateRenderer.renderPart(this.blockRenderer, SupplyCrateRenderer.CLOSED_MODEL, crateState,
                poseStack, buffer, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        renderRopes(poseStack.last(), buffer.getBuffer(ROPE_TYPE), light);

        BlockState canopyState = WBlocks.WPARACHUTE.get().defaultBlockState();
        poseStack.pushPose();
        poseStack.translate(-CANOPY_WIDTH / 2, 1.0, -CANOPY_WIDTH / 2);
        poseStack.scale(CANOPY_WIDTH, CANOPY_HEIGHT, CANOPY_WIDTH);
        this.blockRenderer.renderSingleBlock(canopyState, poseStack, buffer, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static void renderRopes(PoseStack.Pose pose, VertexConsumer consumer, int light) {
        // Центральная стропа и по три точки на каждой стороне без повторения углов.
        rope(consumer, pose, light, 0, 0);
        for (int i = 0; i < 3; i++) {
            float t = -1.0F + (2.0F * i) / 3.0F;
            rope(consumer, pose, light, t, -1);
            rope(consumer, pose, light, 1, t);
            rope(consumer, pose, light, -t, 1);
            rope(consumer, pose, light, -1, -t);
        }
    }

    private static void rope(VertexConsumer consumer, PoseStack.Pose pose, int light, float x, float z) {
        // Две пересекающиеся полосы дают толщину при взгляде с любой стороны.
        strip(consumer, pose, light, x, z, 0.022F, 0);
        strip(consumer, pose, light, x, z, 0, 0.022F);
    }

    private static void strip(VertexConsumer consumer, PoseStack.Pose pose, int light,
            float x, float z, float dx, float dz) {
        float bottomX = x * 0.42F;
        float bottomZ = z * 0.42F;
        float topX = x * 2.25F;
        float topZ = z * 2.25F;
        vertex(consumer, pose, light, bottomX - dx, 1, bottomZ - dz, 0, 1);
        vertex(consumer, pose, light, bottomX + dx, 1, bottomZ + dz, 1, 1);
        vertex(consumer, pose, light, topX + dx, ATTACH_Y, topZ + dz, 1, 0);
        vertex(consumer, pose, light, topX - dx, ATTACH_Y, topZ - dz, 0, 0);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, int light,
            float x, float y, float z, float u, float v) {
        consumer.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
