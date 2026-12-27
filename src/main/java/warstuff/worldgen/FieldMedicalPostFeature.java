package warstuff.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.WarStuff;
import warstuff.block.TentRoofBlock;
import warstuff.registry.WBlocks;

public final class FieldMedicalPostFeature extends SiteFeature {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/field_medical_post"));

    public FieldMedicalPostFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    Result tryPlace(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        Result check = CampsiteGround.prepare(level, origin);
        if (check != Result.OK) {
            return check;
        }

        float temperature = level.getBiome(origin).value().getBaseTemperature();
        Palette palette = temperature >= 1.0F
                ? new Palette(WBlocks.WTENTCANVAS_D.get(), WBlocks.WTENTROOF_D.get(),
                        WBlocks.DCAMONET.get(), WBlocks.WDSANDBAGS.get())
                : temperature <= 0.15F
                        ? new Palette(WBlocks.WTENTCANVAS_S.get(), WBlocks.WTENTROOF_S.get(),
                                WBlocks.SCAMONET.get(), WBlocks.WSSANDBAGS.get())
                        : new Palette(WBlocks.WTENTCANVAS_F.get(), WBlocks.WTENTROOF_F.get(),
                                WBlocks.FCAMONET.get(), WBlocks.WFSANDBAGS.get());
        // Прорехи и износ зависят от места, но не меняют последовательность генерации лута.
        boolean tornLeft = (origin.hashCode() & 1) == 0;
        buildTent(level, origin, palette, tornLeft);
        buildWard(level, origin);
        buildEvacuationBay(level, origin, palette, tornLeft);
        placeMedicalCase(level, origin, context.random());
        return Result.OK;
    }

    private static void buildTent(WorldGenLevel level, BlockPos origin, Palette palette, boolean tornLeft) {
        TentRoofBlock.RampProfile[] profiles = {
                TentRoofBlock.RampProfile.P1, TentRoofBlock.RampProfile.P2, TentRoofBlock.RampProfile.P3,
                TentRoofBlock.RampProfile.P3, TentRoofBlock.RampProfile.P2, TentRoofBlock.RampProfile.P1
        };
        BlockState canvas = palette.canvas().defaultBlockState();
        for (int x = -4; x <= 1; x++) {
            BlockState roof = palette.roof().defaultBlockState()
                    .setValue(TentRoofBlock.SIDE, x <= -2 ? TentRoofBlock.RampSide.EAST : TentRoofBlock.RampSide.WEST)
                    .setValue(TentRoofBlock.PROFILE, profiles[x + 4]);
            for (int z = -3; z <= 2; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                // Смена грунта на доски сама по себе не удаляет траву, попавшую на настил.
                clearPlants(level, pos);
                set(level, pos.below(), Blocks.SPRUCE_PLANKS.defaultBlockState());
                if (x != (tornLeft ? -2 : -3) || z > -2) {
                    set(level, pos.above(3), roof);
                }
                if (x == -4 || x == 1 || z == -3) {
                    set(level, pos, canvas);
                    if ((z == -3 && x == -2) || (x == 1 && z == -2)) {
                        set(level, pos.above(), Blocks.COBWEB.defaultBlockState());
                    } else if (!(x == -4 && z == 0 || z == -3 && x == -1)) {
                        set(level, pos.above(), canvas);
                    }
                    set(level, pos.above(2), Blocks.WHITE_WOOL.defaultBlockState());
                }
            }
        }
        buildFront(level, origin, palette);
    }

