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
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;

public final class SupplyPostFeature extends SiteFeature {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/supply_post"));

    public SupplyPostFeature(Codec<NoneFeatureConfiguration> codec) {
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
        BlockState net = (temperature >= 1.0F ? WBlocks.DCAMONET
                : temperature <= 0.15F ? WBlocks.SCAMONET : WBlocks.FCAMONET).get().defaultBlockState();
        BlockState bags = (temperature >= 1.0F ? WBlocks.WDSANDBAGS
                : temperature <= 0.15F ? WBlocks.WSSANDBAGS : WBlocks.WFSANDBAGS).get().defaultBlockState();
        // Вариант износа зависит от места и не расходует случайные числа из генератора лута.
        boolean wornLeft = (origin.hashCode() & 1) == 0;
        buildYard(level, origin, bags, wornLeft);
        buildHoist(level, origin, net, wornLeft);
        buildLoadingBay(level, origin, net, bags, wornLeft);
        placeCargo(level, origin.offset(2, 1, -2), context.random());
        return Result.OK;
    }

    private static void buildYard(WorldGenLevel level, BlockPos origin, BlockState bags, boolean wornLeft) {
        // CampsiteGround уже проверил участок. Убираем обе половины высокой травы до замены грунта.
        for (int x = -4; x <= 4; x++) {
            for (int z = -3; z <= 3; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                for (int y = 1; y >= 0; y--) {
                    if (!level.isEmptyBlock(pos.above(y))) {
                        set(level, pos.above(y), Blocks.AIR.defaultBlockState());
                    }
                }
                if (x != -4 && x != 4 && z != -3) {
                    set(level, pos.below(), yardFloor(x, z, wornLeft).defaultBlockState());
                }
            }
        }
        BlockState wall = WBlocks.WREINFORCEDSTONE.get().defaultBlockState();
        for (int x = -4; x <= 4; x++) {
            if (x != -1 && x != 4) {
                set(level, origin.offset(x, 0, -3), wall);
            }
        }
        for (int z = -2; z <= 0; z++) {
            set(level, origin.offset(-4, 0, z), wall);
        }
        set(level, origin.offset(-4, 1, -2), bags);
        set(level, origin.offset(-3, 1, -3), bags);
        set(level, origin.offset(-2, 1, -3), bags);
        set(level, origin.offset(-2, 0, 3), WBlocks.WKEEPCLEAR1.get().defaultBlockState());
        set(level, origin.offset(2, 0, 3), WBlocks.WKEEPCLEAR2.get().defaultBlockState());
    }

    private static Block yardFloor(int x, int z, boolean wornLeft) {
        if (z > 0) {
            if (Math.abs(x) == 1) {
                return z == 1 ? Blocks.DIRT_PATH : Blocks.MUD;
            }
            return x == 0 ? Blocks.PACKED_MUD : Blocks.COARSE_DIRT;
        }
        if (x < -1) {
            return Blocks.COARSE_DIRT;
        }
        if ((x == 2 && z == -1) || (x == (wornLeft ? 0 : 3) && z == 0)) {
            return Blocks.CRACKED_STONE_BRICKS;
        }
        return Blocks.STONE_BRICKS;
    }

