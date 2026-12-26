package warstuff.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import warstuff.WarStuff;
import warstuff.item.BinocularsItem;
import warstuff.item.NightVisionItem;
import warstuff.network.NightVisionPayload;
import warstuff.registry.WItems;

@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class NightVisionView {
    private static final KeyMapping TOGGLE = new KeyMapping("key.warstuff.nvg", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.warstuff");
    private static ShaderInstance shader;
    private static TextureTarget scene;
    private static float exposure, previousExposure;

    private NightVisionView() {}

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE);
    }

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) throws IOException {
        var id = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "night_vision");
        event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.POSITION),
                loaded -> shader = loaded);
    }

    private static ItemStack worn(Minecraft mc) {
        if (mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()) return ItemStack.EMPTY;
        return mc.player.getItemBySlot(EquipmentSlot.HEAD);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ItemStack head = worn(mc);
        while (TOGGLE.consumeClick()) {
            if (head.is(WItems.NIGHT_VISION.get()) && mc.screen == null) {
                PacketDistributor.sendToServer(NightVisionPayload.INSTANCE);
            }
        }
        if (mc.level == null || !head.is(WItems.NIGHT_VISION.get())) {
            previousExposure = exposure = 0;
            return;
        }
        NightVisionModel.progress(mc.player, head);
        if (mc.isPaused()) return;
        previousExposure = exposure;
        float target = 0;
        if (NightVisionItem.isActive(head)) {
            int light = mc.level.getMaxLocalRawBrightness(net.minecraft.core.BlockPos.containing(mc.player.getEyePosition()));
            if (mc.player.pick(28, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                light = Math.max(light, mc.level.getBlockState(hit.getBlockPos()).getLightEmission(mc.level, hit.getBlockPos()));
            }
            // Защита от яркого света срабатывает быстрее обратной адаптации к темноте.
            target = Mth.clamp((light - 3) / 12F, 0, 1);
        }
        exposure += (target - exposure) * (target > exposure ? .24F : .09F);
    }

    private static boolean firstPerson(Minecraft mc) {
        return mc.player != null && mc.getCameraEntity() == mc.player && mc.options.getCameraType().isFirstPerson();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void render(RenderGuiEvent.Pre event) {
        if (shader == null) return;
        var mc = Minecraft.getInstance();
        ItemStack head = worn(mc);
        if (!firstPerson(mc) || !head.is(WItems.NIGHT_VISION.get())) return;
        float down = NightVisionModel.progress(mc.player, head);
        if (down <= .25F) return;

        // Обрабатываем мир и руки одним проходом до отрисовки интерфейса.
        var main = mc.getMainRenderTarget();
        if (scene == null) {
            scene = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
        } else if (scene.width != main.width || scene.height != main.height) {
            scene.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.viewWidth, main.viewHeight, 0, 0, main.width, main.height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        main.bindWrite(false);

        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        shader.setSampler("SceneColor", scene.getColorTextureId());
        shader.safeGetUniform("FrameSize").set((float) main.width, (float) main.height);
        shader.safeGetUniform("Phase").set((mc.player.tickCount & 1023) + partial);
        shader.safeGetUniform("Exposure").set(Mth.lerp(partial, previousExposure, exposure));
        shader.safeGetUniform("Lowered").set(down);
        var previous = RenderSystem.getShader();
        RenderSystem.setShader(() -> shader);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        try {
            var triangle = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
            triangle.addVertex(-1, -1, 0);
            triangle.addVertex(3, -1, 0);
            triangle.addVertex(-1, 3, 0);
            BufferUploader.drawWithShader(triangle.buildOrThrow());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.setShader(() -> previous);
        }
    }

    @SubscribeEvent
    public static void status(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        var head = worn(mc);
        if (!firstPerson(mc) || mc.options.hideGui || !NightVisionItem.isActive(head)
                || mc.player.getUseItem().getItem() instanceof BinocularsItem
                || NightVisionModel.progress(mc.player, head) < .9F) return;
        var g = event.getGuiGraphics();
        int percent = (NightVisionItem.charge(head) * 100 + NightVisionItem.CAPACITY - 1) / NightVisionItem.CAPACITY;
        int ink = percent > 10 ? 0xffacffb9 : 0xffffb958;
        int x = g.guiWidth()/2 - 23, y = Math.max(10, g.guiHeight()/16);
        g.fill(x-4, y-3, x+50, y+11, 0x99031009);
        g.fill(x, y, x+17, y+8, ink);
        g.fill(x+17, y+2, x+19, y+6, ink);
        g.fill(x+1, y+1, x+16, y+7, 0xff10251e);
        for (int i = 0; i < 5 && i*20 < percent; i++) {
            g.fill(x+2+i*3, y+2, x+4+i*3, y+6, ink);
        }
        g.drawString(mc.font, percent + "%", x+23, y, ink, false);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (scene != null) scene.destroyBuffers();
        scene = null;
        previousExposure = exposure = 0;
    }
}
