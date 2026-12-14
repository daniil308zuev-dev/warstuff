package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * Невидимый рендерер снарядов мода.
 *
 * <p>В 1.7.10 у пули был пустой {@code RenderBullet} (то есть пуля не рисовалась), а бомба,
 * динамит и граната вообще не регистрировали рендерер. В 1.21.1 отсутствие рендерера — это не
 * «невидимость», а {@link NullPointerException} в {@code EntityRenderDispatcher.shouldRender},
 * поэтому общий пустой рендерер регистрируется для всех четырёх типов: поведение (снаряды
 * не видны) сохраняется, краша нет.</p>
 */
public class RenderInvisible<T extends Entity> extends EntityRenderer<T> {
    /** Никогда не запрашивается: {@link #render} пуст. */
    private static final ResourceLocation UNUSED_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public RenderInvisible(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return UNUSED_TEXTURE;
    }
}
