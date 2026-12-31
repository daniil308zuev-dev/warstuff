package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import warstuff.block.GearRackBlock;
import warstuff.block.GearRackBlockEntity;

/** Отображает реальные предметы брони, рюкзака и снаряжения прямо на 3D-стойке. */
public final class GearRackRenderer implements BlockEntityRenderer<GearRackBlockEntity> {
    public GearRackRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(GearRackBlockEntity rack, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (rack.isEmpty()) return;
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        Direction facing = rack.getBlockState().getValue(GearRackBlock.FACING);
        float yRot = switch (facing) {
            case SOUTH -> 0F;
            case WEST -> -90F;
            case EAST -> 90F;
            default -> 180F;
        };

        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yRot));

        // 0: Шлем / Противогаз / ПНВ на верхней подставке.
        renderSlot(itemRenderer, rack.getItem(GearRackBlockEntity.SLOT_HEAD),
                pose, buffers, packedLight, packedOverlay, 0.0F, 1.84F, 0.04F, 0.54F, 0F);
        // 1: Нагрудник / Химзащита / Рюкзак на плечевой перекладине.
        renderSlot(itemRenderer, rack.getItem(GearRackBlockEntity.SLOT_CHEST),
                pose, buffers, packedLight, packedOverlay, 0.0F, 1.32F, 0.07F, 0.62F, 0F);
        // 2: Штаны.
        renderSlot(itemRenderer, rack.getItem(GearRackBlockEntity.SLOT_LEGS),
                pose, buffers, packedLight, packedOverlay, 0.0F, 0.80F, 0.07F, 0.56F, 0F);
        // 3: Ботинки / Сапоги на нижней платформе.
        renderSlot(itemRenderer, rack.getItem(GearRackBlockEntity.SLOT_FEET),
                pose, buffers, packedLight, packedOverlay, 0.0F, 0.30F, 0.05F, 0.48F, 0F);
        // 4: Основное оружие / инструмент справа на креплении.
        renderSlot(itemRenderer, rack.getItem(GearRackBlockEntity.SLOT_WEAPON),
                pose, buffers, packedLight, packedOverlay, 0.34F, 0.92F, 0.02F, 0.54F, -12F);
        // 5: Дополнительный прибор слева.
        renderSlot(itemRenderer, rack.getItem(GearRackBlockEntity.SLOT_SIDE),
                pose, buffers, packedLight, packedOverlay, -0.34F, 1.05F, 0.02F, 0.46F, 10F);

        pose.popPose();
    }

    private static void renderSlot(ItemRenderer renderer, ItemStack stack, PoseStack pose,
                                   MultiBufferSource buffers, int light, int overlay,
                                   float x, float y, float z, float scale, float rollDeg) {
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(x, y, z);
        if (rollDeg != 0F) pose.mulPose(Axis.ZP.rotationDegrees(rollDeg));
        pose.scale(scale, scale, scale);
        renderer.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, null, 0);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(GearRackBlockEntity be) {
        return new AABB(be.getBlockPos()).expandTowards(0, 1.5, 0);
    }
}
