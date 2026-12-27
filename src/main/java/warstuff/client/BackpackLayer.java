package warstuff.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import warstuff.WarStuff;
import warstuff.item.BackpackItem;
import warstuff.network.BackpackPayload;

@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class BackpackLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final KeyMapping OPEN = new KeyMapping("key.warstuff.backpack", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.warstuff");
    private static final ResourceLocation WEBBING = ResourceLocation.fromNamespaceAndPath(
            WarStuff.MOD_ID, "textures/entity/backpack_straps.png");
    private final ModelPart straps;

    private BackpackLayer(PlayerRenderer renderer) {
        super(renderer);
        var mesh = new MeshDefinition();
        var bands = CubeListBuilder.create();
        for (float x : new float[]{-3.9F, 1.9F}) {
            bands.texOffs(0, 0).addBox(x, -.4F, -2.5F, 2, 10, 5);
        }
        mesh.getRoot().addOrReplaceChild("straps", bands, PartPose.ZERO);
        straps = LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new BackpackLayer(renderer));
            }
        }
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(OPEN);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (OPEN.consumeClick()) {
            if (mc.player != null && mc.screen == null
                    && mc.player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof BackpackItem) {
                PacketDistributor.sendToServer(BackpackPayload.INSTANCE);
            }
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
            float walk, float speed, float partial, float age, float yaw, float pitch) {
        if (!(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof BackpackItem pack)) return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        straps.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(WEBBING)), light, OverlayTexture.NO_OVERLAY);
        // Обращаем лицевую сторону модели наружу, а спинку прижимаем к куртке.
        pose.translate(0, 12F / 16, 2.4F / 16);
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.scale(.76F, .76F, .76F);
        pose.translate(-.5F, 0, -13F / 16);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(pack.getBlock().defaultBlockState(),
                pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
