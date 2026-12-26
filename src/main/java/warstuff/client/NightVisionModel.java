package warstuff.client;

import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import warstuff.item.NightVisionItem;

/** Ремни и блок питания закреплены на голове. Пара объективов поворачивается на общей оси. */
final class NightVisionModel {
    private static final WeakHashMap<LivingEntity, Hinge> HINGES = new WeakHashMap<>();

    private static final int BLACK = 0, RUBBER = 1, STEEL = 2, EDGE = 3,
            WEB = 4, OLIVE = 5, SAGE = 6, BRASS = 7, GLASS = 8, GREEN = 9, MINT = 10, WHITE = 11;

    private NightVisionModel() {}

    private static final class Hinge {
        private float position;
        private float lastTick;
        private boolean down;

        Hinge(boolean active, float now) {
            position = active ? 1F : 0F;
            lastTick = now;
            down = active;
        }

        float update(boolean active, float now) {
            float step = Math.max(0F, now - lastTick) / 7F;
            position = Mth.clamp(position + (down ? step : -step), 0F, 1F);
            lastTick = now;
            down = active;
            return position * position * (3F - 2F * position);
        }
    }

    static float progress(LivingEntity wearer, ItemStack stack) {
        boolean active = NightVisionItem.isActive(stack);
        float now = wearer.tickCount + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        return HINGES.computeIfAbsent(wearer, key -> new Hinge(active, now)).update(active, now);
    }

    static void pose(HumanoidModel<?> model, LivingEntity wearer, ItemStack stack) {
        float progress = progress(wearer, stack);
        var optics = model.head.getChild("optics");
        optics.xRot = -1.72F * (1F - progress);
        optics.getChild("power").visible = progress > .85F;
    }

    private static void box(CubeListBuilder out, int color, float x, float y, float z, float w, float h, float d) {
        // Каждая ячейка палитры занимает 32×16 пикселей с запасом на развёртку.
        out.texOffs((color % 4) * 32, (color / 4) * 16).addBox(x-w/2, y-h/2, z-d/2, w, h, d);
    }

    private static void tube(CubeListBuilder out, int color, float x, float z, float size, float depth) {
        float cut = size * .19F;
        box(out, color, x, 3, z, size, size-2*cut, depth);
        for (int s : new int[]{-1,1}) {
            box(out, color, x, 3+s*(size-cut)/2, z, size-2*cut, cut, depth);
        }
    }

    static LayerDefinition layer() {
        var mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        var root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        var straps = CubeListBuilder.create();
        var barrels = CubeListBuilder.create();
        var led = CubeListBuilder.create();
        for (int s : new int[]{-1,1}) {
            box(straps, WEB, 4.55F*s,-6,0, .44F,1.85F,9.45F);
            box(straps, OLIVE, 4.8F*s,-6,0, .12F,.85F,9.42F);
            box(straps, WEB, 0,-6,s*4.55F, 9.2F,1.85F,.46F);
            box(straps, RUBBER, 4.86F*s,-5.55F,.36F, .6F,2.9F,2.32F);
            box(straps, OLIVE, 5.18F*s,-5.32F,.36F, .28F,2.05F,1.66F);
            box(straps, STEEL, 4.91F*s,-6,3.05F, .4F,2.13F,.73F);
            box(straps, EDGE, 5.15F*s,-5.18F,.36F, .12F,.5F,.5F);
            box(straps, STEEL, 1.5F*s,-6.5F,-5.25F, .64F,1.65F,1.65F);
            box(straps, BRASS, 1.85F*s,-6.5F,-5.25F, .25F,.74F,.74F);
            float x = 2.15F*s;
            tube(barrels, BLACK, x,.07F,3.32F,1.19F);
            tube(barrels, OLIVE, x,-1.36F,3.39F,1.7F);
            tube(barrels, WEB, x,-2.34F,3.51F,.34F);
            tube(barrels, STEEL, x,-2.87F,3.68F,.74F);
            tube(barrels, RUBBER, x,-3.39F,3.76F,.36F);
            tube(barrels, BLACK, x,-3.61F,3.24F,.13F);
            tube(barrels, GLASS, x,-3.72F,2.62F,.13F);
            tube(barrels, GREEN, x,-3.82F,2.1F,.10F);
            box(barrels, MINT, x+.4F,2.6F,-3.9F, .92F,.84F,.1F);
            box(barrels, WHITE, x+.73F,2.38F,-3.97F, .46F,.41F,.08F);
            box(barrels, GLASS, x-.43F,3.53F,-3.88F, .75F,.4F,.06F);
            for (int j = 0; j < 3; j++) {
                box(barrels, WEB, x+s*1.7F,3,-.76F-.52F*j, .22F,1.65F,.24F);
            }
            box(barrels, SAGE, x,1.29F,-1.38F, 1.1F,.15F,1.18F);
        }
        box(straps, WEB, 0,-8.47F,0, 1.86F,.45F,9.42F);
        box(straps, WEB, 0,-7.49F,-4.52F, 1.86F,1.85F,.39F);
        box(straps, WEB, 0,-7.49F,4.52F, 1.86F,1.85F,.39F);
        box(straps, RUBBER, 0,-5.95F,4.93F, 5.25F,2.75F,1.04F);
        box(straps, OLIVE, 0,-5.95F,5.53F, 4.65F,2.13F,.38F);
        box(straps, BRASS, 1.24F,-6,5.76F, .83F,.38F,.11F);
        box(straps, RUBBER, 0,-6.48F,-4.8F, 3.3F,2.58F,.75F);
        box(barrels, STEEL, 0,0,0, 2.48F,1.48F,1.63F);
        box(barrels, WEB, 0,1,-.84F, 1.23F,2.75F,1.2F);
        box(barrels, RUBBER, 0,2.25F,-1.66F, 3.48F,1.58F,1.28F);
        box(barrels, STEEL, 0,1.31F,-1.62F, 1.24F,1.6F,.52F);
        box(barrels, BRASS, 0,.94F,-1.93F, .66F,.33F,.19F);
        box(led, MINT, 0,2.22F,-2.35F, .53F,.42F,.14F);
        var head = root.addOrReplaceChild("head", straps, PartPose.ZERO);
        var optics = head.addOrReplaceChild("optics", barrels, PartPose.offset(0,-6.5F,-5.25F));
        optics.addOrReplaceChild("power", led, PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }
}
