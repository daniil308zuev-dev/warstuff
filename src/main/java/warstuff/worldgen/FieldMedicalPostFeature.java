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
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.WarStuff;
import warstuff.block.TentRoofBlock;
import warstuff.registry.WBlocks;

public final class FieldMedicalPostFeature extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/field_medical_post"));

    public FieldMedicalPostFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (origin.getY() <= level.getMinBuildHeight() || origin.getY() + 3 >= level.getMaxBuildHeight()) {
            return false;
        }
        var biome = level.getBiome(origin);
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)
                || !hasRoom(level, origin)) {
            return false;
        }

        float temperature = biome.value().getBaseTemperature();
        Palette palette = temperature >= 1.0F
                ? new Palette(WBlocks.WTENTCANVAS_D.get(), WBlocks.WTENTROOF_D.get(),
                        WBlocks.DCAMONET.get(), WBlocks.WDSANDBAGS.get())
                : temperature <= 0.15F
                        ? new Palette(WBlocks.WTENTCANVAS_S.get(), WBlocks.WTENTROOF_S.get(),
                                WBlocks.SCAMONET.get(), WBlocks.WSSANDBAGS.get())
                        : new Palette(WBlocks.WTENTCANVAS_F.get(), WBlocks.WTENTROOF_F.get(),
                                WBlocks.FCAMONET.get(), WBlocks.WFSANDBAGS.get());
        buildTent(level, origin, palette);
        buildStore(level, origin, palette, context.random());
        return true;
    }

    private static boolean hasRoom(WorldGenLevel level, BlockPos origin) {
        for (BlockPos ground : BlockPos.betweenClosed(origin.offset(-4, -1, -3), origin.offset(4, -1, 3))) {
            BlockState base = level.getBlockState(ground);
            if (!base.getFluidState().isEmpty()
                    || !(base.is(BlockTags.DIRT) || base.is(BlockTags.SAND) || base.is(Blocks.STONE)
                    || base.is(Blocks.GRAVEL) || base.is(Blocks.SANDSTONE) || base.is(Blocks.RED_SANDSTONE)
                    || base.is(Blocks.TERRACOTTA) || base.is(Blocks.SNOW_BLOCK) || base.is(Blocks.MUD))) {
                return false;
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, 0, -3), origin.offset(4, 3, 3))) {
            BlockState state = level.getBlockState(pos);
            if (!state.canBeReplaced() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) {
                return false;
            }
        }
        return true;
    }

    private static void buildTent(WorldGenLevel level, BlockPos origin, Palette palette) {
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
                set(level, origin.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
                // Под козырьком оставлен открытый вход, прореха находится у задней стены.
                if (!(x == -2 && z <= -2)) {
                    set(level, origin.offset(x, 2, z), roof);
                }
                if (x == -4 || x == 1 || z == -3) {
                    set(level, origin.offset(x, 0, z), canvas);
                    if (!(z == -3 && (x == -3 || x == -2))) {
                        set(level, origin.offset(x, 1, z), canvas);
                    }
                }
            }
        }
        BlockState bed = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        for (int x : new int[]{-3, -1}) {
            set(level, origin.offset(x, 0, -1), bed.setValue(BedBlock.PART, BedPart.FOOT));
            set(level, origin.offset(x, 0, -2), bed.setValue(BedBlock.PART, BedPart.HEAD));
        }
        set(level, origin.offset(-4, 1, 2), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        set(level, origin.offset(1, 1, 2), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        set(level, origin.offset(-4, 0, 3), palette.sandbags().defaultBlockState());
        set(level, origin.offset(-3, 0, 1), Blocks.WHITE_CARPET.defaultBlockState());
        set(level, origin.offset(-1, 0, 1), Blocks.WHITE_CARPET.defaultBlockState());
        set(level, origin.offset(0, 0, -1), Blocks.SPRUCE_SLAB.defaultBlockState());
        set(level, origin.offset(0, 1, -1), Blocks.LANTERN.defaultBlockState()
                .setValue(LanternBlock.HANGING, true));
        set(level, origin.offset(-3, 1, -3), Blocks.COBWEB.defaultBlockState());
        BlockPos bannerPos = origin.offset(1, 1, 3);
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

    private static void buildStore(WorldGenLevel level, BlockPos origin, Palette palette, RandomSource random) {
        for (int x = 2; x <= 4; x++) {
            for (int z = -2; z <= 0; z++) {
                set(level, origin.offset(x, 2, z), palette.net().defaultBlockState());
                if (x != 3 && z != -1) {
                    set(level, origin.offset(x, 0, z), Blocks.SPRUCE_FENCE.defaultBlockState());
                    set(level, origin.offset(x, 1, z), Blocks.SPRUCE_FENCE.defaultBlockState());
                }
            }
        }
        set(level, origin.offset(4, 0, -1), Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
        set(level, origin.offset(2, 0, -1), palette.sandbags().defaultBlockState());
        set(level, origin.offset(3, -1, 0), Blocks.SPRUCE_PLANKS.defaultBlockState());
        BlockPos chestPos = origin.offset(3, 0, -1);
        set(level, chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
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
