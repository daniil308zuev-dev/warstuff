package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import warstuff.WarStuff;
import warstuff.item.wFlareGunItem;

/** От первого лица кисть со скином игрока и ракетница движутся вместе. */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class FlareGunInHand {
    private FlareGunInHand() {}

    @SubscribeEvent
    public static void render(RenderHandEvent event) {
        if (!(event.getItemStack().getItem() instanceof wFlareGunItem)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        var dispatcher = mc.getEntityRenderDispatcher();
        if (player == null || player.isScoping() || !(dispatcher.getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }

        boolean right = (event.getHand() == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
        int side = right ? 1 : -1;
        var context = right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        PoseStack stack = event.getPoseStack();
        event.setCanceled(true);
        stack.pushPose();
        float swing = Mth.sin(Mth.sqrt(event.getSwingProgress()) * Mth.PI);
        stack.translate(side * (.56F - .08F * swing), -.52F - .6F * event.getEquipProgress(), -.72F - .1F * swing);
        stack.mulPose(Axis.XP.rotationDegrees(-24F * swing));
        dispatcher.getItemInHandRenderer().renderItem(player, event.getItemStack(), context, !right, stack, buffers, light);

        if (!player.isInvisible()) {
            // Центр рукояти после firstperson_* в wflaregun.json, в координатах предмета.
            stack.translate(-side * .067F, .195F, .03F);
            // Сместить запястье чуть ниже спусковой скобы и к игроку.
            stack.translate(0, -.024F, .024F);
            stack.mulPose(Axis.YP.rotationDegrees(side * 25F));
            stack.mulPose(Axis.XP.rotationDegrees(-60F));
            stack.scale(.68F, .68F, .68F);
            float offset = player.getSkin().model() == PlayerSkin.Model.SLIM ? 5.5F : 6F;
            stack.translate(side * offset / 16F, -10F / 16F, 0);
            if (right) {
                renderer.renderRightHand(stack, buffers, light, player);
            } else {
                renderer.renderLeftHand(stack, buffers, light, player);
            }
        }
        stack.popPose();
    }
}
