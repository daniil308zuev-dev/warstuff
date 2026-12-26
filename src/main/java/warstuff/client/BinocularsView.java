package warstuff.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import warstuff.WarStuff;
import warstuff.item.BinocularsItem;
import warstuff.registry.WSounds;

/** Оптика меняет проекцию мира, не затрагивая FOV рук и настройки игрока. */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class BinocularsView {
    private static final ResourceLocation MASK = ResourceLocation.fromNamespaceAndPath(
            WarStuff.MOD_ID, "textures/gui/binoculars.png");
    private static final Set<ResourceLocation> HIDDEN = Set.of(VanillaGuiLayers.HOTBAR,
            VanillaGuiLayers.EXPERIENCE_BAR, VanillaGuiLayers.EXPERIENCE_LEVEL, VanillaGuiLayers.SELECTED_ITEM_NAME,
            VanillaGuiLayers.ARMOR_LEVEL, VanillaGuiLayers.PLAYER_HEALTH, VanillaGuiLayers.FOOD_LEVEL);
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final int GOLD = 0xffffbf57;
    private static final int WHITE = 0xffe5efe0;
    private static int step = 2;
    private static float lift, previousLift;
    private static int range = -1;

    private BinocularsView() {}

    private static boolean observing(Minecraft mc) {
        return mc.player != null && mc.player.isAlive() && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson()
                && mc.player.getUseItem().getItem() instanceof BinocularsItem;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
            previousLift = lift = 0;
            return;
        }
        previousLift = lift;
        boolean active = observing(mc);
        lift = Mth.clamp(lift + (active ? .16F : -.22F), 0F, 1F);
        if (active && lift > .6F) {
            range = distance(mc.player);
        }
    }

    // Ограничиваем отрезок ближайшим блоком до проверки сущностей за ним.
    private static int distance(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        HitResult block = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(256)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, player));
        Vec3 end = block.getLocation();
        var hit = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1),
                entity -> entity.isPickable() && !entity.isSpectator() && !entity.isInvisibleTo(player),
                eye.distanceToSqr(end));
        if (hit == null && block.getType() == HitResult.Type.MISS) {
            return -1;
        }
        return (int) Math.round(eye.distanceTo(hit == null ? end : hit.getLocation()));
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!observing(mc) || mc.screen != null) return;
        event.setCanceled(true);
        double dy = event.getScrollDeltaY();
        if (dy == 0) return;
        int next = BinocularsItem.clampZoom(step + (int) Math.copySign(Math.max(1, Math.round(Math.abs(dy))), dy));
        if (next != step) {
            step = next;
            mc.player.playSound(WSounds.BINOCULARS_ZOOM.get(), .64F, .82F + step * .06F);
        }
    }

    private static float progress(float partial) {
        return Mth.lerp(partial, previousLift, lift);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov() && observing(Minecraft.getInstance())) {
            float amount = Mth.clamp((progress((float) event.getPartialTick()) - .67F) * 3.1F, 0F, 1F);
            double zoom = Mth.lerp(amount, 1, BinocularsItem.zoomMultiplier(step));
            event.setFOV(BinocularsItem.fovForZoom(zoom, event.getFOV()));
        }
    }

    @SubscribeEvent
    public static void turn(CalculatePlayerTurnEvent event) {
        if (observing(Minecraft.getInstance())) {
            // MouseHandler применяет кубическую кривую к чувствительности.
            double scaled = (event.getMouseSensitivity() * .6 + .2) / Math.cbrt(BinocularsItem.zoomMultiplier(step));
            event.setMouseSensitivity((scaled - .2) / .6);
        }
    }

    @SubscribeEvent
    public static void pose(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        if (player.getUseItem().getItem() instanceof BinocularsItem) {
            var model = event.getRenderer().getModel();
            boolean right = (player.getUsedItemHand() == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
            if (right) model.rightArmPose = BinocularsPose.POSE.getValue();
            else model.leftArmPose = BinocularsPose.POSE.getValue();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hands(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player.isScoping()) return;
        boolean active = observing(mc);
        if (active && player.getUsedItemHand() != event.getHand()) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getItemStack().getItem() instanceof BinocularsItem)) {
            if (event.getItemStack().isEmpty() && player.getOffhandItem().getItem() instanceof BinocularsItem) {
                event.setCanceled(true);
            }
            return;
        }
        var dispatcher = mc.getEntityRenderDispatcher();
        if (!(dispatcher.getRenderer(player) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);
        float t = progress(event.getPartialTick());
        if (active && t >= .76F) return;
        float up = (float) Mth.smoothstep(Math.min(t / .76F, 1F));
        boolean main = event.getHand() == InteractionHand.MAIN_HAND;
        boolean right = main == (player.getMainArm() == HumanoidArm.RIGHT);
        boolean both = active || player.getItemInHand(main ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND).isEmpty();
        float side = right ? 1 : -1;
        PoseStack stack = event.getPoseStack();
        stack.pushPose();
        float swing = Mth.sin(Mth.sqrt(event.getSwingProgress()) * Mth.PI);
        stack.translate(both ? 0F : side * .345F * (1 - up), (both ? -.213F : -.171F) + .207F * up
                - .54F * event.getEquipProgress() + swing * .05F, -.845F + .49F * up - .09F * swing);
        stack.mulPose(Axis.XP.rotationDegrees(10 * (1 - up) - swing * 18));
        if (!both) stack.scale(.88F, .88F, .88F);
        var context = right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        dispatcher.getItemInHandRenderer().renderItem(player, event.getItemStack(), context, !right, stack,
                event.getMultiBufferSource(), event.getPackedLight());
        if (!player.isInvisible()) {
            if (both || right) arm(event, renderer, player, 1);
            if (both || !right) arm(event, renderer, player, -1);
        }
        stack.popPose();
    }

    private static void arm(RenderHandEvent event, PlayerRenderer renderer, LocalPlayer player, int side) {
        var stack = event.getPoseStack();
        stack.pushPose();
        stack.translate(.295F * side, -.047F, -.067F);
        stack.mulPose(Axis.YP.rotationDegrees(side * 19));
        stack.mulPose(Axis.XP.rotationDegrees(-77));
        stack.scale(.86F, .86F, .86F);
        float offset = player.getSkin().model() == PlayerSkin.Model.SLIM ? 5.5F : 6F;
        stack.translate(side * offset / 16, -10F / 16, 0);
        if (side == 1) renderer.renderRightHand(stack, event.getMultiBufferSource(), event.getPackedLight(), player);
        else renderer.renderLeftHand(stack, event.getMultiBufferSource(), event.getPackedLight(), player);
        stack.popPose();
    }

    @SubscribeEvent
    public static void layer(RenderGuiLayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!observing(mc) || progress(event.getPartialTick().getGameTimeDeltaPartialTick(false)) < .76F) return;
        if (HIDDEN.contains(event.getName())) event.setCanceled(true);
        if (!VanillaGuiLayers.CROSSHAIR.equals(event.getName())) return;
        event.setCanceled(true);
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        int height = Math.min(h, (int) (w / 1.47F)), width = Math.round(1.6F * height);
        int x = (w - width) / 2, y = (h - height) / 2;
        if (x > 0) {
            g.fill(0, 0, x, h, 0xff060807);
            g.fill(x + width, 0, w, h, 0xff060807);
        }
        if (y > 0) {
            g.fill(0, 0, w, y, 0xff060807);
            g.fill(0, y + height, w, h, 0xff060807);
        }
        RenderSystem.enableBlend();
        g.blit(MASK, x, y, width, height, 0F, 0F, 1600, 1000, 1600, 1000);
        RenderSystem.disableBlend();
        // Все шкалы привязаны к размеру линз, независимо от масштаба GUI.
        g.pose().pushPose();
        g.pose().translate(w / 2F, h / 2F, 0);
        float scale = height / 400F;
        g.pose().scale(scale, scale, 1);
        drawScale(g, BinocularsItem.headingFromYaw(mc.gameRenderer.getMainCamera().getYRot()));
        g.pose().popPose();
    }

    private static void drawScale(GuiGraphics g, int heading) {
        var font = Minecraft.getInstance().font;
        for (int degree = heading - 55; degree <= heading + 55; degree++) {
            if (degree % 5 != 0) continue;
            int x = (degree - heading) * 3;
            boolean major = degree % 15 == 0;
            int azimuth = Math.floorMod(degree, 360);
            g.fill(x, -177, x + 1, major ? -169 : -173, 0xb3040b0a);
            g.fill(x, -178, x + 1, major ? -171 : -175, WHITE);
            if (major) {
                boolean cardinal = azimuth % 45 == 0;
                String label = cardinal ? POINTS[azimuth / 45] : Integer.toString(azimuth);
                g.drawCenteredString(font, label, x, -190, cardinal ? GOLD : WHITE);
            }
        }
        g.fill(-1, -178, 1, -167, GOLD);
        g.drawCenteredString(font, Integer.toString(heading) + "°", 0, -163, GOLD);
        g.drawString(font, BinocularsItem.zoomMultiplier(step) + "×", -61, 172, WHITE);
        for (int i = 0; i < BinocularsItem.MAX_ZOOM_STEP; i++) {
            int x = -41 + i * 6;
            g.fill(x, 172, x + 4, 180, i < step ? GOLD : 0xff40504c);
        }
        g.fill(5, 171, 6, 181, 0xff63736e);
        g.drawString(font, Component.translatable("gui.warstuff.binoculars.range",
                range < 0 ? "---" : Integer.toString(range)), 18, 172, WHITE);
    }
}
