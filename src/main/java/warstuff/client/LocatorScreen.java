package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import warstuff.item.BunkerLocatorItem;

/** Показывает направление и расстояние до последней найденной цели без повторного поиска. */
final class LocatorScreen {
    private LocatorScreen() {}

    static void draw(PoseStack stack, MultiBufferSource buffers, LocalPlayer player, ItemStack item,
            ItemDisplayContext context, boolean leftHand) {
        var target = BunkerLocatorItem.lastTarget(item, player.level());
        Font font = Minecraft.getInstance().font;
        stack.pushPose();
        // Используем то же преобразование, что и у корпуса в выбранной руке.
        Minecraft.getInstance().getItemRenderer().getModel(item, player.level(), player, player.getId())
                .applyTransform(context, stack, leftHand);
        stack.scale(1F / 16, 1F / 16, 1F / 16);
        stack.translate(-.795F, .795F, 1.51F);
        stack.scale(.126F, -.126F, .126F);
        String top = net.minecraft.core.Direction.fromYRot(player.getYRot()).name().substring(0, 1);
        String bottom = "---";
        if (target != null) {
            double dx = target.getX() + .5 - player.getX();
            double dz = target.getZ() + .5 - player.getZ();
            double angle = Math.atan2(-dx, dz) - Math.toRadians(player.getYRot());
            int m = (int) Math.round(Math.hypot(dx, dz));
            bottom = Integer.toString(m);
            top = m < 2 ? "+" : ARROWS[Math.floorMod((int) Math.round(angle * 4 / Math.PI), 8)];
        }
        stack.pushPose();
        stack.translate(0, -6, 0);
        float zoom = target != null && !top.equals("+") ? 1.85F : 1.25F;
        stack.scale(zoom, zoom, 1);
        line(font, stack, buffers, top, -4, 0xff9affbf);
        stack.popPose();
        line(font, stack, buffers, bottom, 2, 0xffffcc65);
        stack.popPose();
    }

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private static void line(Font font, PoseStack stack, MultiBufferSource buffers, String text, int y, int color) {
        font.drawInBatch(text, -font.width(text) * .5F, y, color, false, stack.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }
}