    private static void buildFront(WorldGenLevel level, BlockPos origin, Palette palette) {
        for (int y = 0; y <= 2; y++) {
            set(level, origin.offset(-4, y, 2), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            set(level, origin.offset(1, y, 2), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        }
        BlockState beam = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int x = -3; x <= 0; x++) {
            set(level, origin.offset(x, 2, 2), beam);
        }
        for (int x = -4; x <= 1; x++) {
            clearPlants(level, origin.offset(x, 0, 3));
        }
        set(level, origin.offset(-4, 0, 3), palette.sandbags().defaultBlockState());
        set(level, origin.offset(-3, 0, 2), palette.sandbags().defaultBlockState());
        set(level, origin.offset(-3, 1, 2), Blocks.COBWEB.defaultBlockState());
        set(level, origin.offset(-2, -1, 3), Blocks.PACKED_MUD.defaultBlockState());
        set(level, origin.offset(-1, -1, 3), Blocks.DIRT_PATH.defaultBlockState());
        set(level, origin.offset(0, -1, 3), Blocks.COARSE_DIRT.defaultBlockState());
        buildMedicalBanner(level, origin.offset(1, 2, 3));
    }

    private static void buildMedicalBanner(WorldGenLevel level, BlockPos bannerPos) {
        set(level, bannerPos, Blocks.WHITE_WALL_BANNER.defaultBlockState()
                .setValue(WallBannerBlock.FACING, Direction.SOUTH));
        if (level.getBlockEntity(bannerPos) instanceof BannerBlockEntity banner) {
            var patterns = level.registryAccess().registryOrThrow(Registries.BANNER_PATTERN);
            BannerPatternLayers layers = new BannerPatternLayers.Builder()
                    .add(patterns.getHolderOrThrow(BannerPatterns.STRIPE_CENTER), DyeColor.RED)
                    .add(patterns.getHolderOrThrow(BannerPatterns.STRIPE_MIDDLE), DyeColor.RED)
                    .build();
            banner.applyComponents(DataComponentMap.EMPTY,
                    DataComponentPatch.builder().set(DataComponents.BANNER_PATTERNS, layers).build());
        }
    }

    private static void buildWard(WorldGenLevel level, BlockPos origin) {
        // Две койки вдоль прохода. Головы примыкают к западной стене.
        BlockState bed = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.WEST);
        for (int z : new int[]{-2, 0}) {
            set(level, origin.offset(-3, 0, z), bed.setValue(BedBlock.PART, BedPart.HEAD));
            set(level, origin.offset(-2, 0, z), bed.setValue(BedBlock.PART, BedPart.FOOT));
        }
        // Сплошное основание не даёт игре поставить проснувшегося игрока внутрь ширмы.
        BlockState screen = Blocks.BIRCH_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.SOUTH).setValue(TrapDoorBlock.OPEN, true);
        for (int x = -3; x <= -2; x++) {
            set(level, origin.offset(x, 0, -1), Blocks.WHITE_WOOL.defaultBlockState());
            set(level, origin.offset(x, 1, -1), screen);
        }
        // Перевязочный стол с чашей и белой салфеткой под фонарём.
        set(level, origin.offset(0, 0, -2), Blocks.STRIPPED_BIRCH_WOOD.defaultBlockState());
        set(level, origin.offset(0, 1, -2), Blocks.FLOWER_POT.defaultBlockState());
        set(level, origin.offset(0, 0, -1), Blocks.SPRUCE_PLANKS.defaultBlockState());
        set(level, origin.offset(0, 1, -1), Blocks.WHITE_CARPET.defaultBlockState());
        set(level, origin.offset(0, 2, -1), Blocks.LANTERN.defaultBlockState()
                .setValue(LanternBlock.HANGING, true));
    }

    private static void buildEvacuationBay(WorldGenLevel level, BlockPos origin, Palette palette, boolean tornLeft) {
        // Стойки вынесены за ручки носилок, чтобы ограда не примыкала к ним.
        for (int x = 2; x <= 4; x++) {
            for (int z = -3; z <= 2; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                clearPlants(level, pos);
                boolean torn = z == (tornLeft ? 2 : -3) && x < 4;
                if (!torn) {
                    set(level, pos.above(2), palette.net().defaultBlockState());
                }
                if (x == 4 && (z == -3 || z == 2)) {
                    set(level, pos, Blocks.SPRUCE_FENCE.defaultBlockState());
                    set(level, pos.above(), Blocks.SPRUCE_FENCE.defaultBlockState());
                }
            }
        }
        set(level, origin.offset(2, 0, -2), palette.sandbags().defaultBlockState());
        set(level, origin.offset(2, 1, -2), Blocks.COBWEB.defaultBlockState());
        for (int z = -1; z <= 0; z++) {
            Direction end = z == -1 ? Direction.NORTH : Direction.SOUTH;
            BlockPos cot = origin.offset(3, 0, z);
            set(level, cot, Blocks.SPRUCE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.HALF, Half.TOP).setValue(StairBlock.FACING, end));
            set(level, cot.above(), Blocks.WHITE_CARPET.defaultBlockState());
            set(level, cot.relative(end), Blocks.OAK_FENCE_GATE.defaultBlockState()
                    .setValue(FenceGateBlock.FACING, end.getOpposite()).setValue(FenceGateBlock.OPEN, true));
        }
        clearPlants(level, origin.offset(3, 0, 3));
        for (int z = 2; z <= 3; z++) {
            set(level, origin.offset(3, -1, z), Blocks.DIRT_PATH.defaultBlockState());
        }
        set(level, origin.offset(2, -1, 2), Blocks.COARSE_DIRT.defaultBlockState());
        set(level, origin.offset(2, 0, 2), Blocks.WHITE_CARPET.defaultBlockState());
    }

    /** Весь объём уже проверен в CampsiteGround.prepare до начала строительства. */
    private static void clearPlants(WorldGenLevel level, BlockPos pos) {
        for (int y = 1; y >= 0; y--) {
            BlockPos cell = pos.above(y);
            if (!level.isEmptyBlock(cell)) {
                set(level, cell, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static void placeMedicalCase(WorldGenLevel level, BlockPos chestPos, RandomSource random) {
        set(level, chestPos, Style.MEDICAL.facing(Direction.SOUTH));
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest) {
            chest.setLootTable(LOOT, random.nextLong());
            chest.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
                    .set(DataComponents.CUSTOM_NAME, Component.translatable("container.warstuff.field_medical_post"))
                    .build());
        }
    }

    private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    private record Palette(Block canvas, Block roof, Block net, Block sandbags) {}
}
