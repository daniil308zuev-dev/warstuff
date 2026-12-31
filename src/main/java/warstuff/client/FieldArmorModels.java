package warstuff.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import warstuff.WarStuff;
import warstuff.registry.WItems;

/** Дополнительная геометрия на ванильных точках крепления брони. */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class FieldArmorModels {
    private static final ModelLayerLocation OUTER = layer("outer");
    private static final ModelLayerLocation LEGGINGS = layer("leggings");
    private static final ModelLayerLocation MASK = layer("mask");
    private static final ModelLayerLocation NVG = layer("nvg");
    private static HumanoidModel<LivingEntity> gogglesModel;
    private static HumanoidModel<LivingEntity> outerModel;
    private static HumanoidModel<LivingEntity> leggingsModel;
    private static HumanoidModel<LivingEntity> maskModel;

    private FieldArmorModels() {
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(OUTER, FieldArmorModels::outerLayer);
        event.registerLayerDefinition(LEGGINGS, FieldArmorModels::leggingsLayer);
        event.registerLayerDefinition(MASK, FieldArmorModels::maskLayer);
        event.registerLayerDefinition(NVG, NightVisionModel::layer);
    }

    @SubscribeEvent
    public static void bakeArmor(EntityRenderersEvent.AddLayers event) {
        // Этот этап повторяется при перезагрузке ресурсов клиента.
        outerModel = new HumanoidModel<>(event.getContext().bakeLayer(OUTER));
        leggingsModel = new HumanoidModel<>(event.getContext().bakeLayer(LEGGINGS));
        maskModel = new HumanoidModel<>(event.getContext().bakeLayer(MASK));
        gogglesModel = new HumanoidModel<>(event.getContext().bakeLayer(NVG));
    }

    @SubscribeEvent
    public static void registerArmor(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack,
                    EquipmentSlot slot, HumanoidModel<?> original) {
                // NeoForge переносит позу и видимость частей только текущего слота.
                if (stack.is(WItems.NIGHT_VISION.get()) && gogglesModel != null) {
                    NightVisionModel.pose(gogglesModel, wearer, stack);
                    return gogglesModel;
                }
                HumanoidModel<?> model = stack.is(WItems.GAS_MASK.get()) ? maskModel
                        : slot == EquipmentSlot.LEGS ? leggingsModel : outerModel;
                return model == null ? original : model;
            }
        }, WItems.WF_HELMET.get(), WItems.WF_BODY.get(), WItems.WF_LEGS.get(), WItems.WF_BOOTS.get(),
                WItems.WD_HELMET.get(), WItems.WD_BODY.get(), WItems.WD_LEGS.get(), WItems.WD_BOOTS.get(),
                WItems.WS_HELMET.get(), WItems.WS_BODY.get(), WItems.WS_LEGS.get(), WItems.WS_BOOTS.get(),
                WItems.HAZMAT_BODY.get(), WItems.HAZMAT_LEGS.get(), WItems.HAZMAT_BOOTS.get(),
                WItems.GAS_MASK.get(), WItems.NIGHT_VISION.get());
    }

    private static ModelLayerLocation layer(String part) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "field_armor"), part);
    }

    private static MeshDefinition mesh(float inflation) {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(inflation), 0);
        // Область UV ванильной накладки шлема занята дополнительными деталями.
        mesh.getRoot().addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        return mesh;
    }

    private static LayerDefinition outerLayer() {
        MeshDefinition mesh = mesh(1);
        var root = mesh.getRoot();
        root.getChild("head").addOrReplaceChild("helmet_fittings", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4.5F, -6.85F, -6.1F, 9, 1, 3, new CubeDeformation(.18F))
                .texOffs(32, 4).addBox(-5.45F, -5.65F, -1.5F, 1, 3, 4)
                .texOffs(32, 4).mirror().addBox(4.45F, -5.65F, -1.5F, 1, 3, 4), PartPose.ZERO);
        root.getChild("body").addOrReplaceChild("vest_fittings", CubeListBuilder.create()
                .texOffs(42, 4).addBox(-3, 1.55F, -3.72F, 6, 5, 1)
                .texOffs(42, 4).addBox(-3, 1.8F, 2.65F, 6, 5, 1)
                .texOffs(32, 11).addBox(-3.32F, 6.85F, -4.4F, 3, 3, 2)
                .texOffs(32, 11).mirror().addBox(.32F, 6.85F, -4.4F, 3, 3, 2), PartPose.ZERO);
        // Лицевая и задняя грани наплечника должны выступать над рукавом.
        CubeDeformation shoulder = new CubeDeformation(.8F, .7F, 1.15F);
        root.getChild("right_arm").addOrReplaceChild("shoulder_pad", CubeListBuilder.create().texOffs(48, 10)
                .addBox(-3.45F, -2.45F, -2, 4, 2, 4, shoulder), PartPose.ZERO);
        root.getChild("left_arm").addOrReplaceChild("shoulder_pad", CubeListBuilder.create().texOffs(48, 10).mirror()
                .addBox(-.55F, -2.45F, -2, 4, 2, 4, shoulder), PartPose.ZERO);
        for (String leg : new String[]{"right_leg", "left_leg"}) {
            root.getChild(leg).addOrReplaceChild("boot_cap", CubeListBuilder.create().texOffs(48, 10)
                    .addBox(-2, 9.65F, -3.1F, 4, 2, 4, new CubeDeformation(.8F)), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static LayerDefinition leggingsLayer() {
        MeshDefinition mesh = mesh(.5F);
        var root = mesh.getRoot();
        root.getChild("right_leg").addOrReplaceChild("leg_fittings", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-2, 5.7F, -3.25F, 4, 3, 1)
                .texOffs(44, 0).addBox(-3.1F, 2.4F, -.65F, 2, 3, 2), PartPose.ZERO);
        root.getChild("left_leg").addOrReplaceChild("leg_fittings", CubeListBuilder.create().mirror()
                .texOffs(32, 0).addBox(-2, 5.7F, -3.25F, 4, 3, 1)
                .texOffs(44, 0).addBox(1.1F, 2.4F, -.65F, 2, 3, 2), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static LayerDefinition maskLayer() {
        MeshDefinition mesh = mesh(.65F);
        mesh.getRoot().getChild("head").addOrReplaceChild("mask_fittings", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-2.9F, -5.55F, -5.3F, 2, 2, 1, new CubeDeformation(.25F))
                .texOffs(32, 0).mirror().addBox(.9F, -5.55F, -5.3F, 2, 2, 1, new CubeDeformation(.25F))
                .mirror(false).texOffs(40, 0).addBox(-3, -3.5F, -5.95F, 6, 3, 2)
                .texOffs(32, 5).addBox(-1.5F, -2.55F, -7.1F, 3, 2, 2, new CubeDeformation(.15F))
                .texOffs(44, 6).addBox(-1.5F, -2.55F, -7.55F, 3, 2, 1), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }
}
