package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;
import warstuff.WarStuff;
import warstuff.block.wSupplyCrateBlock;
import warstuff.block.wSupplyCrateBlockEntity;

/** Крышка на задней петле. Корпус ящика остаётся частью модели чанка. */
public final class SupplyCrateRenderer implements BlockEntityRenderer<wSupplyCrateBlockEntity> {
    public static final ModelResourceLocation LID_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "block/wsupplycrate_lid"));
    public static final ModelResourceLocation CLOSED_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "block/wsupplycrate"));
    private static final float HINGE_HEIGHT = 13.0F / 16.0F;
    private final BlockRenderDispatcher blockRenderer;

    public SupplyCrateRenderer(BlockEntityRendererProvider.Context context) {
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(wSupplyCrateBlockEntity crate, float partialTick, PoseStack poses,
            MultiBufferSource buffer, int light, int overlay) {
        BlockState state = crate.getBlockState();
        Direction facing = state.getValue(wSupplyCrateBlock.FACING);
        float turn = facing.getAxis().isHorizontal() ? 180.0F - facing.toYRot() : 0.0F;
        float remaining = 1.0F - crate.getOpenNess(partialTick);
        float angle = 95.0F * (1.0F - remaining * remaining * remaining);
        Level level = crate.getLevel();
        if (level != null) {
            light = LevelRenderer.getLightColor(level, crate.getBlockPos().above());
        }

        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(turn));
        poses.translate(-0.5, HINGE_HEIGHT, 0.5);
        poses.mulPose(Axis.XP.rotationDegrees(angle));
        poses.translate(0, -HINGE_HEIGHT, -1);
        renderPart(this.blockRenderer, LID_MODEL, state, poses, buffer, light, overlay);
        poses.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(wSupplyCrateBlockEntity crate) {
        return new AABB(crate.getBlockPos()).inflate(0.3125, 0, 0.3125).expandTowards(0, 1, 0);
    }

    static void renderPart(BlockRenderDispatcher renderer, ModelResourceLocation id, BlockState state,
            PoseStack poses, MultiBufferSource buffer, int light, int overlay) {
        BakedModel model = renderer.getBlockModelShaper().getModelManager().getModel(id);
        renderer.getModelRenderer().renderModel(poses.last(), buffer.getBuffer(Sheets.solidBlockSheet()),
                state, model, 1.0F, 1.0F, 1.0F, light, overlay, ModelData.EMPTY, RenderType.solid());
    }
}
