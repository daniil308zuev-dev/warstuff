package warstuff.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import warstuff.WarStuff;
import warstuff.item.FlashlightItem;

@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class FlashlightBeam {
    private static final float RANGE = 12.0F;
    private static final float SLOPE = 0.20F;
    private static final int SHADOW_SIZE = 17;
    private static final int MAX_BEAMS = 3;
    private static ShaderInstance shader;
    private static TextureTarget scene;
    private static DynamicTexture shadow;

    private FlashlightBeam() {}

    @SubscribeEvent
    public static void registerModels(AddPackFindersEvent event) {
        event.addPackFinders(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "resourcepacks/angle_lamp"),
                PackType.CLIENT_RESOURCES, Component.translatable("pack.warstuff.angle_lamp"),
                PackSource.BUILT_IN, false, Pack.Position.TOP);
    }

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) throws IOException {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "flashlight");
        event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.POSITION),
                loaded -> shader = loaded);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || shader == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        List<? extends AbstractClientPlayer> holders = mc.level.players().stream()
                .filter(player -> player.isAlive() && !player.isSpectator() && player.distanceToSqr(camera) <= 16 * 16
                        && (FlashlightItem.isLit(player.getMainHandItem()) || FlashlightItem.isLit(player.getOffhandItem())))
                .sorted(Comparator.comparingDouble(player -> player == mc.player ? -1 : player.distanceToSqr(camera)))
                .limit(MAX_BEAMS)
                .toList();
        if (holders.isEmpty()) {
            return;
        }

        RenderTarget main = mc.getMainRenderTarget();
        captureScene(main);
        if (shadow == null) {
            shadow = new DynamicTexture(SHADOW_SIZE, SHADOW_SIZE, false);
        }
        Matrix4f inverse = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert();
        shader.safeGetUniform("InverseViewProjection").set(inverse);
        shader.safeGetUniform("BeamRange").set(RANGE);
        shader.safeGetUniform("BeamSlope").set(SLOPE);
        shader.setSampler("SceneColor", scene.getColorTextureId());
        shader.setSampler("SceneDepth", scene.getDepthTextureId());
        shader.setSampler("ShadowMap", shadow.getId());

        ShaderInstance previousShader = RenderSystem.getShader();
        RenderSystem.setShader(() -> shader);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE);
        try {
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
            for (AbstractClientPlayer holder : holders) {
                boolean firstPerson = holder == mc.player && holder == event.getCamera().getEntity()
                        && mc.options.getCameraType().isFirstPerson();
                draw(mc, holder, camera, partial, firstPerson, event.getProjectionMatrix(), inverse);
            }
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.setShader(() -> previousShader);
        }
    }

    private static void captureScene(RenderTarget main) {
        if (scene == null || scene.isStencilEnabled() != main.isStencilEnabled()) {
            if (scene != null) {
                scene.destroyBuffers();
            }
            scene = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            if (main.isStencilEnabled()) {
                scene.enableStencil();
            }
        } else if (scene.width != main.width || scene.height != main.height) {
            scene.resize(main.width, main.height, Minecraft.ON_OSX);
        }

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.viewWidth, main.viewHeight, 0, 0, main.width, main.height,
                GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        main.bindWrite(false);
    }

    private static void draw(Minecraft mc, AbstractClientPlayer player, Vec3 camera, float partial,
                             boolean firstPerson, Matrix4f projection, Matrix4f inverse) {
        ClientLevel level = mc.level;
        InteractionHand hand = FlashlightItem.isLit(player.getMainHandItem()) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        int side = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT) ? 1 : -1;
        Vec3 look = player.getViewVector(partial);
        Vec3 handRight = Vec3.directionFromRotation(0, player.getViewYRot(partial) + 90);
        Vec3 eye = firstPerson ? camera : player.getEyePosition(partial);
        Vec3 aimStart = eye;
        Vec3 lens;
        if (firstPerson && player instanceof LocalPlayer local) {
            Vec3 near = unproject(inverse, new Vector4f(0, 0, -1, 1));
            look = unproject(inverse, new Vector4f(0, 0, 1, 1)).subtract(near).normalize();
            aimStart = eye.add(near);
            lens = eye.add(firstPersonLens(mc, local, hand, side, partial, projection, inverse));
        } else {
            Vec3 handUp = handRight.cross(look).normalize();
            lens = eye.add(handRight.scale(side * .36)).add(handUp.scale(-.46)).add(look.scale(.45));
        }

        Vec3 end = aimStart.add(look.scale(RANGE));
        var aim = level.clip(new ClipContext(aimStart, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 target = aim.getType() == HitResult.Type.MISS ? end : aim.getLocation();
        double lensDistance = eye.distanceTo(lens);
        double targetDistance = eye.distanceTo(target);
        if (lensDistance > targetDistance * .8) {
            lens = eye.lerp(lens, targetDistance * .8 / lensDistance);
        }
        var blocked = level.clip(new ClipContext(eye, lens, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (blocked.getType() == HitResult.Type.BLOCK) {
            lens = eye.lerp(blocked.getLocation(), .85);
        }

        Vec3 forward = target.subtract(lens).normalize();
        Vec3 up = handRight.cross(forward).normalize();
        if (up.lengthSqr() < .5) {
            return;
        }
        Vec3 right = forward.cross(up).normalize();
        projectShadows(level, player, lens, forward, right, up);
        uniform("BeamOrigin", lens.subtract(camera));
        uniform("BeamForward", forward);
        uniform("BeamRight", right);
        uniform("BeamUp", up);

        var triangle = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
        triangle.addVertex(-1, -1, 0);
        triangle.addVertex(3, -1, 0);
        triangle.addVertex(-1, 3, 0);
        BufferUploader.drawWithShader(triangle.buildOrThrow());
    }

    private static Vec3 firstPersonLens(Minecraft mc, LocalPlayer player, InteractionHand hand, int side,
                                        float partial, Matrix4f projection, Matrix4f inverse) {
        var pose = new PoseStack();
        // Apply vanilla camera sway before the shared flashlight grip.
        pose.mulPose(Axis.XP.rotationDegrees((player.getViewXRot(partial) - Mth.lerp(partial, player.xBobO, player.xBob)) * .1F));
        pose.mulPose(Axis.YP.rotationDegrees((player.getViewYRot(partial) - Mth.lerp(partial, player.yBobO, player.yBob)) * .1F));
        float swing = player.swingingArm == hand ? player.getAttackAnim(partial) : 0;
        EquipmentInHand.grip(pose, side, Mth.sin(Mth.sqrt(swing) * Mth.PI), 0, true);

        var item = player.getItemInHand(hand);
        var display = side > 0 ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        mc.getItemRenderer().getModel(item, mc.level, player, player.getId()).applyTransform(display, pose, side < 0);
        // Both models share the lens center (14, 11, 8). Each display transform includes its grip offset.
        Vector4f clip = new Vector4f(14F / 16 - .5F, 11F / 16 - .5F, 0, 1);
        pose.last().pose().transform(clip);
        projection.transform(clip);
        // The viewmodel renders at a fixed 70 degrees, separately from the scene FOV.
        float sceneFocal = Mth.sqrt(projection.m01() * projection.m01() + projection.m11() * projection.m11()
                + projection.m21() * projection.m21());
        float scale = (float) (1.0 / Math.tan(Math.toRadians(35.0))) / sceneFocal;
        clip.x *= scale;
        clip.y *= scale;
        return unproject(inverse, clip);
    }

    private static Vec3 unproject(Matrix4f inverse, Vector4f clip) {
        inverse.transform(clip);
        return new Vec3(clip.x / clip.w, clip.y / clip.w, clip.z / clip.w);
    }

    private static void projectShadows(ClientLevel level, AbstractClientPlayer player, Vec3 origin, Vec3 forward,
                                       Vec3 right, Vec3 up) {
        var pixels = shadow.getPixels();
        for (int y = 0; y < SHADOW_SIZE; y++) {
            double vertical = ((y + .5) * 2 / SHADOW_SIZE - 1) * SLOPE;
            for (int x = 0; x < SHADOW_SIZE; x++) {
                double horizontal = ((x + .5) * 2 / SHADOW_SIZE - 1) * SLOPE;
                Vec3 ray = forward.add(right.scale(horizontal)).add(up.scale(vertical));
                var hit = level.clip(new ClipContext(origin, origin.add(ray.scale(RANGE)), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, player));
                double distance = hit.getType() == HitResult.Type.MISS ? RANGE : hit.getLocation().subtract(origin).dot(forward);
                int depth = (int) Math.round(255 * Math.clamp(distance / RANGE, 0, 1));
                pixels.setPixelRGBA(x, y, 0xff000000 | depth);
            }
        }
        shadow.upload();
    }

    private static void uniform(String name, Vec3 value) {
        shader.safeGetUniform(name).set((float) value.x, (float) value.y, (float) value.z);
    }

    @SubscribeEvent
    public static void close(ClientPlayerNetworkEvent.LoggingOut event) {
        if (shadow != null) {
            shadow.close();
            shadow = null;
        }
        if (scene != null) {
            scene.destroyBuffers();
            scene = null;
        }
    }
}
