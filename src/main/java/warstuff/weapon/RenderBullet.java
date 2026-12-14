package warstuff.weapon;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Пуля в 1.7.10 рисовалась пустым {@code RenderBullet} — остаётся невидимой. */
public class RenderBullet extends EntityRenderer<EntityBullet> {
    private static final ResourceLocation UNUSED_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public RenderBullet(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(EntityBullet entity, float entityYaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
    }

    @Override
    public ResourceLocation getTextureLocation(EntityBullet entity) {
        return UNUSED_TEXTURE;
    }
}
