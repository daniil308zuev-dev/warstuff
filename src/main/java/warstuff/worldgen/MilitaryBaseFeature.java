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
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;

/** Заброшенный укреплённый гарнизон с тремя отдельными запасами припасов. */
public final class MilitaryBaseFeature extends SiteFeature {
    public static final ResourceKey<LootTable> BARRACKS_LOOT = loot("military_base_barracks");
    public static final ResourceKey<LootTable> ARMORY_LOOT = loot("military_base_armory");
    public static final ResourceKey<LootTable> COMMAND_LOOT = loot("military_base_command");
    private static final BlockPos BARRACKS_CHEST = new BlockPos(-6, 0, -5);
    private static final BlockPos ARMORY_CHEST = new BlockPos(8, 1, -5);
    private static final BlockPos COMMAND_CHEST = new BlockPos(1, 1, -7);

    public MilitaryBaseFeature(Codec<NoneFeatureConfiguration> codec) {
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
        float temperature = level.getBiome(origin).value().getBaseTemperature();
        BlockState bags = (temperature >= 1.0F ? WBlocks.WDSANDBAGS
                : temperature <= 0.15F ? WBlocks.WSSANDBAGS : WBlocks.WFSANDBAGS).get().defaultBlockState();

        // Один уровень двора и зданий. Резкие склоны, вода и застроенные места не подходят.
        int highest = Integer.MIN_VALUE;
        int lowest = Integer.MAX_VALUE;
        Map<BlockPos, Integer> surfaces = new LinkedHashMap<>();
        Map<BlockPos, BlockState> ground = new LinkedHashMap<>();
        for (int x = -11; x <= 11; x++) {
            for (int z = -10; z <= 10; z++) {
                BlockPos column = origin.offset(new BlockPos(x, 0, z).rotate(rotation));
                int y = surface(level, column, ground);
                if (y <= level.getMinBuildHeight() + 3 || y + 8 >= level.getMaxBuildHeight()
                        || !CampsiteGround.isNaturalBase(level.getBlockState(column.atY(y - 1)))) {
                    return Result.GROUND;
                }
                BlockState top = ground.getOrDefault(column.atY(y), level.getBlockState(column.atY(y)));
                if (!canReplace(top)) {
                    return top.getFluidState().isEmpty() ? Result.BLOCKED : Result.WATER;
                }
                surfaces.put(new BlockPos(x, 0, z), y);
                highest = Math.max(highest, y);
                lowest = Math.min(lowest, y);
                if (highest - lowest > 8) {
                    return Result.SLOPE;
                }
            }
        }
        BlockPos base = origin.atY(lowest + (highest - lowest) / 2);
        Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        Map<BlockPos, BlockState> parts = new LinkedHashMap<>();
        BlockState net = (temperature >= 1.0F ? WBlocks.DCAMONET
                : temperature <= 0.15F ? WBlocks.SCAMONET : WBlocks.FCAMONET).get().defaultBlockState();
        courtyard(floor, parts, bags);
        loadingBay(floor, parts, net);
        barracks(floor, parts);
        armory(floor, parts);
        command(floor, parts);
        tower(floor, parts);
        breaches(parts);
        BattleScars.weather(parts, origin.asLong());

        RandomSource yard = RandomSource.create(origin.asLong());
        for (var entry : surfaces.entrySet()) {
            BlockPos local = entry.getKey();
            BlockPos column = base.offset(local.rotate(rotation));
            int surface = entry.getValue();
            BlockState paving = floor.get(local.below());
            if (paving == null) paving = BattleScars.trampled(level.getBlockState(column.atY(surface - 1)), yard);
            if (!planColumn(level, ground, column, surface, base.getY(), paving)) {
                return Result.SUPPORT;
            }
        }
        if (!planEntrance(level, ground, base, rotation)) {
            return Result.ENTRANCE;
        }
        Map<BlockPos, BlockState> buildings = new LinkedHashMap<>();
        for (var entry : parts.entrySet()) {
            BlockPos pos = base.offset(entry.getKey().rotate(rotation));
            if (!canReplace(ground.getOrDefault(pos, level.getBlockState(pos)))) {
                return Result.BLOCKED;
            }
            buildings.put(pos, entry.getValue().rotate(rotation));
        }

        // Сначала всё проверено; теперь выравниваем проезд и возводим постройки.
        for (var entry : ground.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }
        for (var entry : buildings.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }
        supplyChest(level, base.offset(BARRACKS_CHEST.rotate(rotation)), BARRACKS_LOOT, "military_base_barracks", context.random().nextLong());
        supplyChest(level, base.offset(ARMORY_CHEST.rotate(rotation)), ARMORY_LOOT, "military_base_armory", context.random().nextLong());
        supplyChest(level, base.offset(COMMAND_CHEST.rotate(rotation)), COMMAND_LOOT, "military_base_command", context.random().nextLong());
        BattleScars.aroundBase(level, base, rotation, bags);
        return Result.OK;
    }

