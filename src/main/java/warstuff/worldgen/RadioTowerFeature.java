package warstuff.worldgen;

import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.RadioStationBlock;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;

/** Заброшенная радиовышка с аппаратной и площадкой обслуживания. */
public final class RadioTowerFeature extends SiteFeature {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/radio_tower"));
    private static final BlockPos CHEST = new BlockPos(2, 1, -2);
    private static final int TIP_HEIGHT = 19;
    private static final int PLATFORM_HEIGHT = 14;
    private static final Map<Direction, BooleanProperty> BAR_SIDES = Map.of(
            Direction.NORTH, IronBarsBlock.NORTH, Direction.SOUTH, IronBarsBlock.SOUTH,
            Direction.WEST, IronBarsBlock.WEST, Direction.EAST, IronBarsBlock.EAST);

    public RadioTowerFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    Result tryPlace(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (!CampsiteGround.isLandBiome(level, origin)) {
            return Result.BIOME;
        }

        Rotation rotation = Rotation.getRandom(context.random());
        Map<BlockPos, BlockState> floor = floor();
        Map<BlockPos, Integer> surfaces = new LinkedHashMap<>();
        int highest = Integer.MIN_VALUE;
        int lowest = Integer.MAX_VALUE;
        for (BlockPos local : floor.keySet()) {
            BlockPos column = origin.offset(local.rotate(rotation));
            int surface = surface(level, column);
            if (surface <= level.getMinBuildHeight()
                    || !CampsiteGround.isNaturalBase(level.getBlockState(column.atY(surface - 1)))) {
                return Result.GROUND;
            }
            surfaces.put(local, surface);
            highest = Math.max(highest, surface);
            lowest = Math.min(lowest, surface);
        }
        if (highest - lowest > 3 || highest + TIP_HEIGHT >= level.getMaxBuildHeight()) {
            return Result.SLOPE;
        }

        // Оставляем свободный подход с естественного грунта к площадке перед аппаратной.
        BlockPos approach = origin.offset(new BlockPos(2, 0, 5).rotate(rotation));
        int approachY = surface(level, approach);
        if (Math.abs(approachY - highest) > 1 || approachY <= level.getMinBuildHeight()
                || !CampsiteGround.isNaturalBase(level.getBlockState(approach.atY(approachY - 1)))
                || !isFree(level, approach.atY(approachY)) || !isFree(level, approach.atY(approachY + 1))) {
            return Result.ENTRANCE;
        }

        BlockPos base = origin.atY(highest);
        Map<BlockPos, BlockState> placement = new LinkedHashMap<>();
        for (var entry : floor.entrySet()) {
            BlockPos column = base.offset(entry.getKey().rotate(rotation));
            int surface = surfaces.get(entry.getKey());
            for (int y = surface; y <= highest + 1; y++) {
                BlockPos pos = column.atY(y);
                if (!isFree(level, pos)) {
                    return Result.SUPPORT;
                }
                BlockState state = y < highest ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
                placement.put(pos, state);
            }
            placement.put(column.below(), entry.getValue());
        }

        // На перепаде в один блок верх ступени всегда обращён к более высокой стороне.
        if (approachY != highest) {
            boolean uphill = approachY < highest;
            BlockPos edge = base.offset(new BlockPos(2, uphill ? -1 : 0, uphill ? 4 : 5).rotate(rotation));
            placement.put(edge, Blocks.ANDESITE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, rotation.rotate(uphill ? Direction.NORTH : Direction.SOUTH)));
        }

        Map<BlockPos, BlockState> parts = new LinkedHashMap<>();
        equipmentHut(parts);
        mast(parts);
        feeder(parts);
        for (var entry : parts.entrySet()) {
            BlockPos local = entry.getKey();
            BlockPos pos = base.offset(local.rotate(rotation));
            if (!isFree(level, pos)) {
                return Result.BLOCKED;
            }
            placement.put(pos, connectBars(parts, local, entry.getValue()).rotate(rotation));
        }

