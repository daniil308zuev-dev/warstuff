package warstuff.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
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
import warstuff.item.KeycardItem.Tier;
import warstuff.block.wSupplyCrateBlock;
import warstuff.block.wSupplyCrateBlockEntity;

/** Крышка на задней петле. Корпус ящика остаётся частью модели чанка. */
public final class SupplyCrateRenderer implements BlockEntityRenderer<wSupplyCrateBlockEntity> {
    public static final ModelResourceLocation LID_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "block/wsupplycrate_lid"));
    public static final ModelResourceLocation CLOSED_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "block/wsupplycrate"));
    private static final EnumMap<wSupplyCrateBlock.Style, ModelResourceLocation> LIDS =
            new EnumMap<>(wSupplyCrateBlock.Style.class);

    private static final EnumMap<Tier, ModelResourceLocation> READERS = new EnumMap<>(Tier.class);
    private static final ModelResourceLocation BOLT = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "block/card_bolt"));
    private static final ModelResourceLocation OPEN_READER = reader("open");

    private static ModelResourceLocation reader(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                WarStuff.MOD_ID, "block/card_reader_" + name));
    }

    static {
        for (Tier tier : Tier.values()) READERS.put(tier, reader(tier.name));
        for (var style : wSupplyCrateBlock.Style.values()) {
            LIDS.put(style, style == wSupplyCrateBlock.Style.AIRDROP ? LID_MODEL : ModelResourceLocation.standalone(
                    ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "block/" + style.getSerializedName() + "_case_lid")));
        }
    }

    public static void registerModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        LIDS.values().forEach(event::register);
        event.register(CLOSED_MODEL);
        READERS.values().forEach(event::register);
        event.register(OPEN_READER);
        event.register(BOLT);
    }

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
        var style = state.getValue(wSupplyCrateBlock.STYLE);
        boolean compact = style != wSupplyCrateBlock.Style.AIRDROP;
        float hinge = (compact ? 8F : 13F) / 16;
        float depth = compact ? 15F / 16 : 1F;
        float remaining = 1.0F - crate.getOpenNess(partialTick);
        float angle = (compact ? 83F : 95F) * (1.0F - remaining * remaining * remaining);
        Level level = crate.getLevel();
        if (level != null) {
            light = LevelRenderer.getLightColor(level, crate.getBlockPos().above());
        }

        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(turn));
        poses.translate(-0.5, hinge, depth - 0.5);
        if (crate.tier() != null) {
            poses.pushPose();
            poses.translate(0, -hinge, -depth);
            var reader = crate.locked() ? READERS.get(crate.tier()) : OPEN_READER;
            renderPart(this.blockRenderer, reader, state, poses, buffer,
                    net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, overlay);
            float extension = crate.boltExtension(partialTick);
            if (extension > 0) {
                poses.translate(0, (extension - 1F) * 2F / 16F, 0);
                renderPart(this.blockRenderer, BOLT, state, poses, buffer, light, overlay);
            }
            poses.popPose();
        }
        poses.mulPose(Axis.XP.rotationDegrees(angle));
        poses.translate(0, -hinge, -depth);
        ModelResourceLocation lid = LIDS.get(style);
        renderPart(this.blockRenderer, lid, state, poses, buffer, light, overlay);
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
