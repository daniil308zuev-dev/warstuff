package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import warstuff.WarStuff;
import warstuff.item.BackpackItem;
import warstuff.item.wFlareGunItem;
import warstuff.item.BunkerLocatorItem;
import warstuff.item.FieldRadioItem;
import warstuff.item.KeycardItem;
import warstuff.item.MilitaryPaper;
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

    // Same origin and swing as the empty vanilla hand, in view space.
    private static void handPose(PoseStack pose, int side, float progress, float equip) {
        float root = Mth.sqrt(progress);
        float swing = Mth.sin(root * Mth.PI);
        pose.translate(side * (.64F - .3F * swing),
                .4F * Mth.sin(Mth.TWO_PI * root) - .6F * (1F + equip),
                -.72F - .4F * Mth.sin(Mth.PI * progress));
        pose.mulPose(Axis.YP.rotationDegrees(side * (45F + 70F * swing)));
        pose.mulPose(Axis.ZP.rotationDegrees(-side * 20F * Mth.sin(Mth.PI * progress * progress)));
        // Remove the rest rotation here so the model has view-aligned axes. arm() restores it.
        pose.mulPose(Axis.YP.rotationDegrees(-side * 45F));
    }

    // The beam and held lens use the same local origin, including swing and handedness.
    static void grip(PoseStack pose, int side, float swing, float equip, boolean flashlight) {
        pose.translate(side * ((flashlight ? .422F : .315F) - .08F * swing), (flashlight ? -.232F : -.324F) - .6F * equip,
                (flashlight ? -.70F : -.625F) - .1F * swing);
        pose.mulPose(Axis.XP.rotationDegrees(-24F * swing));
    }

    private static void arm(RenderHandEvent event, PlayerRenderer renderer, LocalPlayer player, int side,
                            boolean forwardGrip) {
        if (player.isInvisible()) return;
        PoseStack pose = event.getPoseStack();
        if (forwardGrip) {
            pose.mulPose(Axis.YP.rotationDegrees(side * 10F));
            pose.mulPose(Axis.XP.rotationDegrees(-74F));
            pose.scale(.90F, .90F, .90F);
            float offset = player.getSkin().model() == PlayerSkin.Model.SLIM ? 5.5F : 6F;
            pose.translate(side * offset / 16F, -10F / 16F, 0);
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(side * 45F));
            pose.translate(-side, 3.6F, 3.5F);
            pose.mulPose(Axis.ZP.rotationDegrees(side * 120F));
            pose.mulPose(Axis.XP.rotationDegrees(200F));
            pose.mulPose(Axis.YP.rotationDegrees(-side * 135F));
            pose.translate(side * 5.6F, 0, 0);
        }
        if (side > 0) renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        else renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
    }

    // Offsets relative to the selected grip, independent of the arm and sleeve.
    private static ItemDisplayContext place(PoseStack pose, Item item, int side, boolean forwardGrip) {
        var context = side > 0 ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        if (forwardGrip) {
            if (item == WItems.METAL_DETECTOR.get()) {
                pose.translate(-side * .082F, .155F, .025F);
            } else if (item == WItems.ENTRENCHING_TOOL.get()) {
                pose.translate(-side * .055F, .115F, -.065F);
            } else if (item instanceof FieldRadioItem) {
                pose.translate(-side * .083F, .087F, .063F);
                pose.mulPose(Axis.ZP.rotationDegrees(side > 0 ? -2F : 5F));
            }
        } else if (item instanceof KeycardItem) {
            pose.translate(-side * .18F, .41F, -.09F);
        } else if (item == WItems.LOGBOOK.get()) {
            pose.translate(-side * .085F, .235F, -.085F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 10F));
        } else if (item == WItems.DOG_TAG.get()) {
            pose.translate(-side * .085F, .245F, -.080F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 8F));
        } else if (item == WItems.POWER_FUSE.get()) {
            pose.translate(-side * .082F, .250F, -.082F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 12F));
        } else if (item == WItems.FUEL_CANISTER.get()) {
            pose.translate(-side * .078F, .215F, -.090F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 14F));
        } else if (item == WItems.GAS_ANALYZER.get()) {
            pose.translate(-side * .082F, .218F, -.085F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 12F));
        } else if (item == WItems.GAS_FILTER.get()) {
            pose.translate(-side * .084F, .248F, -.082F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 10F));
        } else if (item == WItems.ANTIDOTE.get()) {
            pose.translate(-side * .080F, .245F, -.082F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 10F));
        } else if (item == WItems.CAMO_NET_SMALL.get() || item == WItems.CAMO_NET_MEDIUM.get()
                || item == WItems.CAMO_NET_LARGE.get()) {
            pose.translate(-side * .085F, .235F, -.085F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 12F));
        } else if (item instanceof BunkerLocatorItem) {
            pose.translate(-side * .105F, .228F, -.09F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 10F));
            pose.scale(1.2F, 1.2F, 1.2F);
        } else if (item instanceof wMineItem) {
            pose.translate(-side * .09F, .271F, -.085F);
        } else if (item instanceof wMedKit || item instanceof wFood || item instanceof wWaterCanteen
                || item == WItems.WATER_CANTEEN_EMPTY.get() || item instanceof wThrowable || item instanceof wMolotov) {
            float height = item instanceof wMedKit ? .205F : .242F;
            pose.translate(-side * .076F, height, -.085F);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 12F));
        } else {
            // Models without a custom grip use their centered block or sprite geometry.
            boolean block = item instanceof BlockItem;
            boolean paper = item instanceof MilitaryPaper;
            float height = block ? .46F : paper ? .43F : .379F;
            pose.translate(-side * .17F, height, -.11F);
            pose.mulPose(Axis.XP.rotationDegrees(block ? 12F : -16F));
            pose.mulPose(Axis.YP.rotationDegrees(-side * (block ? 8F : 24F)));
            if (!block) pose.mulPose(Axis.ZP.rotationDegrees(side * 9F));
            float size = block ? .245F : paper ? .36F : .32F;
            pose.scale(size, size, size);
            return ItemDisplayContext.NONE;
        }
        return context;
    }

    @SubscribeEvent
    public static void render(RenderHandEvent event) {
        if (event.getItemStack().isEmpty()) return;
        var item = event.getItemStack().getItem();
        if (!WarStuff.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())
                || item == WItems.RECON_MAP.get() || item == WItems.BINOCULARS.get()) return;
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        var dispatcher = mc.getEntityRenderDispatcher();
        if (player == null || player.isScoping() || !(dispatcher.getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }

        boolean right = (event.getHand() == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
        int side = right ? 1 : -1;
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        PoseStack stack = event.getPoseStack();
        event.setCanceled(true);
        stack.pushPose();
        boolean knife = item instanceof wKnifeItem;
        boolean flashlight = item == WItems.FLASHLIGHT.get();
        boolean pack = item instanceof BackpackItem;
        boolean forwardGrip = knife || flashlight || pack || item instanceof wFlareGunItem
                || item instanceof FieldRadioItem || item == WItems.METAL_DETECTOR.get()
                || item == WItems.ENTRENCHING_TOOL.get();
        if (forwardGrip) {
            float swing = Mth.sin(Mth.sqrt(event.getSwingProgress()) * Mth.PI);
            if (item instanceof FieldRadioItem) {
                // Отдаляем приёмник вместе с рукой и экраном, сохраняя угол хвата.
                stack.translate(side * .128F, -.10F, -.15F);
            } else if (item == WItems.METAL_DETECTOR.get()) {
                // Keep the grip low and close to the body in both hands.
                stack.translate(0F, -.044F, .022F);
            } else if (item == WItems.ENTRENCHING_TOOL.get()) {
                stack.translate(side * .045F, -.025F, -.035F);
            } else if (pack) {
                // Кисть держит верхнюю ручку. Корпус висит ниже и в стороне от прицела.
                stack.translate(side * .625F, .126F, -.62F);
            }
            grip(stack, side, swing, event.getEquipProgress(), flashlight);
            if (pack) stack.mulPose(Axis.XP.rotationDegrees(9F));
            if (knife) stack.mulPose(Axis.ZP.rotationDegrees(side * 54F * swing));
        } else {
            handPose(stack, side, event.getSwingProgress(), event.getEquipProgress());
        }
        boolean throwable = knife || item instanceof wMolotov || item instanceof wThrowable;
        if (player.isUsingItem() && player.getUsedItemHand() == event.getHand()
                && player.getUseItem().is(item)) {
            float ticks = player.getTicksUsingItem() + event.getPartialTick();
            if (item == WItems.METAL_DETECTOR.get()) {
                float lift = Math.min(1F, ticks / 5F);
                stack.translate(-side * .014F * lift, .020F * lift, -.036F * lift);
                stack.mulPose(Axis.XP.rotationDegrees(-4F * lift));
            } else if (throwable) {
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
        // Move the item and its live display together without moving the player's arm.
        stack.pushPose();
        var context = place(stack, item, side, forwardGrip);
        dispatcher.getItemInHandRenderer().renderItem(player, event.getItemStack(), context, !right, stack, buffers, light);

        if (item instanceof FieldRadioItem) {
            RadioScreen.draw(stack, buffers, player, event.getItemStack(), context, !right);
        } else if (item instanceof BunkerLocatorItem) {
            LocatorScreen.draw(stack, buffers, player, event.getItemStack(), context, !right);
        }
        stack.popPose();
        if (pack) stack.mulPose(Axis.YP.rotationDegrees(side * 27F));
        arm(event, renderer, player, side, forwardGrip);
        stack.popPose();
    }
}
