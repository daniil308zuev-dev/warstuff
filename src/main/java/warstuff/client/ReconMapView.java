package warstuff.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import warstuff.WarStuff;
import warstuff.item.BinocularsItem;
import warstuff.item.ReconMapItem;
import warstuff.item.ReconNotes;
import warstuff.item.ReconNotes.Kind;
import warstuff.network.ReconPayload;
import warstuff.network.SurveyPayload;
import warstuff.registry.WItems;

@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class ReconMapView {
    private static final KeyMapping SIGHT = new KeyMapping("key.warstuff.sight", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.warstuff");
    private static final ResourceLocation SIGNS = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "textures/gui/recon_signs.png");
    private static SurveyPayload last;
    private static final int BRIGHT = LightTexture.FULL_BRIGHT;

    private ReconMapView() {}

    public static void receive(SurveyPayload payload) {
        last = payload;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        last = null;
        ReconPaper.reset();
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(SIGHT);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (SIGHT.consumeClick()) {
            if (mc.player != null && mc.screen == null && mc.player.getUseItem().getItem() instanceof BinocularsItem) {
                send(ReconNotes.ACTION_SIGHT, 0, 0);
            }
        }
    }

    private static void send(int action, int x, int z) {
        PacketDistributor.sendToServer(new ReconPayload(action, x, z));
    }

    @SubscribeEvent
    public static void open(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide() && event.getLevel().dimension() == Level.OVERWORLD
                && event.getItemStack().is(WItems.RECON_MAP.get()) && event.getEntity() == Minecraft.getInstance().player) {
            Minecraft.getInstance().setScreen(new Desk(event.getHand()));
        }
    }

    private static ReconPaper sheet(LocalPlayer player, ItemStack stack, int zoom) {
        var survey = last != null && last.id().equals(ReconMapItem.id(stack)) ? last : null;
        return ReconPaper.get(player.getBlockX(), player.getBlockZ(), zoom, survey, ReconNotes.bearing(stack));
    }

    @SubscribeEvent
    public static void crosshair(RenderGuiLayerEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (VanillaGuiLayers.CROSSHAIR.equals(event.getName()) && mc.player != null
                && mc.options.getCameraType().isFirstPerson() && mc.player.getMainHandItem().is(WItems.RECON_MAP.get())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hand(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player.isScoping() || player.getUseItem().getItem() instanceof BinocularsItem) return;
        boolean two = player.getMainHandItem().is(WItems.RECON_MAP.get());
        if (two && event.getHand() == InteractionHand.OFF_HAND) {
            event.setCanceled(true);
            return;
        }
        var stack = event.getItemStack();
        if (!stack.is(WItems.RECON_MAP.get()) || !(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);
        if (mc.screen instanceof Desk) return;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        int side = player.getMainArm() == HumanoidArm.RIGHT ? -1 : 1;
        float swing = Mth.sin(Mth.sqrt(event.getSwingProgress()) * Mth.PI);
        float lift = Mth.clamp(player.getXRot() / 56F, 0, 1);
        pose.translate(two ? 0 : side * .365, (two ? -.061 + .064 * lift : -.245)
                - event.getEquipProgress() * .78 - swing * .1, -.93);
        pose.mulPose(Axis.XP.rotationDegrees(-11 + 7 * lift - 12 * swing));
        if (!two) {
            pose.mulPose(Axis.ZP.rotationDegrees(side * 9));
            pose.scale(.49F, .49F, .49F);
        }
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        if (!player.isInvisible()) {
            for (int i : new int[]{-1, 1}) {
                if (!two && i != side) continue;
                pose.pushPose();
                pose.translate(i * .674, -.224, .035);
                pose.mulPose(Axis.YP.rotationDegrees(i * 16));
                pose.mulPose(Axis.XP.rotationDegrees(-67));
                float offset = player.getSkin().model() == PlayerSkin.Model.SLIM ? 5.5F : 6F;
                pose.translate(i * offset / 16F, -10F / 16F, 0);
                if (i == 1) renderer.renderRightHand(pose, buffers, light, player);
                else renderer.renderLeftHand(pose, buffers, light, player);
                pose.popPose();
            }
        }
        float s = .00355F;
        pose.scale(s, -s, -s);
        pose.translate(-ReconPaper.CX, -ReconPaper.CZ, 0);
        if (player.level().dimension() == Level.OVERWORLD) {
            draw(pose, buffers, sheet(player, stack, 2), player, stack, light, -1, -1, false);
        } else {
            ReconPaper.get(0, 0, 2, null, null);
            quad(pose, buffers, ReconPaper.PAPER, 0, 0, ReconPaper.W, ReconPaper.H, 0, 1, light, -1);
            label(pose, buffers, Component.translatable("message.warstuff.map.dimension").getString(),
                    40, 100, ReconPaper.INK, light);
        }
        pose.popPose();
    }

    private static String tr(String key) {
        return Component.translatable("gui.warstuff.map." + key).getString();
    }

    private static String label(Kind kind) {
        return tr(kind.name().toLowerCase(Locale.ROOT));
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, ReconPaper p, LocalPlayer player,
                             ItemStack stack, int light, int mx, int my, boolean gui) {
        pose.pushPose();
        quad(pose, buffers, ReconPaper.PAPER, 0, 0, ReconPaper.W, ReconPaper.H, 0, 1, light, -1);
        float layer = gui ? 1 : -.3F;
        pose.translate(0, 0, layer);
        label(pose, buffers, tr("title"), 28, 12, ReconPaper.LIGHT, light);
        int heading = BinocularsItem.headingFromYaw(player.getYRot());
        int ink = ReconPaper.INK;
        String coords = "X " + player.getBlockX() + "   Z " + player.getBlockZ();
        float coordScale = Math.min(1F, 124F / Minecraft.getInstance().font.width(coords));
        pose.pushPose();
        pose.translate(142, 16 - 4 * coordScale, 0);
        pose.scale(coordScale, coordScale, 1);
        label(pose, buffers, coords, 0, 0, ink, light);
        pose.popPose();
        label(pose, buffers, String.format(Locale.ROOT,"%03d°", heading), 272, 12, ReconPaper.RED, light);
        label(pose, buffers, (p.scale * 32) + " " + tr("unit"), 114, 187, ink, light);
        var marks = layout(p, stack);
        // Выноска сохраняет точное место цели, если два условных знака пришлось разнести.
        for (var icon : marks) {
            int x = p.px(icon.mark().x()), y = p.py(icon.mark().z());
            int len = Math.max(Math.abs(x - icon.x()), Math.abs(y - icon.y()));
            for (int i = 0; i < len; i++) {
                int u = x + (icon.x() - x) * i / len, v = y + (icon.y() - y) * i / len;
                strip(pose, buffers, u, v, 1, light, 0xff4f3b24);
            }
        }
        pose.translate(0, 0, layer);
        String status = "";
        double nearest = Double.MAX_VALUE;
        for (var icon : marks) {
            var mark = icon.mark();
            double distance = Math.hypot(mark.x() - player.getX(), mark.z() - player.getZ());
            if (distance < nearest) {
                nearest = distance;
                status = label(mark.kind()) + "  " + Math.round(distance) + " " + tr("unit");
            }
            sign(pose, buffers, mark.kind(), icon.x() - 7, icon.y() - 7, 16, light);
        }
        if (ReconPaper.inside(mx, my)) {
            status = "X " + p.worldX(mx) + "   Z " + p.worldZ(my);
            var target = nearest(marks, mx, my, false);
            if (target != null) status = label(target.kind()) + "   " + target.x() + " / " + target.z();
        }
        if (status.isEmpty()) status = tr("survey");
        var font = Minecraft.getInstance().font;
        int right = gui ? 300 : 276;
        float fit = Math.min(1F, (right - 146F) / Math.max(1, font.width(status)));
        pose.pushPose();
        pose.translate(right - font.width(status) * fit, 191 - 4 * fit, 0);
        pose.scale(fit, fit, 1);
        label(pose, buffers, status, 0, 0, ink, light);
        pose.popPose();
        pose.translate(p.px(player.getBlockX()), p.py(player.getBlockZ()), layer);
        pose.mulPose(Axis.ZP.rotationDegrees(heading));
        // Светлый контур отделяет стрелку от рельефа.
        for (int j = -8; j <= 6; j++) {
            int radius = (j + 8) * 4 / 10;
            strip(pose, buffers, -radius-1, j, 2*radius+3, light, 0xfffff8dc);
        }
        pose.translate(0, 0, layer);
        for (int j = -6; j <= 5; j++) {
            int radius = (j + 6) * 4 / 10;
            strip(pose, buffers, -radius, j, radius+1, light, 0xffef412b);
            if (radius > 0) strip(pose, buffers, 1, j, radius, light, 0xff991e14);
        }
        pose.popPose();
    }

    private record Icon(ReconNotes.Mark mark, int x, int y) {}

    // Используем одни координаты для показа, наведения и удаления сдвинутых значков.
    private static List<Icon> layout(ReconPaper paper, ItemStack map) {
        List<Icon> icons = new ArrayList<>();
        for (var mark : ReconNotes.read(map)) {
            int x = paper.px(mark.x()), y = paper.py(mark.z());
            if (!ReconPaper.inside(x, y)) continue;
            int sx = Mth.clamp(x, ReconPaper.LEFT + 8, ReconPaper.RIGHT - 8);
            int sy = Mth.clamp(y, ReconPaper.TOP + 8, ReconPaper.BOTTOM - 8);
            int best = Integer.MAX_VALUE;
            int ax = sx, ay = sy;
            for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) {
                int u = sx + 16 * i, v = sy + 16 * j;
                int cost = i*i + j*j;
                if (cost >= best || u < 24 || u > 296 || v < 36 || v > 172
                        || (u > 256 && v < 76) || Math.hypot(u - ReconPaper.CX, v - ReconPaper.CZ) < 16) continue;
                if (icons.stream().anyMatch(sign -> Math.abs(sign.x() - u) < 16 && Math.abs(sign.y() - v) < 16)) continue;
                best = cost;
                ax = u;
                ay = v;
            }
            icons.add(new Icon(mark, ax, ay));
        }
        return icons;
    }

    private static ReconNotes.Mark nearest(List<Icon> icons, double x, double y, boolean manual) {
        ReconNotes.Mark target = null;
        double best = 10;
        for (var icon : icons) {
            if (manual && !icon.mark().kind().isManual()) continue;
            double d = Math.hypot(icon.x() - x, icon.y() - y);
            if (d < best) {
                best = d;
                target = icon.mark();
            }
        }
        return target;
    }

    private static void label(PoseStack pose, MultiBufferSource buffers, String s, int x, int y, int color, int light) {
        Minecraft.getInstance().font.drawInBatch(s, x, y, 0xff000000 | color, false, pose.last().pose(),
                buffers, Font.DisplayMode.NORMAL, 0, light);
    }

    private static void sign(PoseStack pose, MultiBufferSource buffers, Kind kind, int x, int y, int size, int light) {
        float count = Kind.values().length;
        quad(pose, buffers, SIGNS, x, y, size, size, kind.ordinal()/count, (kind.ordinal()+1)/count, light, -1);
    }

    private static void strip(PoseStack pose, MultiBufferSource buffers, int x, int y, int width, int light, int color) {
        var v = buffers.getBuffer(RenderType.text(SIGNS));
        var m = pose.last().pose();
        for (int i = 0; i < 4; i++) {
            v.addVertex(m, x + (i > 0 && i < 3 ? width : 0), y + (i < 2 ? 1 : 0), 0)
                    .setColor(color).setUv(.469F, 39.5F / 176).setLight(light);
        }
    }

    private static void quad(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture, int x, int y,
                             int w, int h, float top, float bottom, int light, int color) {
        var v = buffers.getBuffer(RenderType.text(texture));
        var m = pose.last().pose();
        v.addVertex(m, x, y+h, 0).setColor(color).setUv(0, bottom).setLight(light);
        v.addVertex(m, x+w, y+h, 0).setColor(color).setUv(1, bottom).setLight(light);
        v.addVertex(m, x+w, y, 0).setColor(color).setUv(1, top).setLight(light);
        v.addVertex(m, x, y, 0).setColor(color).setUv(0, top).setLight(light);
    }

    private static final class Desk extends Screen {
        private final InteractionHand hand;
        private int zoom = 2;
        private ReconPaper page;

        Desk(InteractionHand hand) {
            super(Component.translatable("item.warstuff.wreconmap"));
            this.hand = hand;
        }

        @Override public boolean isPauseScreen() { return false; }

        @Override
        public void tick() {
            if (minecraft.player == null || !minecraft.player.getItemInHand(hand).is(WItems.RECON_MAP.get())
                    || minecraft.player.level().dimension() != Level.OVERWORLD) onClose();
        }

        private float ratio() { return Math.min(width / 460F, height / 250F); }
        private int localX(double x) { return Mth.floor((x - width * .5) / ratio() + 222); }
        private int localY(double y) { return Mth.floor((y - height * .5) / ratio() + 118); }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            LocalPlayer player = minecraft.player;
            if (player == null) return;
            ItemStack stack = player.getItemInHand(hand);
            page = sheet(player, stack, zoom);
            g.fill(0, 0, width, height, 0x990d1410);
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(width * .5, height * .5, 0);
            pose.scale(ratio(), ratio(), 1);
            pose.translate(-222, -118, 0);
            g.fill(2, 3, 322, 211, 0x80000000);
            g.fill(326, 0, 444, 208, 0xf01b3029);
            g.fill(326, 0, 444, 2, 0xffdeaf60);
            g.fill(0, 215, 444, 236, 0xe51b3029);
            g.flush();
            draw(pose, g.bufferSource(), page, player, stack, BRIGHT, localX(mouseX), localY(mouseY), true);
            g.drawString(font, tr("legend"), 335, 9, 0xffedc584, false);
            var notes = ReconNotes.read(stack);
            int y = 23;
            for (Kind kind : Kind.values()) {
                boolean seen = notes.stream().anyMatch(m -> m.kind() == kind);
                if (seen) g.fill(329, y, 330, y + 13, 0xffe7af5a);
                sign(pose, g.bufferSource(), kind, 333, y, 14, BRIGHT);
                float fit = Math.min(1F, 86F / font.width(label(kind)));
                pose.pushPose();
                pose.translate(352, y + 7 - fit * 4, 0);
                pose.scale(fit, fit, 1);
                g.drawString(font, label(kind), 0, 0, seen ? 0xffffecc6 : 0xffc5d1bc, false);
                pose.popPose();
                y += 16;
            }
            g.drawString(font, tr("pin_help"), 10, 222, 0xfff8ecd0, false);
            g.drawString(font, tr("erase_help"), 151, 222, 0xfff8ecd0, false);
            g.drawString(font, tr("zoom_help"), 297, 222, 0xfff8ecd0, false);
            g.flush();
            pose.popPose();
            int line = (localY(mouseY) - 23) / 16;
            if (localX(mouseX) >= 326 && localX(mouseX) < 444 && localY(mouseY) >= 23 && line < Kind.values().length) {
                var kind = Kind.values()[line];
                var locations = notes.stream().filter(m -> m.kind() == kind)
                        .sorted(java.util.Comparator.comparingDouble(m -> Math.hypot(m.x() - player.getX(), m.z() - player.getZ())))
                        .limit(6).<Component>map(m -> Component.literal("X " + m.x() + "   Z " + m.z() + "   "
                                + Math.round(Math.hypot(m.x()-player.getX(), m.z()-player.getZ())) + " " + tr("unit"))).toList();
                if (!locations.isEmpty()) g.renderComponentTooltip(font, locations, mouseX, mouseY);
            }
        }

        @Override
        public boolean mouseClicked(double x, double y, int button) {
            int u = localX(x), v = localY(y);
            if (page == null || !ReconPaper.inside(u, v) || button > 1) return false;
            var target = nearest(layout(page, minecraft.player.getItemInHand(hand)), u, v, true);
            if (button == 1) {
                if (target != null) send(ReconNotes.ACTION_REMOVE, target.x(), target.z());
            } else {
                send(ReconNotes.ACTION_PIN, page.worldX(u), page.worldZ(v));
            }
            return true;
        }

        @Override
        public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
            zoom = Mth.clamp(zoom - (int)Math.signum(vertical), 1, 3);
            return true;
        }
    }
}
