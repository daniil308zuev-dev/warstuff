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
import warstuff.item.BunkerLocatorItem;
import warstuff.item.FieldRadioItem;
import warstuff.item.ThrowHelper;
import warstuff.item.wKnifeItem;
import warstuff.item.wMolotov;
import warstuff.item.wThrowable;
import warstuff.item.wMedKit;
import warstuff.item.wMineItem;
import warstuff.item.wFood;
import warstuff.item.wWaterCanteen;
import warstuff.registry.WItems;

/** От первого лица кисть со скином игрока и предмет движутся вместе. */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class EquipmentInHand {
    private EquipmentInHand() {}

    @SubscribeEvent
    public static void render(RenderHandEvent event) {
        var item = event.getItemStack().getItem();
        boolean flare = item instanceof wFlareGunItem;
        boolean knife = item instanceof wKnifeItem;
        boolean throwable = knife || item instanceof wMolotov || item instanceof wThrowable;
        boolean locator = item instanceof BunkerLocatorItem;
        boolean radio = item instanceof FieldRadioItem;
        if (!flare && !throwable && !radio && !locator && !(item instanceof wMineItem || item instanceof wFood
                || item instanceof wWaterCanteen
                || item instanceof wMedKit || item == WItems.WATER_CANTEEN_EMPTY.get())) {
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
        // These grips use the centre of the vanilla hand as their pivot.
        float handHeight = -.324F;
        float handX = .315F;
        float handZ = -.625F;
        stack.translate(side * (handX - .08F * swing), handHeight - .6F * event.getEquipProgress(),
                handZ - .1F * swing);
        stack.mulPose(Axis.XP.rotationDegrees(-24F * swing));
        if (knife) {
            stack.mulPose(Axis.ZP.rotationDegrees(side * 54F * swing));
        }
        if (player.isUsingItem() && player.getUsedItemHand() == event.getHand()
                && player.getUseItem().is(item)) {
            float ticks = player.getTicksUsingItem() + event.getPartialTick();
            if (throwable) {
                float t = Mth.clamp(ticks / ThrowHelper.TICKS, 0, 1);
                float draw = Mth.sin(t * Mth.PI);
                if (knife) {
                    stack.translate(side * -.08F * draw, .085F * draw, .035F * draw - .12F * t);
                } else {
                    stack.translate(side * -.045F * draw, .065F * draw, .04F * draw - .12F * t);
                }
                stack.mulPose(Axis.XP.rotationDegrees(24F * draw - 16F * t));
                stack.mulPose(Axis.ZP.rotationDegrees(side * (knife ? 18F : 12F) * draw));
            } else {
                float lift = Math.min(1, ticks / 6F);
                stack.translate(-side * .16F * lift, (.12F + .025F * Mth.sin(ticks * .92F)) * lift, .15F * lift);
                stack.mulPose(Axis.XP.rotationDegrees(24F * lift));
                stack.mulPose(Axis.ZP.rotationDegrees(side * 15F * lift));
            }
        }
        dispatcher.getItemInHandRenderer().renderItem(player, event.getItemStack(), context, !right, stack, buffers, light);

        if (radio) {
            RadioScreen.draw(stack, buffers, player, event.getItemStack(), context, !right);
        } else if (locator) {
            LocatorScreen.draw(stack, buffers, player, event.getItemStack(), context, !right);
        }
        if (!player.isInvisible()) {
            stack.mulPose(Axis.YP.rotationDegrees(side * 10F));
            stack.mulPose(Axis.XP.rotationDegrees(-74F));
            stack.scale(.90F, .90F, .90F);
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
