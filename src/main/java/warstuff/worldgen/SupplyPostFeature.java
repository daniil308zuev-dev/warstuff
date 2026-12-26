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
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;

public final class SupplyPostFeature extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/supply_post"));

    public SupplyPostFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (!CampsiteGround.isClear(level, origin)) {
            return false;
        }
        float temperature = level.getBiome(origin).value().getBaseTemperature();
        BlockState net = (temperature >= 1.0F ? WBlocks.DCAMONET
                : temperature <= 0.15F ? WBlocks.SCAMONET : WBlocks.FCAMONET).get().defaultBlockState();
        BlockState bags = (temperature >= 1.0F ? WBlocks.WDSANDBAGS
                : temperature <= 0.15F ? WBlocks.WSSANDBAGS : WBlocks.WFSANDBAGS).get().defaultBlockState();
        buildYard(level, origin, bags);
        buildLoadingBay(level, origin, net, context.random());
        return true;
    }

    private static void buildYard(WorldGenLevel level, BlockPos origin, BlockState bags) {
        BlockState wall = WBlocks.WREINFORCEDSTONE.get().defaultBlockState();
        // Плиты у въезда переходят в утоптанный открытый двор.
        for (int z = -2; z <= 3; z++) {
            for (int x = -3; x <= 3; x++) {
                BlockState floor = x >= -1 && (x <= 1 || z <= 0)
                        ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
                set(level, origin.offset(x, -1, z), floor);
                BlockPos surface = origin.offset(x, 0, z);
                if (!level.getBlockState(surface).isAir()) {
                    set(level, surface, Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (int x = -4; x <= 4; x++) {
            set(level, origin.offset(x, 0, -3), wall);
        }
        for (int z = -2; z <= 1; z++) {
            set(level, origin.offset(-4, 0, z), z == 0 ? bags : wall);
        }
        set(level, origin.offset(-4, 1, -2), bags);
        set(level, origin.offset(-4, 1, -1), bags);
        set(level, origin.offset(-3, 1, -3), bags);
        set(level, origin.offset(-2, 1, -3), bags);
        set(level, origin.offset(-2, 0, 3), WBlocks.WKEEPCLEAR1.get().defaultBlockState());
        set(level, origin.offset(2, 0, 3), WBlocks.WKEEPCLEAR2.get().defaultBlockState());

        // Деревянный поддон с грузом у левой стены, оставшийся без одной доски.
        BlockState pallet = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        set(level, origin.offset(-3, 0, -1), pallet);
        set(level, origin.offset(-2, 0, -1), pallet);
        set(level, origin.offset(-3, 0, 0), pallet);
        set(level, origin.offset(-3, 1, -1), Blocks.SPRUCE_SLAB.defaultBlockState());
    }

    private static void buildLoadingBay(WorldGenLevel level, BlockPos origin, BlockState net, RandomSource random) {
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        for (int x : new int[]{0, 4}) {
            for (int z : new int[]{-3, 0}) {
                for (int y = 0; y <= 2; y++) {
                    set(level, origin.offset(x, y, z), post);
                }
            }
        }
        BlockState beam = post.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int x = 0; x <= 4; x++) {
            for (int z = -3; z <= 0; z++) {
                if (!(x == 3 && z == -1)) {
                    set(level, origin.offset(x, 3, z), net);
                }
            }
            set(level, origin.offset(x, 2, -3), beam);
            set(level, origin.offset(x, 2, 0), beam);
        }
        set(level, origin.offset(3, 1, 0), Blocks.LANTERN.defaultBlockState()
                .setValue(LanternBlock.HANGING, true));
        set(level, origin.offset(2, 0, -2), Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
        set(level, origin.offset(3, 0, -2), Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
        set(level, origin.offset(3, 1, -2), Blocks.SPRUCE_SLAB.defaultBlockState());
        // Поддон под навесом оставляет свободным погрузочный проход.
        set(level, origin.offset(1, 0, -2), Blocks.SPRUCE_SLAB.defaultBlockState());
        BlockPos chestPos = origin.offset(2, 1, -2);
        set(level, chestPos, Style.CARGO.facing(Direction.SOUTH));
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest) {
            chest.setLootTable(LOOT, random.nextLong());
            chest.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
                    .set(DataComponents.CUSTOM_NAME, Component.translatable("container.warstuff.supply_post"))
                    .build());
        }
    }

    private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }
}
