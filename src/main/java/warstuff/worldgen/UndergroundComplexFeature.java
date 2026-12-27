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
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;

/** Подземный склад и мастерская с замаскированным служебным люком. */
public final class UndergroundComplexFeature extends SiteFeature {
    public static final ResourceKey<LootTable> STORAGE_LOOT = loot("underground_complex_storage");
    public static final ResourceKey<LootTable> WORKSHOP_LOOT = loot("underground_complex_workshop");
    private static final BlockPos STORAGE_CHEST = new BlockPos(-6, -11, -6);
    private static final BlockPos WORKSHOP_CHEST = new BlockPos(7, -10, -4);
    private static final int FLOOR = -12;
    private static final int CEILING = -8;
    private static final int ENTRANCE = 12;
    private static final BlockPos HATCH = new BlockPos(1, -1, ENTRANCE);

    static BlockPos hatchFromStorage(BlockPos chest, Direction forward) {
        BlockPos offset = HATCH.subtract(STORAGE_CHEST);
        return chest.relative(forward, offset.getZ()).relative(forward.getCounterClockWise(), offset.getX())
                .above(offset.getY());
    }

    public UndergroundComplexFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    Result tryPlace(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        Rotation rotation = Rotation.getRandom(context.random());
        BlockPos origin = context.origin();
        BlockPos entrance = origin.offset(new BlockPos(0, 0, ENTRANCE).rotate(rotation));
        int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR, entrance.getX(), entrance.getZ());
        BlockPos base = origin.atY(surface);
        if (surface + FLOOR < level.getMinBuildHeight() || surface + 2 >= level.getMaxBuildHeight()) {
            return Result.HEIGHT;
        }
        if (!CampsiteGround.isLandBiome(level, entrance.atY(surface))) {
            return Result.BIOME;
        }
        if (!validEntrance(level, base, rotation)) {
            return Result.ENTRANCE;
        }
        if (!isBuried(level, base, rotation)) {
            return Result.UNDERGROUND;
        }

        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        chambers(plan);
        storage(plan);
        workshop(plan);
        access(plan);
        ruinedPerimeter(plan);
        shelterHatch(level, base, rotation, plan);
        wornApproach(level, base, rotation, plan);
        for (BlockPos local : plan.keySet()) {
            BlockState state = level.getBlockState(worldPos(base, rotation, local));
            if (!state.getFluidState().isEmpty() || state.hasBlockEntity()
                    || !(state.canBeReplaced() || isNaturalTerrain(state))) {
                return Result.BLOCKED;
            }
        }
        for (var entry : plan.entrySet()) {
            BlockPos pos = worldPos(base, rotation, entry.getKey());
            level.setBlock(pos, entry.getValue().rotate(rotation), Block.UPDATE_CLIENTS);
        }
        fillChest(level, worldPos(base, rotation, STORAGE_CHEST), STORAGE_LOOT,
                "underground_complex_storage", context.random());
        fillChest(level, worldPos(base, rotation, WORKSHOP_CHEST), WORKSHOP_LOOT,
                "underground_complex_workshop", context.random());
        ComplexSignals.register(level.getLevel(), worldPos(base, rotation, HATCH));
        return Result.OK;
    }

    private static boolean validEntrance(WorldGenLevel level, BlockPos base, Rotation rotation) {
        for (int x = -1; x <= 1; x++) {
            for (int z = ENTRANCE - 1; z <= ENTRANCE + 1; z++) {
                BlockPos column = worldPos(base, rotation, new BlockPos(x, 0, z));
                int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR, column.getX(), column.getZ());
                if (Math.abs(surface - base.getY()) > 1
                        || !isNaturalTerrain(level.getBlockState(column.atY(surface - 1)))
                        || !isFree(level.getBlockState(column.atY(surface)))
                        || !isFree(level.getBlockState(column.atY(surface + 1)))) {
                    return false;
                }
            }
        }
        BlockPos ledge = worldPos(base, rotation, new BlockPos(2, 0, ENTRANCE));
        if (!isNaturalTerrain(level.getBlockState(ledge.below()))
                || !isFree(level.getBlockState(ledge)) || !isFree(level.getBlockState(ledge.above()))) {
            return false;
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = 7; z <= ENTRANCE + 2; z++) {
                int top = z < ENTRANCE - 2 ? CEILING + 1 : -2;
                for (int y = FLOOR; y <= top; y++) {
                    if (!isNaturalTerrain(level.getBlockState(worldPos(base, rotation, new BlockPos(x, y, z))))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isBuried(WorldGenLevel level, BlockPos base, Rotation rotation) {
        // Кровля должна оставаться под естественным грунтом, а помещения не пересекают пещеры.
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 6; z++) {
                for (int y = FLOOR; y <= CEILING + 1; y++) {
                    if (!isNaturalTerrain(level.getBlockState(worldPos(base, rotation, new BlockPos(x, y, z))))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isFree(BlockState state) {
        return state.getFluidState().isEmpty() && !state.hasBlockEntity() && state.canBeReplaced();
    }

    private static boolean isNaturalTerrain(BlockState state) {
        return state.getFluidState().isEmpty() && !state.hasBlockEntity()
                && (CampsiteGround.isNaturalBase(state) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.COAL_ORES) || state.is(BlockTags.IRON_ORES) || state.is(BlockTags.COPPER_ORES)
                || state.is(BlockTags.REDSTONE_ORES) || state.is(BlockTags.GOLD_ORES) || state.is(BlockTags.LAPIS_ORES)
                || state.is(BlockTags.DIAMOND_ORES) || state.is(BlockTags.EMERALD_ORES)
                || state.is(Blocks.CALCITE) || state.is(Blocks.CLAY));
    }

    private static void chambers(Map<BlockPos, BlockState> plan) {
        Block reinforced = WBlocks.WREINFORCEDSTONE.get();
        Block steel = WBlocks.WREINFORCEDIRON.get();
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 6; z++) {
                boolean outside = Math.abs(x) == 8 || z == -8 || z == 6;
                boolean axis = Math.abs(x) <= 1;
                Block floor = axis ? Blocks.DEEPSLATE_TILES
                        : (x + 2 * z) % 7 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS;
                put(plan, x, FLOOR, z, floor);
                put(plan, x, CEILING, z, axis ? steel : Blocks.STONE_BRICKS);
                for (int y = FLOOR + 1; y < CEILING; y++) {
                    Block wall = switch (Math.floorMod(x * 3 + z * 2 + y, 9)) {
                        case 0, 1 -> Blocks.CRACKED_STONE_BRICKS;
                        case 2 -> Blocks.MOSSY_STONE_BRICKS;
                        default -> reinforced;
                    };
                    Block block = outside ? wall : Blocks.AIR;
                    if (!outside && Math.abs(x) == 2) {
                        boolean doorway = (z == -4 || z == -3) && y < CEILING - 1;
                        block = doorway ? Blocks.AIR : y == FLOOR + 2 && z == -6
                                ? WBlocks.WREINFORCEDGLASS.get() : steel;
                    }
                    put(plan, x, y, z, block);
                }
            }
        }
        for (int x : new int[]{-2, 2}) {
            for (int z : new int[]{-4, -3}) {
                put(plan, x, FLOOR, z, z == -4 ? Blocks.YELLOW_TERRACOTTA : Blocks.CRACKED_DEEPSLATE_TILES);
            }
            put(plan, x, FLOOR + 2, 0, Blocks.CRACKED_STONE_BRICKS);
        }
        put(plan, 0, FLOOR + 1, -7, steel);
        put(plan, 0, FLOOR + 2, -7, WBlocks.WCARBONWALLINGGREEN.get());
        put(plan, -1, FLOOR, 1, Blocks.MOSSY_COBBLESTONE);
        put(plan, 1, FLOOR, 0, Blocks.CRACKED_DEEPSLATE_TILES);
        put(plan, -1, FLOOR + 1, -7, Blocks.COBBLED_DEEPSLATE_SLAB);
        put(plan, 1, CEILING - 1, -7, Blocks.COBWEB);
        for (int z : new int[]{-4, -3}) {
            put(plan, -2, CEILING - 1, z, WBlocks.WCARBONWALLINGGREEN.get());
            put(plan, 2, CEILING - 1, z, WBlocks.WCARBONWALLINGYELLOW.get());
        }
    }

    private static void storage(Map<BlockPos, BlockState> plan) {
        for (int z = -5; z <= 1; z++) {
            put(plan, -7, FLOOR + 1, z, z % 3 == 0 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.SPRUCE_PLANKS);
            if (z < -3 || z == 1) {
                put(plan, -7, FLOOR + 2, z, Blocks.SPRUCE_SLAB);
            }
        }
        put(plan, -7, FLOOR + 1, -2, Blocks.AIR);
        put(plan, -7, FLOOR + 1, -1, Blocks.SPRUCE_SLAB);
        put(plan, -7, FLOOR + 2, -4, Blocks.COBWEB);
        put(plan, -6, FLOOR, -2, Blocks.COBBLED_DEEPSLATE);
        put(plan, -5, FLOOR + 1, -7, Blocks.SPRUCE_PLANKS);
        put(plan, -4, FLOOR + 1, -7, Blocks.STRIPPED_SPRUCE_WOOD);
        put(plan, -4, FLOOR + 2, -7, Blocks.COBWEB);
        // Стеллаж за проходом. На нижней полке уцелела часть настила.
        for (int x : new int[]{-7, -4}) {
            for (int y = FLOOR + 1; y < CEILING; y++) {
                put(plan, x, y, 4, Blocks.STRIPPED_SPRUCE_LOG);
            }
        }
        for (int x = -6; x <= -5; x++) {
            put(plan, x, FLOOR + 1, 4, Blocks.SPRUCE_SLAB);
            put(plan, x, FLOOR + 2, 4, Blocks.DARK_OAK_SLAB);
        }
        put(plan, -6, FLOOR + 2, 3, Blocks.COBWEB);
        put(plan, -6, FLOOR + 1, 3, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        put(plan, -5, FLOOR + 1, 2, Blocks.SPRUCE_SLAB);
        put(plan, -3, CEILING - 1, 3, Blocks.HANGING_ROOTS);
        put(plan, -3, FLOOR, 3, Blocks.MOSSY_COBBLESTONE);
        put(plan, -3, FLOOR + 1, 3, Blocks.MOSS_CARPET);
        put(plan, -6, FLOOR, 2, Blocks.MOSSY_STONE_BRICKS);
        put(plan, -7, FLOOR, 3, Blocks.MOSSY_STONE_BRICKS);
        put(plan, -7, FLOOR + 1, 3, Blocks.MOSS_CARPET);
        plan.put(new BlockPos(-5, CEILING - 1, -5),
                Blocks.SOUL_LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        // Ниша между стеллажами. Привязка старых радиомаяков к складу сохраняется.
        put(plan, -7, FLOOR + 1, -6, Blocks.SPRUCE_PLANKS);
        put(plan, -6, FLOOR + 1, -7, Blocks.STRIPPED_SPRUCE_WOOD);
        put(plan, -5, FLOOR + 1, -6, Blocks.SPRUCE_SLAB);
        plan.put(STORAGE_CHEST, Style.STORAGE.facing(Direction.SOUTH));
    }

    private static void workshop(Map<BlockPos, BlockState> plan) {
        Block oxidized = Blocks.WAXED_WEATHERED_CUT_COPPER;
        Block steel = WBlocks.WREINFORCEDIRON.get();
        Block panel = WBlocks.WCARBONWALLINGGREEN.get();
        for (int z = -7; z <= 4; z++) {
            put(plan, 5, FLOOR, z, z == -1 || z == 0 || z == -4 ? Blocks.CRACKED_STONE_BRICKS : oxidized);
            put(plan, 7, FLOOR, z, z == -4 || z == 1 ? Blocks.COBBLED_DEEPSLATE : Blocks.WAXED_WEATHERED_COPPER_GRATE);
        }
        for (int x = 3; x <= 7; x++) {
            put(plan, x, FLOOR + 1, -7, steel);
            if (x != 4 && x != 6) {
                put(plan, x, FLOOR + 2, -7, panel);
            }
        }
        plan.put(new BlockPos(5, FLOOR + 2, -7), Blocks.WAXED_WEATHERED_COPPER_BULB.defaultBlockState()
                .setValue(BlockStateProperties.LIT, true));
        put(plan, 7, FLOOR + 1, -4, Blocks.SMITHING_TABLE);
        put(plan, 7, FLOOR + 1, -3, Blocks.CRAFTING_TABLE);
        put(plan, 7, FLOOR + 1, -2, Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB);
        put(plan, 7, FLOOR + 2, -2, Blocks.COBWEB);
        put(plan, 3, FLOOR + 1, -7, Blocks.COBBLED_DEEPSLATE_SLAB);
        put(plan, 4, FLOOR + 1, 4, oxidized);
        // Остатки насоса и подвеса над дренажным каналом.
        put(plan, 3, FLOOR + 1, 4, Blocks.COBBLED_DEEPSLATE_SLAB);
        put(plan, 4, FLOOR + 2, 4, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        put(plan, 4, CEILING - 1, 4, oxidized);
        for (int x = 5; x <= 7; x++) {
            put(plan, x, CEILING - 1, 4, x == 6 ? steel : Blocks.WAXED_OXIDIZED_CUT_COPPER);
        }
        put(plan, 6, FLOOR + 2, 4, Blocks.CHAIN);
        put(plan, 6, FLOOR + 1, 4, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        put(plan, 7, FLOOR + 1, 4, steel);
        put(plan, 7, FLOOR + 2, 4, oxidized);
        for (int z = 0; z <= 2; z++) {
            put(plan, 7, FLOOR + 1, z, z == 1 ? Blocks.WAXED_EXPOSED_COPPER_GRATE : steel);
        }
        put(plan, 7, FLOOR + 2, 1, Blocks.GRINDSTONE);
        put(plan, 7, CEILING - 1, 2, Blocks.CHAIN);
        put(plan, 6, FLOOR, 3, Blocks.MOSSY_STONE_BRICKS);
        put(plan, 3, FLOOR + 2, 4, Blocks.COBWEB);
        plan.put(WORKSHOP_CHEST, Style.WORKSHOP.facing(Direction.WEST));
    }

    private static void access(Map<BlockPos, BlockState> plan) {
        for (int x = -2; x <= 2; x++) {
            for (int z = ENTRANCE - 2; z <= ENTRANCE + 2; z++) {
                boolean wall = Math.abs(x) == 2 || Math.abs(z - ENTRANCE) == 2;
                put(plan, x, FLOOR, z, Blocks.COBBLED_DEEPSLATE);
                for (int y = FLOOR + 1; y <= -1; y++) {
                    Block rubble = switch (Math.floorMod(x + 2 * z + y, 5)) {
                        case 0 -> Blocks.CRACKED_STONE_BRICKS;
                        case 1, 2 -> Blocks.MOSSY_COBBLESTONE;
                        default -> Blocks.COBBLESTONE;
                    };
                    put(plan, x, y, z, wall ? rubble : Blocks.AIR);
                }
                if (!wall) {
                    put(plan, x, 0, z, Blocks.AIR);
                    put(plan, x, 1, z, Blocks.AIR);
                }
            }
        }
        coverEntrance(plan);
        // Внизу уцелели обрывки лестницы и часть старого настила.
        put(plan, -1, -3, ENTRANCE + 1, Blocks.COBWEB);
        put(plan, -1, -4, ENTRANCE - 1, Blocks.COBWEB);
        put(plan, -1, -8, ENTRANCE + 1, Blocks.COBWEB);
        put(plan, -1, -5, ENTRANCE - 1, Blocks.SPRUCE_PLANKS);
        put(plan, 0, -5, ENTRANCE - 1, Blocks.SPRUCE_SLAB);
        put(plan, -1, -5, ENTRANCE, Blocks.SPRUCE_SLAB);

        BlockState climbableVines = Blocks.VINE.defaultBlockState().setValue(VineBlock.EAST, true);
        for (int y = FLOOR + 1; y <= -3; y++) {
            plan.put(new BlockPos(1, y, ENTRANCE), climbableVines);
        }
        BlockState fringe = Blocks.VINE.defaultBlockState().setValue(VineBlock.WEST, true);
        for (int y = -5; y <= -2; y++) {
            plan.put(new BlockPos(-1, y, ENTRANCE), fringe);
        }
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y : new int[]{-10, -9, -6, -3, -2}) {
            plan.put(new BlockPos(1, y, ENTRANCE - 1), ladder);
        }

        for (int z = 6; z <= ENTRANCE - 2; z++) {
            for (int x = -1; x <= 1; x++) {
                if (z != ENTRANCE - 2 || x == 0) {
                    put(plan, x, FLOOR, z, Blocks.COBBLED_DEEPSLATE);
                    put(plan, x, CEILING, z, Blocks.CRACKED_STONE_BRICKS);
                    for (int y = FLOOR + 1; y < CEILING; y++) {
                        put(plan, x, y, z, Blocks.AIR);
                    }
                }
            }
        }
        put(plan, -1, FLOOR + 1, 8, Blocks.COBBLED_DEEPSLATE_SLAB);
        put(plan, 1, CEILING - 1, 9, Blocks.COBWEB);

        // Завал только у западной стенки. Между лианами и тоннелем оставлен проход.
        put(plan, -1, FLOOR + 1, ENTRANCE + 1, Blocks.MOSSY_COBBLESTONE);
        put(plan, -1, FLOOR + 2, ENTRANCE + 1, Blocks.SPRUCE_SLAB);
        put(plan, -1, FLOOR + 1, ENTRANCE, Blocks.COBBLED_DEEPSLATE_SLAB);
        put(plan, -1, FLOOR + 1, ENTRANCE - 1, Blocks.CRACKED_STONE_BRICKS);
        put(plan, 0, FLOOR + 1, ENTRANCE + 1, Blocks.MOSSY_COBBLESTONE_SLAB);
        put(plan, -1, -6, ENTRANCE - 1, Blocks.CHAIN);
        put(plan, -1, -7, ENTRANCE - 1, Blocks.CHAIN);

        // Короб под потолком оборван над проржавевшим сливом.
        BlockState duct = Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB.defaultBlockState()
                .setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP);
        for (int z = -2; z <= 8; z++) {
            if (z == 1 || z == 0) continue;
            if (z == 2 || z == 6 || z == -2) {
                put(plan, 1, CEILING - 1, z, Blocks.WAXED_EXPOSED_COPPER_GRATE);
            } else {
                plan.put(new BlockPos(1, CEILING - 1, z), duct);
            }
        }
        put(plan, 1, FLOOR + 2, 2, Blocks.CHAIN);
        put(plan, 1, FLOOR, 2, Blocks.WAXED_OXIDIZED_COPPER_GRATE);
        put(plan, 1, FLOOR, 1, Blocks.MOSSY_STONE_BRICKS);
        put(plan, 1, FLOOR + 1, 1, Blocks.MOSS_CARPET);
        put(plan, -1, CEILING - 1, 5, Blocks.HANGING_ROOTS);
        put(plan, -1, CEILING, 5, Blocks.MOSSY_STONE_BRICKS);
        put(plan, -1, FLOOR, 5, Blocks.MOSSY_COBBLESTONE);
        put(plan, -1, FLOOR + 1, 5, Blocks.MOSS_CARPET);
        put(plan, -1, FLOOR, 4, Blocks.MOSSY_STONE_BRICKS);
        put(plan, -1, FLOOR + 1, 6, Blocks.STONE_BRICK_SLAB);
    }

    private static void coverEntrance(Map<BlockPos, BlockState> plan) {
        // Над шахтой остались поросшие мхом плиты, а люк лежит заподлицо с готовым подходом.
        for (int x = -1; x <= 1; x++) {
            for (int z = ENTRANCE - 1; z <= ENTRANCE + 1; z++) {
                Block cover = x == -1 || z == ENTRANCE + 1 ? Blocks.MOSS_BLOCK : Blocks.MOSSY_STONE_BRICKS;
                put(plan, x, -1, z, cover);
            }
        }
        put(plan, -1, 0, ENTRANCE - 1, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        put(plan, -1, 0, ENTRANCE, Blocks.MOSSY_STONE_BRICK_SLAB);
        put(plan, 0, 0, ENTRANCE + 1, Blocks.MOSS_CARPET);
        put(plan, -2, 0, ENTRANCE, Blocks.MOSSY_COBBLESTONE);
        put(plan, -2, 0, ENTRANCE + 1, Blocks.MOSSY_COBBLESTONE_SLAB);
        put(plan, 1, -1, ENTRANCE + 2, Blocks.CRACKED_STONE_BRICKS);
        Block steel = WBlocks.WREINFORCEDIRON.get();
        put(plan, 2, -1, ENTRANCE, Blocks.MOSSY_STONE_BRICKS);
        put(plan, 2, -2, ENTRANCE, steel);
        put(plan, 0, -2, ENTRANCE, steel);
        put(plan, 0, -3, ENTRANCE, steel);
        put(plan, 1, -2, ENTRANCE + 1, steel);
        plan.put(HATCH, Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.EAST)
                .setValue(TrapDoorBlock.HALF, Half.TOP));
        // Крышка и верхняя перекладина находятся напротив лиан, чтобы не упираться в них при подъёме.
        plan.put(new BlockPos(1, -2, ENTRANCE),
                Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
    }

    private static void ruinedPerimeter(Map<BlockPos, BlockState> plan) {
        // Уцелевший угол ограды и обломок второй стойки оставляют проход к люку открытым.
        Block reinforced = WBlocks.WREINFORCEDSTONE.get();
        put(plan, 2, 0, ENTRANCE - 2, reinforced);
        put(plan, 2, 1, ENTRANCE - 2, WBlocks.WREINFORCEDIRON.get());
        put(plan, 1, 0, ENTRANCE - 2, Blocks.CRACKED_STONE_BRICKS);
        put(plan, 0, 0, ENTRANCE - 2, Blocks.MOSSY_STONE_BRICKS);
        put(plan, -1, 0, ENTRANCE - 2, Blocks.MOSSY_COBBLESTONE_SLAB);
        BlockState fenceEnd = Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true);
        plan.put(new BlockPos(0, 1, ENTRANCE - 2), fenceEnd);
        plan.put(new BlockPos(1, 1, ENTRANCE - 2), fenceEnd.setValue(IronBarsBlock.WEST, true));
        put(plan, 2, 0, ENTRANCE + 2, reinforced);
        put(plan, 1, 0, ENTRANCE + 2, Blocks.MOSSY_COBBLESTONE_SLAB);
    }

    // Остаток козырька на угловой стойке не даёт снегу закрыть люк.
    // Если сверху дерево или чужая постройка, оставляем их и пропускаем только козырёк.
    private static void shelterHatch(WorldGenLevel level, BlockPos base, Rotation rotation,
            Map<BlockPos, BlockState> plan) {
        for (int x = 1; x <= 2; x++) {
            int end = x == 1 ? ENTRANCE : ENTRANCE - 1;
            for (int z = ENTRANCE - 2; z <= end; z++) {
                if (!isFree(level.getBlockState(worldPos(base, rotation, new BlockPos(x, 2, z))))) {
                    return;
                }
            }
        }
        put(plan, 2, 2, ENTRANCE - 2, WBlocks.WREINFORCEDIRON.get());
        put(plan, 1, 2, ENTRANCE - 2, Blocks.DEEPSLATE_TILE_SLAB);
        put(plan, 2, 2, ENTRANCE - 1, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        put(plan, 1, 2, ENTRANCE - 1, Blocks.DEEPSLATE_TILE_SLAB);
        put(plan, 1, 2, ENTRANCE, Blocks.DEEPSLATE_TILE_SLAB);
    }

    private static void wornApproach(WorldGenLevel level, BlockPos base, Rotation rotation, Map<BlockPos, BlockState> plan) {
        int previousHeight = base.getY();
        for (int x = 3; x <= 6; x++) {
            int height = pavingHeight(level, base, rotation, x, ENTRANCE, previousHeight);
            if (height == Integer.MIN_VALUE) {
                break;
            }
            addPaving(plan, base, x, height, ENTRANCE, x <= 4 ? Blocks.ANDESITE : Blocks.COARSE_DIRT);
            for (int offset : new int[]{-1, 1}) {
                if (x == 6 && offset == 1) {
                    continue;
                }
                int z = ENTRANCE + offset;
                int edgeHeight = pavingHeight(level, base, rotation, x, z, height);
                if (edgeHeight != Integer.MIN_VALUE) {
                    Block edge = x == 3 || x == 5 && offset == 1 ? Blocks.COBBLESTONE : Blocks.COARSE_DIRT;
                    addPaving(plan, base, x, edgeHeight, z, edge);
                }
            }
            previousHeight = height;
        }
    }

    private static int pavingHeight(WorldGenLevel level, BlockPos base, Rotation rotation,
            int x, int z, int previousHeight) {
        BlockPos column = worldPos(base, rotation, new BlockPos(x, 0, z));
        int height = level.getHeight(Heightmap.Types.OCEAN_FLOOR, column.getX(), column.getZ());
        BlockPos feet = column.atY(height);
        if (Math.abs(height - previousHeight) > 1 || height <= level.getMinBuildHeight()
                || height + 1 >= level.getMaxBuildHeight() || !isNaturalTerrain(level.getBlockState(feet.below()))
                || !isFree(level.getBlockState(feet)) || !isFree(level.getBlockState(feet.above()))) {
            return Integer.MIN_VALUE;
        }
        return height;
    }

    private static void addPaving(Map<BlockPos, BlockState> plan, BlockPos base, int x, int height, int z, Block block) {
        int y = height - base.getY();
        put(plan, x, y - 1, z, block);
        put(plan, x, y, z, Blocks.AIR);
        put(plan, x, y + 1, z, Blocks.AIR);
    }

    private static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/" + name));
    }

    private static void fillChest(WorldGenLevel level, BlockPos pos, ResourceKey<LootTable> loot, String name, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof wSupplyCrateBlockEntity chest) {
            chest.setLootTable(loot, random.nextLong());
            chest.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
                    .set(DataComponents.CUSTOM_NAME, Component.translatable("container.warstuff." + name)).build());
        }
    }

    private static BlockPos worldPos(BlockPos base, Rotation rotation, BlockPos local) {
        return base.offset(local.rotate(rotation));
    }

    private static void put(Map<BlockPos, BlockState> plan, int x, int y, int z, Block block) {
        plan.put(new BlockPos(x, y, z), block.defaultBlockState());
    }
}
