package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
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
        poseStack.translate(0.0F, bob, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(yawSway));
        poseStack.mulPose(Axis.ZP.rotationDegrees(tilt));

        BlockState crateState = WBlocks.WSUPPLYCRATE.get().defaultBlockState()
                .setValue(wSupplyCrateBlock.FACING, Direction.NORTH);
        poseStack.pushPose();
        poseStack.translate(-0.5, 0.0, -0.5);
        this.blockRenderer.renderSingleBlock(crateState, poseStack, buffer, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        BlockState canopyState = WBlocks.WPARACHUTE.get().defaultBlockState();
        poseStack.pushPose();
        poseStack.translate(-0.5, 1.0, -0.5);
        poseStack.scale(5.0F, 2.6F, 5.0F);
        this.blockRenderer.renderSingleBlock(canopyState, poseStack, buffer, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }
}
