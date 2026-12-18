package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import warstuff.entity.EntityThrownKnife;
import warstuff.entity.EntityMolotov;
import warstuff.entity.wFuseProjectile;

/** Вращение вокруг центра массы, независимо от положения камеры. */
public final class ThrownEquipmentRenderer<T extends ThrowableItemProjectile> extends EntityRenderer<T> {
    private final ItemRenderer items;

    public ThrownEquipmentRenderer(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemRenderer();
        this.shadowRadius = .09F;
    }

    @Override
    public void render(T projectile, float yaw, float partial, PoseStack stack, MultiBufferSource buffer, int light) {
        if (projectile.tickCount < 2 && projectile.distanceToSqr(entityRenderDispatcher.camera.getPosition()) < 1) return;
        stack.pushPose();
        Vec3 velocity = projectile.getDeltaMovement();
        float age = projectile.tickCount + partial;
        if (projectile instanceof EntityThrownKnife knife) {
            Vec3 axis = knife.isEmbedded() ? Vec3.atLowerCornerOf(knife.face().getOpposite().getNormal()) : velocity;
            stack.mulPose(Axis.YP.rotation((float) Math.atan2(-axis.z, axis.x)));
            stack.mulPose(Axis.ZP.rotation((float) Math.atan2(axis.y, axis.horizontalDistance())));
            if (!knife.isEmbedded()) {
                stack.mulPose(Axis.ZP.rotationDegrees(-age * 39));
            }
            stack.scale(.67F, .67F, .67F);
            stack.translate(knife.isEmbedded() ? -.57F : -.28F, 0, 0);
        } else {
            stack.translate(0, .145, 0);
            if (projectile instanceof wFuseProjectile fuse) {
                stack.mulPose(Axis.YP.rotation(fuse.heading()));
                stack.mulPose(Axis.ZP.rotation(fuse.roll(partial)));
            } else if (projectile instanceof EntityMolotov) {
                stack.mulPose(Axis.YP.rotation((float) Math.atan2(-velocity.z, velocity.x)));
                stack.mulPose(Axis.ZP.rotationDegrees(-age * 17));
            }
            stack.scale(.59F, .59F, .59F);
            stack.translate(0, -.125, 0);
        }
        items.renderStatic(projectile.getItem(), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                stack, buffer, projectile.level(), projectile.getId());
        stack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