    // OCEAN_FLOOR includes trees from whichever neighbours have already decorated.
    // Only plan a clearing in fresh terrain. The caller discards the entire plan
    // (including any individual gate lane) if its checks fail.
    private static int surface(WorldGenLevel level, BlockPos column, Map<BlockPos, BlockState> plan) {
        int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR, column.getX(), column.getZ());
        if (!(level instanceof WorldGenRegion) || top <= level.getMinBuildHeight()) return top;
        boolean canopy = false;
        int limit = Math.max(level.getMinBuildHeight(), top - 24);
        for (int y = top - 1; y >= limit; y--) {
            BlockPos p = column.atY(y);
            BlockState state = level.getBlockState(p);
            if (state.hasBlockEntity() || !state.getFluidState().isEmpty()) return y + 1;
            if (state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT)
                    && !state.getValue(LeavesBlock.PERSISTENT)) {
                canopy = true;
            } else if (!canopy || !(canReplace(state) || state.is(Blocks.VINE) || state.is(Blocks.COCOA)
                    || state.is(Blocks.OAK_LOG) || state.is(Blocks.JUNGLE_LOG)
                    || state.is(Blocks.BIRCH_LOG) || state.is(Blocks.ACACIA_LOG)
                    || state.is(Blocks.DARK_OAK_LOG) || state.is(Blocks.SPRUCE_LOG)
                    || state.is(Blocks.CHERRY_LOG))) {
                return y + 1;
            }
            if (!state.isAir()) plan.put(p, Blocks.AIR.defaultBlockState());
        }
        return level.getMinBuildHeight();
    }

    /** Планирует подсыпку или срез только естественного грунта на высоту до четырёх блоков. */
    private static boolean planColumn(WorldGenLevel level, Map<BlockPos, BlockState> ground,
            BlockPos column, int surface, int walkingY, BlockState paving) {
        if (Math.abs(surface - walkingY) > 4 || walkingY <= level.getMinBuildHeight()) {
            return false;
        }
        int bottom = Math.min(surface, walkingY - 1);
        int top = Math.max(surface + 1, walkingY + 2);
        for (int y = bottom; y <= top; y++) {
            BlockPos pos = column.atY(y);
            BlockState state = ground.getOrDefault(pos, level.getBlockState(pos));
            if (y < surface ? !CampsiteGround.isNaturalBase(state) : !canReplace(state)) {
                return false;
            }
            BlockState target = y < walkingY - 1 ? Blocks.COARSE_DIRT.defaultBlockState()
                    : y == walkingY - 1 ? paving : Blocks.AIR.defaultBlockState();
            if (!state.equals(target)) {
                ground.put(pos, target);
            }
        }
        return true;
    }

    /** Подход шириной до трёх блоков с небольшими ступенями от ворот к рельефу. */
    private static boolean planEntrance(WorldGenLevel level, Map<BlockPos, BlockState> ground,
            BlockPos base, Rotation rotation) {
        boolean connected = false;
        for (int x = -1; x <= 1; x++) {
            Map<BlockPos, BlockState> lane = new LinkedHashMap<>();
            BlockPos end = base.offset(new BlockPos(x, 0, 13).rotate(rotation));
            int outside = surface(level, end, lane);
            int delta = outside - base.getY();
            if (Math.abs(delta) > 3) {
                continue;
            }
            boolean valid = true;
            int previous = base.getY();
            for (int step = 1; step <= 3; step++) {
                BlockPos pos = base.offset(new BlockPos(x, 0, 10 + step).rotate(rotation));
                int surface = step == 3 ? outside : surface(level, pos, lane);
                int y = base.getY() + Integer.signum(delta) * Math.min(Math.abs(delta), step);
                BlockState paving = step == 3 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
                if (surface <= level.getMinBuildHeight()
                        || !CampsiteGround.isNaturalBase(level.getBlockState(pos.atY(surface - 1)))
                        || !planColumn(level, lane, pos, surface, y, paving)) {
                    valid = false;
                    break;
                }
                // Ступень стоит на нижней стороне перепада, в том числе при спуске от ворот.
                if (y != previous) {
                    lane.put(pos.atY(Math.min(y, previous)), Blocks.ANDESITE_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, rotation.rotate(y > previous ? Direction.SOUTH : Direction.NORTH)));
                }
                previous = y;
            }
            if (valid) {
                ground.putAll(lane);
                connected = true;
            }
        }
        return connected;
    }

    private static void courtyard(Map<BlockPos, BlockState> floor, Map<BlockPos, BlockState> parts, BlockState bags) {
        BlockState stone = WBlocks.WREINFORCEDSTONE.get().defaultBlockState();
        BlockState steel = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        BlockState gravel = Blocks.GRAVEL.defaultBlockState();
        BlockState paved = Blocks.STONE_BRICKS.defaultBlockState();
        rectangle(floor, -9, 9, 2, 3, -1, gravel);
        for (int z = -4; z <= 10; z++) {
            for (int x = -1; x <= 1; x++) {
                BlockState track = gravel;
                if (z >= 0 && x != 0 && (z + 2 * x) % 7 != 0) {
                    track = (z == 2 || z == 6) ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.TUFF_BRICKS.defaultBlockState();
                }
                put(floor, x, -1, z, x == 0 ? paved : track);
            }
        }
        rectangle(floor, -2, -2, -1, 1, -1, gravel);
        rectangle(floor, 2, 2, -3, 2, -1, gravel);
        put(parts, -7, 0, 8, bags);
        put(parts, -8, 0, 8, bags);
        put(parts, -6, 0, 7, WBlocks.WBARRICADE.get().defaultBlockState());

        for (int x = -11; x <= 11; x++) {
            if (x != 6 && x != 7) {
                perimeter(parts, x, -10, stone, bags, true);
            }
            if (Math.abs(x) > 2) {
                perimeter(parts, x, 10, stone, bags, true);
            }
        }
        for (int z = -9; z <= 9; z++) {
            if (z < -1 || z > 1) {
                perimeter(parts, -11, z, stone, bags, false);
            }
            perimeter(parts, 11, z, stone, bags, false);
        }
        // Повреждения стен и защищённый, но свободный въезд.
        put(parts, -11, 0, -1, bags);
        put(parts, 6, 0, -10, bags);
        for (int x : new int[]{-3, 3}) {
            put(parts, x, 0, 9, WBlocks.WBARRICADEKC.get().defaultBlockState());
            put(parts, x, 1, 9, steel);
            put(parts, x, 2, 9, WBlocks.WKEEPCLEAR1.get().defaultBlockState());
        }
        put(parts, -2, 0, 7, WBlocks.WBARRICADEKC.get().defaultBlockState());
        put(parts, 2, 0, 5, WBlocks.WBARRICADEKC.get().defaultBlockState());
        put(parts, -2, 1, 9, Blocks.RED_NETHER_BRICK_SLAB.defaultBlockState());
        // Сломанная секция шлагбаума осталась на обочине.
        put(parts, -2, 0, 8, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
        put(parts, 2, 0, 9, bags);
        for (int x : new int[]{-3, 3}) {
            put(parts, x, 3, 9, steel);
            put(parts, x, 2, 10, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
        }
        rectangle(parts, -2, 2, 9, 9, 3, WBlocks.WCARBONWALLINGGREEN.get().defaultBlockState());
        put(parts, -2, 3, 9, Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState());
        put(parts, 2, 3, 9, Blocks.WAXED_WEATHERED_COPPER_GRATE.defaultBlockState());
        put(parts, 0, 3, 9, WBlocks.WKEEPCLEAR2.get().defaultBlockState());
        put(parts, -2, 2, 9, Blocks.CHAIN.defaultBlockState());
        rectangle(floor, -2, 2, 10, 10, -1, Blocks.POLISHED_ANDESITE.defaultBlockState());
    }

    private static void loadingBay(Map<BlockPos, BlockState> floor, Map<BlockPos, BlockState> parts, BlockState net) {
        // В углу двора остался разобранный поддон под рваной сетью.
        rectangle(floor, -9, -5, 5, 8, -1, Blocks.COARSE_DIRT.defaultBlockState());
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        for (int x : new int[]{-9, -5}) {
            for (int z : new int[]{5, 8}) {
                for (int y = 0; y < 3; y++) {
                    put(parts, x, y, z, post);
                }
            }
            rectangle(parts, x, x, 5, 8, 3, post.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        }
        rectangle(parts, -8, -6, 5, 8, 3, net);
        parts.remove(new BlockPos(-6, 3, 6));
        parts.remove(new BlockPos(-6, 3, 7));
        parts.remove(new BlockPos(-7, 3, 7));
        put(parts, -7, 2, 6, net);
        put(parts, -8, 2, 8, net);
        put(parts, -8, 0, 6, Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
        put(parts, -8, 1, 6, WBlocks.WCARBONWALLINGGREEN.get().defaultBlockState());
        put(parts, -8, 0, 7, Blocks.SPRUCE_PLANKS.defaultBlockState());
        put(parts, -7, 0, 6, Blocks.SPRUCE_SLAB.defaultBlockState());
        put(parts, -5, 0, 6, Blocks.SPRUCE_SLAB.defaultBlockState());
        put(parts, -4, 0, 5, Blocks.SPRUCE_SLAB.defaultBlockState());
    }

    private static void perimeter(Map<BlockPos, BlockState> parts, int x, int z,
            BlockState stone, BlockState bags, boolean alongX) {
        put(parts, x, 0, z, stone);
        if ((alongX ? x : z) % 4 == 0) {
            put(parts, x, 1, z, bags);
        } else {
            BlockState bars = Blocks.IRON_BARS.defaultBlockState()
                    .setValue(IronBarsBlock.EAST, alongX).setValue(IronBarsBlock.WEST, alongX)
                    .setValue(IronBarsBlock.NORTH, !alongX).setValue(IronBarsBlock.SOUTH, !alongX);
            put(parts, x, 1, z, bars);
        }
    }

    private static void barracks(Map<BlockPos, BlockState> floor, Map<BlockPos, BlockState> parts) {
        rectangle(floor, -9, -3, -7, 1, -1, Blocks.SPRUCE_PLANKS.defaultBlockState());
        shell(parts, -9, -3, -7, 1, WBlocks.WCARBONWALLINGGREEN.get().defaultBlockState());
        BlockState glass = WBlocks.WREINFORCEDGLASS.get().defaultBlockState();
        for (int z : new int[]{-5, -3, 0}) {
            put(parts, -9, 1, z, glass);
            put(parts, -3, 1, z, glass);
        }
        doorway(parts, -3, -1);
        doorway(parts, -6, 1);
        // Низкий скат с торцевыми панелями, один участок кровли разрушен.
        BlockState stairs = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState();
        BlockState gable = WBlocks.WCARBONWALLINGGREEN.get().defaultBlockState();
        for (int z = -8; z <= 2; z++) {
            for (int rise = 0; rise < 3; rise++) {
                put(parts, -9 + rise, 3 + rise, z, stairs.setValue(StairBlock.FACING, Direction.EAST));
                if (z != -2 || rise != 1) {
                    put(parts, -3 - rise, 3 + rise, z, stairs.setValue(StairBlock.FACING, Direction.WEST));
                }
            }
            put(parts, -6, 6, z, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        }
        for (int z : new int[]{-7, 1}) {
            rectangle(parts, -8, -4, z, z, 3, gable);
            rectangle(parts, -7, -5, z, z, 4, gable);
            put(parts, -6, 5, z, gable);
        }
        for (int z : new int[]{-5, -3, -1}) {
            BlockState bed = Blocks.GREEN_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.WEST);
            put(parts, -8, 0, z, bed.setValue(BedBlock.PART, BedPart.HEAD));
            put(parts, -7, 0, z, bed.setValue(BedBlock.PART, BedPart.FOOT));
        }
        put(parts, -4, 0, -4, Blocks.SPRUCE_SLAB.defaultBlockState());
        put(parts, -4, 0, -5, Blocks.SPRUCE_SLAB.defaultBlockState());
        // Пустой шкаф с распахнутой дверцей и остатками формы на лавке.
        put(parts, -4, 0, -6, Blocks.SPRUCE_PLANKS.defaultBlockState());
        put(parts, -4, 1, -6, WBlocks.WCARBONWALLINGGREEN.get().defaultBlockState());
        put(parts, -4, 2, -6, Blocks.SPRUCE_SLAB.defaultBlockState());
        BlockState door = Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true)
                .setValue(TrapDoorBlock.FACING, Direction.NORTH);
        put(parts, -5, 0, -6, door);
        put(parts, -5, 1, -6, door);
        put(parts, -4, 0, -5, Blocks.SPRUCE_PLANKS.defaultBlockState());
        put(parts, -4, 1, -5, Blocks.GREEN_CARPET.defaultBlockState());
        put(parts, -8, 0, 0, Blocks.LANTERN.defaultBlockState());
        BlockState beam = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int z : new int[]{-5, -2, 0}) {
            rectangle(parts, -8, -4, z, z, 3, beam);
            put(parts, -8, 2, z, Blocks.SPRUCE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.TOP));
        }
        put(parts, -4, 2, -2, Blocks.COBWEB.defaultBlockState());
        put(parts, -8, 0, -4, Blocks.SPRUCE_SLAB.defaultBlockState());
        put(parts, -8, 0, -2, Blocks.SPRUCE_PLANKS.defaultBlockState());
        put(parts, -8, 1, -2, Blocks.GRAY_CARPET.defaultBlockState());
        rectangle(parts, -7, -5, 2, 2, 2, Blocks.SPRUCE_SLAB.defaultBlockState());
        put(parts, -6, 4, 1, WBlocks.WREINFORCEDGLASS.get().defaultBlockState());
        parts.put(BARRACKS_CHEST, Style.BARRACKS.facing(Direction.SOUTH));
    }

    private static void armory(Map<BlockPos, BlockState> floor, Map<BlockPos, BlockState> parts) {
        rectangle(floor, 3, 9, -7, -1, -1, Blocks.POLISHED_ANDESITE.defaultBlockState());
        BlockState steel = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        shell(parts, 3, 9, -7, -1, steel);
        rectangle(parts, 3, 9, -7, -1, 3, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
        rectangle(parts, 3, 9, -1, -1, 3, steel);
        doorway(parts, 3, -3);
        put(parts, 3, 2, -3, WBlocks.WKEEPCLEAR1.get().defaultBlockState());
        put(parts, 3, 1, -5, WBlocks.WHAZARDGLASS.get().defaultBlockState());
        put(parts, 9, 1, -3, WBlocks.WREINFORCEDGLASS.get().defaultBlockState());
        // Заклинившая грузовая дверь. Попасть на склад можно через боковой проход.
        BlockState rack = WBlocks.WCARBONWALLINGGRAY.get().defaultBlockState();
        BlockState grate = Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState();
        for (int x = 5; x <= 7; x++) {
            put(parts, x, 0, -1, rack);
            put(parts, x, 1, -1, rack);
            put(parts, x, 2, -1, grate);
            put(parts, x, 3, -1, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
        }
        put(parts, 7, 0, -1, grate);
        for (int x : new int[]{4, 8}) {
            put(parts, x, 1, -1, WBlocks.WKEEPCLEAR1.get().defaultBlockState());
            put(parts, x, 2, -1, WBlocks.WCARBONWALLINGYELLOW.get().defaultBlockState());
        }
        // Один пролёт стеллажа пуст, а с балки у задней стены свисает цепь.
        for (int z = -4; z <= -2; z++) {
            put(parts, 8, 0, z, rack);
            put(parts, 8, 2, z, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
        }
        put(parts, 8, 1, -4, grate);
        put(parts, 8, 1, -2, steel);
        put(parts, 4, 0, -6, Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
        put(parts, 5, 0, -6, rack);
        put(parts, 5, 1, -6, Blocks.IRON_BARS.defaultBlockState());
        put(parts, 5, 2, -6, rack);
        put(parts, 6, 3, -6, steel);
        put(parts, 6, 2, -6, Blocks.CHAIN.defaultBlockState());
        put(parts, 6, 1, -6, Blocks.CHAIN.defaultBlockState());
        put(parts, 7, 0, -6, Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB.defaultBlockState());
        put(parts, 7, 1, -7, WBlocks.WCARBONWALLINGYELLOW.get().defaultBlockState());
        put(parts, 5, 0, -2, Blocks.SPRUCE_SLAB.defaultBlockState());
        rectangle(floor, 4, 7, -4, -4, -1, Blocks.DEEPSLATE_TILES.defaultBlockState());
        put(parts, 4, 1, -6, Blocks.LANTERN.defaultBlockState());
        put(parts, 8, 0, -5, steel);
        parts.put(ARMORY_CHEST, Style.ARMORY.facing(Direction.WEST));
    }

    private static void command(Map<BlockPos, BlockState> floor, Map<BlockPos, BlockState> parts) {
        rectangle(floor, -2, 2, -9, -5, -1, Blocks.SPRUCE_PLANKS.defaultBlockState());
        BlockState panels = WBlocks.WCARBONWALLINGGREEN.get().defaultBlockState();
        shell(parts, -2, 2, -9, -5, panels);
        rectangle(parts, -2, 2, -9, -5, 3, Blocks.STONE_BRICK_SLAB.defaultBlockState());
        doorway(parts, 0, -5);
        put(parts, -1, 1, -5, WBlocks.WREINFORCEDGLASS.get().defaultBlockState());
        put(parts, 1, 1, -5, WBlocks.WREINFORCEDGLASS.get().defaultBlockState());
        put(parts, -1, 0, -8, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        put(parts, -1, 0, -7, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        // Угловой стол соединяет картографический стол с оборудованием связи.
        put(parts, 0, 0, -8, Blocks.SPRUCE_PLANKS.defaultBlockState());
        put(parts, 0, 1, -8, Blocks.LANTERN.defaultBlockState());
        put(parts, 1, 0, -8, Blocks.BOOKSHELF.defaultBlockState());
        put(parts, 1, 1, -8, WBlocks.WREINFORCEDIRON.get().defaultBlockState());
        put(parts, 1, 0, -7, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST)
                .setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
        put(parts, -1, 1, -8, Blocks.REPEATER.defaultBlockState().setValue(
                net.minecraft.world.level.block.DiodeBlock.FACING, Direction.EAST));
        put(parts, 1, 2, -8, WBlocks.WCARBONWALLINGGRAY.get().defaultBlockState());
        put(parts, 0, 1, -9, Blocks.BOOKSHELF.defaultBlockState());
        put(parts, -1, 2, -9, Blocks.SPRUCE_SLAB.defaultBlockState());
        put(parts, 1, 1, -9, Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState());
        rectangle(parts, -1, 1, -4, -4, 2, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
        put(parts, 0, 3, -5, WBlocks.WCARBONWALLINGYELLOW.get().defaultBlockState());
        put(parts, -1, 3, -5, WBlocks.WREINFORCEDIRON.get().defaultBlockState());
        put(parts, 1, 3, -5, WBlocks.WREINFORCEDIRON.get().defaultBlockState());
        put(parts, 0, 3, -7, WBlocks.WREINFORCEDIRON.get().defaultBlockState());
        put(parts, 0, 4, -7, Blocks.IRON_BARS.defaultBlockState());
        put(parts, 0, 5, -7, Blocks.IRON_BARS.defaultBlockState()
                .setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true));
        put(parts, -1, 5, -7, Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true));
        put(parts, 1, 5, -7, Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.WEST, true));
        put(parts, 0, 6, -7, Blocks.LIGHTNING_ROD.defaultBlockState());
        parts.put(COMMAND_CHEST, Style.COMMAND.facing(Direction.WEST));
    }

    private static void tower(Map<BlockPos, BlockState> floor, Map<BlockPos, BlockState> parts) {
        rectangle(floor, 6, 10, 5, 9, -1, Blocks.STONE_BRICKS.defaultBlockState());
        BlockState wood = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState steel = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        for (int x : new int[]{6, 10}) {
            for (int z : new int[]{5, 9}) {
                put(parts, x, 0, z, steel);
                for (int y = 1; y <= 6; y++) {
                    put(parts, x, y, z, wood);
                }
            }
        }
        rectangle(parts, 6, 10, 5, 9, 4, Blocks.SPRUCE_PLANKS.defaultBlockState());
        for (int y = 0; y <= 4; y++) {
            put(parts, 8, y, 5, wood);
            put(parts, 8, y, 6, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        for (int x = 7; x <= 9; x++) {
            BlockState railing = Blocks.SPRUCE_FENCE.defaultBlockState()
                    .setValue(FenceBlock.EAST, true).setValue(FenceBlock.WEST, true);
            put(parts, x, 5, 5, railing);
            put(parts, x, 5, 9, railing);
        }
        for (int z = 6; z <= 8; z++) {
            BlockState railing = Blocks.SPRUCE_FENCE.defaultBlockState()
                    .setValue(FenceBlock.NORTH, true).setValue(FenceBlock.SOUTH, true);
            put(parts, 6, 5, z, railing);
            put(parts, 10, 5, z, railing);
        }
        rectangle(parts, 6, 10, 5, 9, 7, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        parts.remove(new BlockPos(10, 7, 9));
        parts.remove(new BlockPos(9, 7, 9));
        // Заколоченный угол и повреждённый прожектор над въездом.
        put(parts, 7, 5, 9, WBlocks.WCARBONWALLINGGREEN.get().defaultBlockState());
        put(parts, 8, 5, 9, steel);
        put(parts, 8, 5, 10, WBlocks.WCARBONLIGHTOFF.get().defaultBlockState());
        put(parts, 8, 6, 10, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
        put(parts, 6, 6, 8, Blocks.COBWEB.defaultBlockState());
        for (int x : new int[]{7, 9}) {
            put(parts, x, 3, 9, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP)
                    .setValue(StairBlock.FACING, x == 7 ? Direction.WEST : Direction.EAST));
        }
    }

    /** Три пролома: в ограде, в углу казармы и в крыше штаба. Обломки лежат рядом с каждым. */
    private static void breaches(Map<BlockPos, BlockState> parts) {
        BlockState rubble = Blocks.COBBLESTONE_SLAB.defaultBlockState();
        BlockState chunk = Blocks.COBBLESTONE_STAIRS.defaultBlockState();
        // Снаряд снёс секцию восточной ограды.
        for (int z = 1; z <= 3; z++) {
            parts.remove(new BlockPos(11, 1, z));
            parts.remove(new BlockPos(11, 0, z));
        }
        put(parts, 11, 0, 1, chunk.setValue(StairBlock.FACING, Direction.NORTH));
        put(parts, 11, 0, 3, rubble);
        put(parts, 10, 0, 3, rubble);
        // Угол казармы обвалился вместе с краем кровли.
        for (int y = 1; y <= 2; y++) {
            parts.remove(new BlockPos(-9, y, 1));
            parts.remove(new BlockPos(-8, y, 1));
        }
        parts.remove(new BlockPos(-9, 2, 0));
        for (int z = 1; z <= 2; z++) {
            parts.remove(new BlockPos(-9, 3, z));
            parts.remove(new BlockPos(-8, 4, z));
        }
        parts.remove(new BlockPos(-8, 3, 1));
        put(parts, -9, 0, 1, chunk.setValue(StairBlock.FACING, Direction.EAST));
        put(parts, -10, 0, 1, rubble);
        put(parts, -9, 0, 2, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        put(parts, -8, 0, 2, Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
        // Пробитая крыша штаба над пустым углом.
        for (int z = -9; z <= -8; z++) {
            parts.remove(new BlockPos(2, 3, z));
        }
        parts.remove(new BlockPos(2, 2, -9));
        put(parts, 2, 2, -8, chunk.setValue(StairBlock.FACING, Direction.SOUTH));
    }

    private static void shell(Map<BlockPos, BlockState> parts, int x0, int x1, int z0, int z1, BlockState panels) {
        BlockState stone = WBlocks.WREINFORCEDSTONE.get().defaultBlockState();
        BlockState steel = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean side = x == x0 || x == x1;
                boolean end = z == z0 || z == z1;
                if (side || end) {
                    put(parts, x, 0, z, side && end ? steel : stone);
                    put(parts, x, 1, z, side && end ? steel : panels);
                    put(parts, x, 2, z, side && end ? steel : panels);
                }
            }
        }
    }

    private static void doorway(Map<BlockPos, BlockState> parts, int x, int z) {
        parts.remove(new BlockPos(x, 0, z));
        parts.remove(new BlockPos(x, 1, z));
    }

    private static void supplyChest(WorldGenLevel level, BlockPos pos, ResourceKey<LootTable> loot, String name, long seed) {
        if (level.getBlockEntity(pos) instanceof wSupplyCrateBlockEntity chest) {
            chest.setSiteLoot(loot, seed);
            chest.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
                    .set(DataComponents.CUSTOM_NAME, Component.translatable("container.warstuff." + name)).build());
        }
    }

    private static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/" + name));
    }

    private static boolean canReplace(BlockState state) {
        return state.canBeReplaced() && state.getFluidState().isEmpty() && !state.hasBlockEntity();
    }

    private static void rectangle(Map<BlockPos, BlockState> map, int x0, int x1, int z0, int z1, int y, BlockState state) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                put(map, x, y, z, state);
            }
        }
    }

    private static void put(Map<BlockPos, BlockState> map, int x, int y, int z, BlockState state) {
        map.put(new BlockPos(x, y, z), state);
    }
}
