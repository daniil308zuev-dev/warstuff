package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import warstuff.block.WallReconMapBlock;
import warstuff.block.WallReconMapBlockEntity;
import warstuff.item.ReconNotes;
import warstuff.network.SurveyPayload;

/**
 * 3D-рендер панорамной настенной разведкарты прямо на стене штаба (4.2.0):
 * показывает изученный рельеф, значки объектов, зацепки и перекрестие выбранной цели.
 */
public final class WallReconMapRenderer implements BlockEntityRenderer<WallReconMapBlockEntity> {
    public WallReconMapRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(WallReconMapBlockEntity map, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = map.getBlockState().getValue(WallReconMapBlock.FACING);
        BlockPos pos = map.getBlockPos();
        ItemStack stack = map.boardStack();
        SurveyPayload survey = WallReconMapScreen.surveyFor(map.boardId());
        var bearing = ReconNotes.bearing(stack);
        int range = bearing == null ? 0 : bearing.range(ReconNotes.read(stack));
        ReconPaper paper = ReconPaper.getWall(pos.getX(), pos.getZ(), 2, survey, bearing, range);

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        float yRot = switch (facing) {
            case SOUTH -> 0F;
            case WEST -> -90F;
            case EAST -> 90F;
            default -> 180F; // NORTH
        };
        pose.mulPose(Axis.YP.rotationDegrees(yRot));
        // Выносим полотно чуть вперёд от настенной доски (z = -0.5 -> стена, +0.34 -> перед планкой).
        pose.translate(0.0, 0.0, -0.34);

        // Панорамный масштаб ~2.1 x 1.36 блока, идеально ложится поверх штабной стены.
        float scale = 2.10F / ReconPaper.W;
        pose.scale(scale, -scale, scale);
        pose.translate(-ReconPaper.CX, -ReconPaper.CZ, 0.0);

        WallReconMapScreen.drawWallSheet(pose, buffers, paper, stack, pos,
                map.hasTarget(), map.targetX(), map.targetZ(), -1, -1, packedLight, false);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(WallReconMapBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.5, 1.0, 1.5);
    }
}
