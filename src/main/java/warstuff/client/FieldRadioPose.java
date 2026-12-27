package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import warstuff.WarStuff;
import warstuff.item.FieldRadioItem;

@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class FieldRadioPose {
    public static final EnumProxy<HumanoidModel.ArmPose> POSE = new EnumProxy<>(
            HumanoidModel.ArmPose.class, false, (IArmPoseTransformer) FieldRadioPose::hold);

    private FieldRadioPose() {}

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new ScreenLayer(renderer));
            }
        }
    }

    /** Стекло использует ту же привязку к кисти, что и ванильный ItemInHandLayer. */
    private static final class ScreenLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        ScreenLayer(PlayerRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                float walk, float speed, float partial, float age, float yaw, float pitch) {
            var main = player.getMainArm();
            screen(pose, buffers, player, player.getMainHandItem(), main);
            screen(pose, buffers, player, player.getOffhandItem(), main.getOpposite());
        }

        private void screen(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player,
                ItemStack item, HumanoidArm arm) {
            if (!(item.getItem() instanceof FieldRadioItem)) return;
            boolean left = arm == HumanoidArm.LEFT;
            pose.pushPose();
            getParentModel().translateToHand(arm, pose);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate((left ? -1 : 1) / 16F, .125F, -.625F);
            RadioScreen.draw(pose, buffers, player, item,
                    left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left);
            pose.popPose();
        }
    }

    @SubscribeEvent
    public static void pose(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        var model = event.getRenderer().getModel();
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        if ((right ? player.getMainHandItem() : player.getOffhandItem()).getItem() instanceof FieldRadioItem) {
            model.rightArmPose = POSE.getValue();
        }
        if ((right ? player.getOffhandItem() : player.getMainHandItem()).getItem() instanceof FieldRadioItem) {
            model.leftArmPose = POSE.getValue();
        }
    }

    private static void hold(HumanoidModel<?> model, LivingEntity player, HumanoidArm arm) {
        var hand = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        hand.xRot = -1.05F + hand.xRot * .16F - (player.isCrouching() ? .35F : 0F);
        hand.yRot = arm == HumanoidArm.RIGHT ? .16F : -.16F;
    }
}