        for (var entry : placement.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }
        if (level.getBlockEntity(base.offset(CHEST.rotate(rotation))) instanceof wSupplyCrateBlockEntity chest) {
            chest.setLootTable(LOOT, context.random().nextLong());
            chest.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
                    .set(DataComponents.CUSTOM_NAME, Component.translatable("container.warstuff.radio_tower")).build());
        }
        return Result.OK;
    }

    private static int surface(WorldGenLevel level, BlockPos column) {
        return level.getHeight(Heightmap.Types.OCEAN_FLOOR, column.getX(), column.getZ());
    }

    private static boolean isFree(WorldGenLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.canBeReplaced() && state.getFluidState().isEmpty() && !state.hasBlockEntity();
    }

    private static Map<BlockPos, BlockState> floor() {
        Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        for (int x = 0; x <= 5; x++) {
            for (int z = -3; z <= 2; z++) {
                put(floor, x, 0, z, Blocks.POLISHED_ANDESITE);
            }
        }
        for (int x = -6; x <= -2; x++) {
            for (int z = -2; z <= 2; z++) {
                Block surface = (x == -6 || x == -2) && Math.abs(z) == 2 ? Blocks.COARSE_DIRT : Blocks.ANDESITE;
                put(floor, x, 0, z, surface);
            }
        }
        for (int x = -5; x <= 3; x++) {
            put(floor, x, 0, 3, x % 3 == 0 ? Blocks.COARSE_DIRT : Blocks.GRAVEL);
        }
        for (int x = 1; x <= 3; x++) {
            put(floor, x, 0, 4, Blocks.GRAVEL);
        }
        for (int x = -2; x <= 0; x++) {
            put(floor, x, 0, -1, Blocks.ANDESITE);
        }
        put(floor, 2, 0, 2, Blocks.CRACKED_STONE_BRICKS);
        put(floor, 3, 0, 1, Blocks.ANDESITE);
        put(floor, 4, 0, 0, Blocks.CRACKED_STONE_BRICKS);
        put(floor, 0, 0, 3, Blocks.ANDESITE);
        put(floor, -4, 0, 2, Blocks.POLISHED_ANDESITE);
        return floor;
    }

    private static void equipmentHut(Map<BlockPos, BlockState> parts) {
        Block steel = WBlocks.WREINFORCEDIRON.get();
        Block stone = WBlocks.WREINFORCEDSTONE.get();
        Block panels = Blocks.WAXED_WEATHERED_CUT_COPPER;
        for (int x = 0; x <= 5; x++) {
            for (int z = -3; z <= 2; z++) {
                boolean side = x == 0 || x == 5;
                boolean end = z == -3 || z == 2;
                if (side || end) {
                    boolean corner = side && end;
                    if (x != 2 || z != 2) {
                        put(parts, x, 0, z, stone);
                        put(parts, x, 1, z, corner ? steel : panels);
                    }
                    put(parts, x, 2, z, corner ? steel : panels);
                }
                if (x != 4 || z != -2) {
                    put(parts, x, 3, z, x == 5 && z == -2 ? Blocks.COBBLESTONE_SLAB : Blocks.STONE_BRICK_SLAB);
                }
            }
        }
        // Тёмный козырёк с выцветшей полосой и уцелевшим ребром крепления.
        for (int x = 1; x <= 3; x++) {
            put(parts, x, 2, 2, x == 2 ? WBlocks.WCARBONWALLINGYELLOW.get() : steel);
            put(parts, x, 2, 3, x == 3 ? Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB : Blocks.POLISHED_DEEPSLATE_SLAB);
        }
        put(parts, 1, 1, 2, WBlocks.WCARBONWALLINGGREEN.get());
        put(parts, 3, 1, 2, Blocks.WAXED_EXPOSED_COPPER_GRATE);
        put(parts, 4, 2, 2, WBlocks.WCARBONWALLINGGREEN.get());
        put(parts, 0, 2, 1, WBlocks.WCARBONWALLINGGREEN.get());
        put(parts, 0, 2, -2, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        put(parts, 0, 3, 2, Blocks.MOSSY_STONE_BRICK_SLAB);
        put(parts, 4, 3, 1, Blocks.MOSSY_STONE_BRICK_SLAB);
        put(parts, 5, 1, -1, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        put(parts, 5, 2, -1, Blocks.WAXED_EXPOSED_COPPER);
        put(parts, 5, 2, 0, WBlocks.WCARBONWALLINGGRAY.get());
        put(parts, 0, 1, 0, WBlocks.WREINFORCEDGLASS.get());
        put(parts, 0, 1, 1, WBlocks.WREINFORCEDGLASS.get());
        put(parts, 4, 1, 2, WBlocks.WREINFORCEDGLASS.get());
        parts.remove(new BlockPos(5, 1, -2));
        put(parts, 1, 0, -2, steel);
        put(parts, 1, 1, -2, WBlocks.WCARBONWALLINGGREEN.get());
        put(parts, 1, 0, -1, Blocks.WAXED_EXPOSED_CUT_COPPER);
        put(parts, 1, 1, -1, Blocks.LANTERN);
        put(parts, -1, 0, -1, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        put(parts, 2, 0, -2, Blocks.WAXED_EXPOSED_CUT_COPPER);
        put(parts, 3, 0, -2, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        parts.put(CHEST, Style.SIGNALS.facing(Direction.SOUTH));

        // В пустой секции стойки свисает оборванный провод. За ней выбито окно.
        put(parts, 4, 0, -2, steel);
        put(parts, 4, 1, -2, Blocks.WAXED_EXPOSED_COPPER_GRATE);
        put(parts, 4, 2, -2, Blocks.COBWEB);
        put(parts, 4, 0, -1, Blocks.POLISHED_DEEPSLATE_SLAB);
        put(parts, 4, 2, -1, Blocks.CHAIN);
        put(parts, 4, 0, 0, steel);
        parts.put(new BlockPos(4, 1, 0), WBlocks.RADIO_STATION.get().defaultBlockState()
                .setValue(RadioStationBlock.FACING, Direction.WEST));
        put(parts, 4, 2, 0, Blocks.WAXED_EXPOSED_CHISELED_COPPER);
        put(parts, 4, 0, 1, Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB);
        put(parts, 1, 2, -2, Blocks.WAXED_WEATHERED_COPPER_GRATE);
    }

    private static void feeder(Map<BlockPos, BlockState> parts) {
        // Кабель за мачтой до ввода на крыше. Ось поворачивается вместе со всей постройкой.
        Block steel = WBlocks.WREINFORCEDIRON.get();
        put(parts, -4, 5, -1, steel);
        BlockState chain = Blocks.CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int x = -3; x <= 3; x++) {
            parts.put(new BlockPos(x, 5, -1), chain);
        }
        put(parts, 4, 5, -1, Blocks.WAXED_EXPOSED_CUT_COPPER);
        put(parts, 4, 4, -1, Blocks.POLISHED_DEEPSLATE_WALL);
        put(parts, 4, 3, -1, steel);
    }

    private static void mast(Map<BlockPos, BlockState> parts) {
        Block stone = WBlocks.WREINFORCEDSTONE.get();
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y = 0; y <= TIP_HEIGHT - 1; y++) {
            Block band = switch (y) {
                case 0, 1 -> stone;
                case 5, 6, 10, 11, 16, 17 -> Blocks.WHITE_CONCRETE;
                case 7, 8, 12, 13, 18 -> Blocks.RED_CONCRETE;
                default -> Blocks.GRAY_CONCRETE;
            };
            put(parts, -4, y, 0, band);
            if (y <= PLATFORM_HEIGHT) {
                parts.put(new BlockPos(-4, y, 1), ladder);
            }
        }

        // Опоры сужаются кверху. Перемычки оставляют силуэт ажурным.
        for (int x : new int[]{-6, -2}) {
            put(parts, x, 0, 0, WBlocks.WREINFORCEDIRON.get());
            put(parts, x, 0, 1, Blocks.WAXED_EXPOSED_CUT_COPPER_STAIRS);
            put(parts, x, 0, -1, x == -2 ? Blocks.WAXED_EXPOSED_COPPER_GRATE : Blocks.POLISHED_DEEPSLATE_SLAB);
            for (int y = 1; y <= 4; y++) {
                put(parts, x, y, 0, Blocks.IRON_BARS);
            }
        }
        for (int x : new int[]{-5, -3}) {
            for (int y = 4; y <= 13; y++) {
                put(parts, x, y, 0, y == 4 ? WBlocks.WREINFORCEDIRON.get() : Blocks.IRON_BARS);
            }
        }

        // Раскосы и боковая антенна. Центр мачты остаётся свободен со стороны лестницы.
        for (int x : new int[]{-5, -3}) {
            put(parts, x, 1, 0, Blocks.WAXED_EXPOSED_COPPER_GRATE);
            put(parts, x, 0, 0, stone);
            put(parts, x, 2, 0, Blocks.IRON_BARS);
            put(parts, x, 3, 0, Blocks.IRON_BARS);
        }
        put(parts, -3, 9, 0, Blocks.RED_TERRACOTTA);
        put(parts, -3, 10, 0, Blocks.WHITE_CONCRETE);
        put(parts, -2, 9, 0, Blocks.IRON_BARS);
        for (int y = 8; y <= 11; y++) {
            put(parts, -1, y, 0, y == 8 ? Blocks.RED_TERRACOTTA : Blocks.WHITE_CONCRETE);
        }
        put(parts, -1, 12, 0, Blocks.IRON_BARS);
        put(parts, -5, 9, 0, WBlocks.WREINFORCEDIRON.get());
        put(parts, -6, 9, 0, WBlocks.WREINFORCEDIRON.get());
        put(parts, -6, 9, 1, Blocks.SMOOTH_QUARTZ);
        put(parts, -6, 9, 2, Blocks.POLISHED_BLACKSTONE_WALL);
        for (int x = -7; x <= -5; x++) {
            if (x != -6) {
                put(parts, x, 9, 1, Blocks.SMOOTH_QUARTZ);
            }
            parts.put(new BlockPos(x, 8, 1), x == -6 ? Blocks.SMOOTH_QUARTZ.defaultBlockState()
                    : Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            put(parts, x, 10, 1, x == -6 ? Blocks.SMOOTH_QUARTZ : Blocks.SMOOTH_QUARTZ_SLAB);
        }

        for (int x = -5; x <= -3; x++) {
            for (int z = 0; z <= 3; z++) {
                if (x == -4 && (z == 0 || z == 1)) {
                    continue;
                }
                put(parts, x, PLATFORM_HEIGHT, z, Blocks.WAXED_WEATHERED_COPPER_GRATE);
                if (x != -4 || z == 3) {
                    put(parts, x, PLATFORM_HEIGHT + 1, z, Blocks.IRON_BARS);
                }
            }
        }
        for (int z = 1; z <= 2; z++) {
            put(parts, -4, PLATFORM_HEIGHT + 1, z, Blocks.AIR);
            put(parts, -4, PLATFORM_HEIGHT + 2, z, Blocks.AIR);
        }
        for (int x = -6; x <= -2; x++) {
            if (x != -4) {
                put(parts, x, 17, 0, Blocks.IRON_BARS);
            }
        }
        for (int x : new int[]{-6, -2}) {
            put(parts, x, 17, -1, Blocks.IRON_BARS);
            put(parts, x, 17, 1, Blocks.IRON_BARS);
            put(parts, x, 18, 0, Blocks.IRON_BARS);
        }
        parts.put(new BlockPos(-4, 18, 1), Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                .setValue(WallTorchBlock.FACING, Direction.SOUTH));
        put(parts, -4, TIP_HEIGHT, 0, Blocks.LIGHTNING_ROD);
    }

    private static BlockState connectBars(Map<BlockPos, BlockState> parts, BlockPos pos, BlockState state) {
        if (!state.is(Blocks.IRON_BARS)) {
            return state;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighborPos = pos.relative(direction);
            BlockState neighbor = parts.get(neighborPos);
            boolean connected = neighbor != null && (neighbor.is(Blocks.IRON_BARS)
                    || neighbor.isFaceSturdy(EmptyBlockGetter.INSTANCE, neighborPos, direction.getOpposite()));
            state = state.setValue(BAR_SIDES.get(direction), connected);
        }
        return state;
    }

    private static void put(Map<BlockPos, BlockState> target, int x, int y, int z, Block block) {
        target.put(new BlockPos(x, y, z), block.defaultBlockState());
    }
}
