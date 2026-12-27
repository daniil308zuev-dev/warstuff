package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import warstuff.WarStuff;
import warstuff.item.FieldRadioItem;

/** Светящиеся сегменты на стекле приёмника, в пикселях модели. */
final class RadioScreen {
    private static final RenderType SCREEN = RenderType.text(
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "textures/item/wfieldradio.png"));
    private static final int AMBER = 0xffffbe55;
    private static final int GREEN = 0xff8effae;
    private static final int DIM = 0xff385449;

    private RadioScreen() {}

    static void draw(PoseStack stack, MultiBufferSource buffers, AbstractClientPlayer player, ItemStack item,
            ItemDisplayContext context, boolean leftHand) {
        var reading = FieldRadioItem.read(item, player.level());
        int strength = reading.strength();
        stack.pushPose();
        Minecraft.getInstance().getItemRenderer().getModel(item, player.level(), player, player.getId())
                .applyTransform(context, stack, leftHand);
        stack.scale(1F / 16, 1F / 16, 1F / 16);
        stack.translate(-1.18F, 2.45F, 1.57F);
        var vertices = buffers.getBuffer(SCREEN);
        var pose = stack.last().pose();
        for (int i = 0; i < 5; i++) {
            rect(vertices, pose, 1.42F + i * .43F, -.94F, .30F, .48F + i * .39F,
                    i >= strength ? DIM : strength <= 2 ? AMBER : GREEN);
        }
        if (strength <= 0) {
            rect(vertices, pose, -.62F, -.12F, 1.24F, .24F, strength == 0 ? AMBER : DIM);
        } else if (strength == 5) {
            for (int i : new int[]{-1, 1}) {
                rect(vertices, pose, -.72F, i * .8F - .12F, 1.44F, .24F, GREEN);
                rect(vertices, pose, i * .8F - .12F, -.72F, .24F, 1.44F, GREEN);
            }
            rect(vertices, pose, -.25F, -.25F, .5F, .5F, GREEN);
        } else {
            stack.mulPose(Axis.ZP.rotationDegrees(-45 * reading.sector(player.getYRot())));
            rect(vertices, pose, -.145F, -.9F, .29F, 1.9F, AMBER);
            for (int i = 1; i <= 3; i++) {
                for (int sign : new int[]{-1, 1}) {
                    rect(vertices, pose, sign * .23F * i - .145F, .53F - i * .23F, .29F, .47F, AMBER);
                }
            }
        }
        stack.popPose();
    }

    private static void rect(VertexConsumer vertices, Matrix4f pose, float x, float y, float w, float h, int color) {
        // Белый блик на антенне служит однотонным образцом для всех сегментов.
        float u = 4.5F / 16, v = 1.5F / 16;
        vertices.addVertex(pose, x, y, 0).setColor(color).setUv(u, v).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(pose, x + w, y, 0).setColor(color).setUv(u, v).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(pose, x + w, y + h, 0).setColor(color).setUv(u, v).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(pose, x, y + h, 0).setColor(color).setUv(u, v).setLight(LightTexture.FULL_BRIGHT);
    }
}
