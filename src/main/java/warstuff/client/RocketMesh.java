package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import warstuff.WarStuff;

/** Корпус и струя направлены вдоль оси Y мира. Камера свободно обходит ракету. */
final class RocketMesh {
    // Центральный светлый пиксель сигнального огня служит основой для оттенков граней.
    static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "textures/item/wflaregun_flare.png");
    private static final RenderType TYPE = RenderType.entityTranslucentEmissive(TEXTURE);
    private static final int SIDES = 12;
    private static final float[] COS = new float[SIDES + 1];
    private static final float[] SIN = new float[SIDES + 1];

    private static final float[] FIN_X = {.32F, .65F, .65F, .32F};
    private static final float[] FIN_Y = {-.09F, -.09F, .22F, .82F};

    static {
        for (int i = 0; i <= SIDES; i++) {
            double angle = Math.PI * 2 * (i % SIDES) / SIDES;
            COS[i] = (float) Math.cos(angle);
            SIN[i] = (float) Math.sin(angle);
        }
    }

    private RocketMesh() {}

    static void draw(PoseStack stack, MultiBufferSource buffer, float fade, float distance, float age) {
        stack.scale(fade, fade, fade);
        stack.mulPose(Axis.YP.rotationDegrees(34F));
        VertexConsumer out = buffer.getBuffer(TYPE);
        Matrix4f pose = stack.last().pose();
        float flame = 1.15F + 0.13F * Mth.sin(age * 1.9F);
        // При взгляде строго вверх хвост не должен пересечь камеру даже в первые тики.
        float length = Math.min(10.5F, Math.min(Math.max(0, age - 3) * .85F, distance - 2));
        for (int i = 0; i < SIDES; i++) {
            float light = .81F + .19F * COS[i];
            band(out, pose, i, 0, .35F, 1.23F, .35F, shade(0xf32a22, light), fade);
            band(out, pose, i, 1.23F, .35F, 1.56F, .35F, shade(0xffffff, light), fade);
            band(out, pose, i, 1.56F, .35F, 1.83F, .35F, shade(0xff3220, light), fade);
            band(out, pose, i, 1.83F, .35F, 2.34F, 0, shade(0xff592a, light), fade);
            band(out, pose, i, -.24F, .30F, 0, .35F, 0x502725, fade);
            band(out, pose, i, -.24F, .21F, -.24F, .30F, 0xff4216, fade);
            band(out, pose, i, -.24F, .21F, -flame, .09F, 0xffae33, fade);
            band(out, pose, i, -flame, .09F, -flame, 0, 0xffffff, fade);
            if (length > 0) {
                vertex(out, pose, i, -flame, .09F, 0xfff6bd, fade);
                vertex(out, pose, i + 1, -flame, .09F, 0xfff6bd, fade);
                vertex(out, pose, i + 1, -flame - length, 0, 0xff2300, 0);
                vertex(out, pose, i, -flame - length, 0, 0xff2300, 0);
            }
        }
        // Стабилизаторы имеют толщину, чтобы торцы были видны со стороны сопла.
        for (int k = 0; k < 4; k++) {
            fin(out, pose, fade);
            stack.mulPose(Axis.YP.rotationDegrees(90F));
        }
    }

    private static void fin(VertexConsumer out, Matrix4f pose, float fade) {
        for (int face = -1; face <= 1; face += 2) {
            for (int i = 0; i < 4; i++) {
                point(out, pose, FIN_X[i], FIN_Y[i], face * .075F, 0xd82716, fade);
            }
        }
        // Четвёртая грань скрыта внутри корпуса.
        for (int i = 0; i < 3; i++) {
            point(out, pose, FIN_X[i], FIN_Y[i], -.075F, 0xff3820, fade);
            point(out, pose, FIN_X[i], FIN_Y[i], .075F, 0xff3820, fade);
            point(out, pose, FIN_X[i + 1], FIN_Y[i + 1], .075F, 0xff3820, fade);
            point(out, pose, FIN_X[i + 1], FIN_Y[i + 1], -.075F, 0xff3820, fade);
        }
    }

    private static int shade(int rgb, float light) {
        return Math.round((rgb >> 16) * light) << 16
                | Math.round((rgb >> 8 & 255) * light) << 8
                | Math.round((rgb & 255) * light);
    }

    // Даже у конуса четыре вершины на грань, как требует режим QUADS.
    private static void band(VertexConsumer out, Matrix4f pose, int i, float y0, float r0,
            float y1, float r1, int color, float alpha) {
        vertex(out, pose, i, y0, r0, color, alpha);
        vertex(out, pose, i + 1, y0, r0, color, alpha);
        vertex(out, pose, i + 1, y1, r1, color, alpha);
        vertex(out, pose, i, y1, r1, color, alpha);
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, int i, float y, float radius,
            int color, float alpha) {
        point(out, pose, COS[i] * radius, y, SIN[i] * radius, color, alpha);
    }

    private static void point(VertexConsumer out, Matrix4f pose, float x, float y, float z, int color, float alpha) {
        out.addVertex(pose, x, y, z)
                .setColor(color >> 16, color >> 8 & 255, color & 255, Math.round(255 * alpha))
                .setUv(.5F, .5F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(15728880)
                .setNormal(0, 1, 0);
    }
}
