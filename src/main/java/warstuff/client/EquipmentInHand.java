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
import warstuff.item.ThrowHelper;
import warstuff.item.wKnifeItem;
import warstuff.item.wMolotov;
import warstuff.item.wThrowable;
import warstuff.item.wMedKit;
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
        if (!flare && !throwable && !locator && !(item instanceof wFood || item instanceof wWaterCanteen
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
        // For knives, the origin is the centre of the vanilla hand.
        float handHeight = knife ? -.324F : -.52F;
        float handX = knife ? .315F : .56F;
        float handZ = knife ? -.625F : -.72F;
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
                stack.translate(side * (knife ? -.08F : .032F) * draw, (knife ? .085F : .13F) * draw, (knife ? .035F : .08F) * draw - .12F * t);
                stack.mulPose(Axis.XP.rotationDegrees(24F * draw - 16F * t));
                stack.mulPose(Axis.ZP.rotationDegrees(side * (knife ? 18F : -10F) * draw));
            } else {
                float lift = Math.min(1, ticks / 6F);
                stack.translate(-side * .33F * lift, (.21F + .025F * Mth.sin(ticks * .92F)) * lift, .26F * lift);
                stack.mulPose(Axis.XP.rotationDegrees(32F * lift));
                stack.mulPose(Axis.ZP.rotationDegrees(side * 28F * lift));
            }
        }
        dispatcher.getItemInHandRenderer().renderItem(player, event.getItemStack(), context, !right, stack, buffers, light);

        if (locator) {
            LocatorScreen.draw(stack, buffers, player, event.getItemStack(), context, !right);
        }
        if (!player.isInvisible()) {
            if (flare) {
                stack.translate(-side * .067F, .171F, .054F);
            } else if (!knife) {
                stack.translate(-side * .09125F, .17F, .018F);
            }
            stack.mulPose(Axis.YP.rotationDegrees(side * (knife ? 10F : 25F)));
            stack.mulPose(Axis.XP.rotationDegrees(knife ? -74F : -60F));
            float scale = knife ? .90F : .68F;
            stack.scale(scale, scale, scale);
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