    private static void buildHoist(WorldGenLevel level, BlockPos origin, BlockState net, boolean wornLeft) {
        // Консоль над разгрузкой. Шкив и цепь висят над пустой частью поддона.
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        set(level, origin.offset(-4, 0, 1), WBlocks.WREINFORCEDSTONE.get().defaultBlockState());
        set(level, origin.offset(-4, 1, 1), post);
        set(level, origin.offset(-4, 2, 1), post);
        BlockState beam = post.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        set(level, origin.offset(-4, 3, 1), beam);
        set(level, origin.offset(-3, 3, 1), beam);
        set(level, origin.offset(-2, 3, 1), WBlocks.WKEEPCLEAR1.get().defaultBlockState());
        set(level, origin.offset(-3, 2, 1), Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(StairBlock.HALF, Half.TOP).setValue(StairBlock.FACING, Direction.WEST));
        set(level, origin.offset(-2, 2, 1), Blocks.GRINDSTONE.defaultBlockState()
                .setValue(GrindstoneBlock.FACE, AttachFace.CEILING).setValue(GrindstoneBlock.FACING, Direction.EAST));
        set(level, origin.offset(-2, 1, 1), Blocks.CHAIN.defaultBlockState());

        // Свёрнутый брезент, брошенная обрешётка и сорванная упаковка.
        BlockState base = post.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        set(level, origin.offset(-3, 0, -2), base);
        set(level, origin.offset(-2, 0, -2), base);
        set(level, origin.offset(-3, 1, -2), net);
        set(level, origin.offset(-2, 1, -2), Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
        set(level, origin.offset(-3, 0, -1), Blocks.SPRUCE_SLAB.defaultBlockState());
        BlockState slat = Blocks.OAK_TRAPDOOR.defaultBlockState();
        set(level, origin.offset(-2, 0, 1), slat);
        set(level, origin.offset(-2, 0, 0), slat);
        set(level, origin.offset(-3, 0, 0), slat.setValue(TrapDoorBlock.FACING, Direction.EAST));
        set(level, origin.offset(-3, 0, 1), Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
        set(level, origin.offset(wornLeft ? -3 : -2, 0, 2), slat.setValue(TrapDoorBlock.FACING, Direction.WEST));
        set(level, origin.offset(-4, 1, -1), Blocks.COBWEB.defaultBlockState());
    }

    private static void buildLoadingBay(WorldGenLevel level, BlockPos origin, BlockState net,
                                        BlockState bags, boolean wornLeft) {
        // Переднюю опору отвели от середины въезда. Две центральные полосы прохода свободны.
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        for (int x : new int[]{-1, 4}) {
            for (int z : new int[]{-3, 0}) {
                set(level, origin.offset(x, 0, z), WBlocks.WREINFORCEDSTONE.get().defaultBlockState());
                set(level, origin.offset(x, 1, z), Blocks.SPRUCE_FENCE.defaultBlockState());
            }
        }
        BlockState beam = post.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState lintel = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int x = -1; x <= 4; x++) {
            set(level, origin.offset(x, 2, -3), beam);
            set(level, origin.offset(x, 2, 0), x == -1 || x >= 3 ? beam : lintel);
            for (int z = -3; z <= 0; z++) {
                boolean tornFront = z >= -1 && (x == -1 || x == (wornLeft ? 1 : 2));
                if (tornFront || (x == 4 && z == -2)) {
                    continue;
                }
                set(level, origin.offset(x, 3, z), net);
            }
        }
        set(level, origin.offset(3, 1, 0), Blocks.LANTERN.defaultBlockState()
                .setValue(LanternBlock.HANGING, true));
        set(level, origin.offset(-1, 1, -2), Blocks.COBWEB.defaultBlockState());
        for (int x = 1; x <= 3; x++) {
            set(level, origin.offset(x, 1, -3), net);
        }
        set(level, origin.offset(4, 0, -2), bags);
        set(level, origin.offset(4, 0, -1), bags);
        set(level, origin.offset(4, 1, -2), bags);

        // На торцах настила остаются открытые пазы для вил погрузчика.
        BlockState deck = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP);
        set(level, origin.offset(1, 0, -2), deck.setValue(StairBlock.FACING, Direction.WEST));
        set(level, origin.offset(2, 0, -2), lintel);
        set(level, origin.offset(3, 0, -2), deck.setValue(StairBlock.FACING, Direction.EAST));
        set(level, origin.offset(1, 1, -2), Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
        BlockState panel = Blocks.SPRUCE_TRAPDOOR.defaultBlockState();
        set(level, origin.offset(3, 1, -2), panel.setValue(TrapDoorBlock.OPEN, true)
                .setValue(TrapDoorBlock.FACING, Direction.SOUTH));
        set(level, origin.offset(3, 0, 1), panel);
    }

    private static void placeCargo(WorldGenLevel level, BlockPos chestPos, RandomSource random) {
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
