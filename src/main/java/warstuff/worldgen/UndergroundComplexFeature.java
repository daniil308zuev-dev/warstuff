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
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.WarStuff;
import warstuff.block.BlastDoorBlock;
import warstuff.block.ComplexGeneratorBlock;
import warstuff.block.ComplexGeneratorBlockEntity;
import warstuff.block.ComplexLampBlock;
import warstuff.block.ComplexSafeBlock;
import warstuff.block.ComplexSafeBlockEntity;
import warstuff.block.ComplexTerminalBlock;
import warstuff.block.ComplexTerminalBlockEntity;
import warstuff.block.HazardBarrelBlock;
import warstuff.block.ServerRackBlock;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.registry.WBlocks;

/**
 * Секретный подземный комплекс (3.8.0 + расширение 4.0.0).
 *
 * <p>Ярус B1 (y = -12..-8): замаскированный служебный люк, старый склад и мастерская с
 * красной ключ-картой — полностью сохранены ради совместимости и цепочки ключ-карт.</p>
 *
 * <p>Ярус B2 (y = -20..-15): генераторная, казарма, медицинский отсек, оружейная,
 * серверная, командный центр и независимый аварийный выход на поверхность.</p>
 */
public final class UndergroundComplexFeature extends SiteFeature {
    public static final ResourceKey<LootTable> STORAGE_LOOT = loot("underground_complex_storage");
    public static final ResourceKey<LootTable> WORKSHOP_LOOT = loot("underground_complex_workshop");
    public static final ResourceKey<LootTable> BARRACKS_LOOT = loot("complex_barracks");
    public static final ResourceKey<LootTable> MEDBAY_LOOT = loot("complex_medbay");
    public static final ResourceKey<LootTable> GENERATOR_LOCKER_LOOT = loot("complex_generator_locker");
    public static final ResourceKey<LootTable> ARMORY_CRATE_LOOT = loot("complex_armory_crate");
    public static final ResourceKey<LootTable> ARMORY_SAFE_LOOT = loot("complex_armory_safe");
    public static final ResourceKey<LootTable> COMMAND_SAFE_LOOT = loot("complex_command_safe");
    public static final ResourceKey<LootTable> LAB_PREP_LOOT = loot("complex_lab_prep");
    public static final ResourceKey<LootTable> LAB_LOCKER_LOOT = loot("complex_lab_locker");
    public static final ResourceKey<LootTable> LAB_CRATE_LOOT = loot("complex_lab_crate");

    private static final BlockPos STORAGE_CHEST = new BlockPos(-6, -11, -6);
    private static final BlockPos WORKSHOP_CHEST = new BlockPos(7, -10, -4);
    private static final int FLOOR = -12;
    private static final int CEILING = -8;
    private static final int ENTRANCE = 12;
    private static final BlockPos HATCH = new BlockPos(1, -1, ENTRANCE);

    // Ярус B2: 4 блока свободной высоты (-18..-15), компактный контур 27x26 внутри гарантированных 3x3 чанков.
    public static final int FLOOR2 = -19;
    public static final int CEILING2 = -14;
    public static final BlockPos GENERATOR_POS = new BlockPos(0, FLOOR2 + 1, 9);
    public static final BlockPos GENERATOR_LOCKER_POS = new BlockPos(4, FLOOR2 + 1, 10);
    public static final BlockPos BARRACKS_CRATE_POS = new BlockPos(-11, FLOOR2 + 1, 4);
    public static final BlockPos MEDBAY_CRATE_POS = new BlockPos(11, FLOOR2 + 1, 4);
    public static final BlockPos ARMORY_CRATE_POS = new BlockPos(11, FLOOR2 + 1, 10);
    public static final BlockPos ARMORY_SAFE_POS = new BlockPos(11, FLOOR2 + 1, 7);
    public static final BlockPos SERVER_TERMINAL_POS = new BlockPos(11, FLOOR2 + 1, -5);
    public static final BlockPos COMMAND_TERMINAL_POS = new BlockPos(-11, FLOOR2 + 1, -8);
    public static final BlockPos COMMAND_SAFE_POS = new BlockPos(-11, FLOOR2 + 1, -4);
    public static final BlockPos ARMORY_DOOR_POS = new BlockPos(6, FLOOR2 + 1, 8);
    public static final BlockPos SERVER_DOOR_POS = new BlockPos(2, FLOOR2 + 1, -5);
    public static final BlockPos COMMAND_DOOR_POS = new BlockPos(-2, FLOOR2 + 1, -5);
    private static final int[][] EXIT_CANDIDATES = {{-10, 9}, {-10, 10}, {-9, 9}, {-11, 9}, {-10, 8}};

    // Ярус B3 (4.1.0 — химическая лаборатория с зоной заражения и санпропускником).
    public static final int FLOOR3 = -25;
    public static final int CEILING3 = -20;
    public static final BlockPos LAB_HATCH_POS = new BlockPos(4, FLOOR2, 6);
    public static final BlockPos LAB_AIRLOCK_DOOR_POS = new BlockPos(3, FLOOR3 + 1, 5);
    public static final BlockPos LAB_PREP_POS = new BlockPos(9, FLOOR3 + 1, 8);
    public static final BlockPos LAB_LOCKER_POS = new BlockPos(-9, FLOOR3 + 1, 8);
    public static final BlockPos LAB_CRATE_POS = new BlockPos(-9, FLOOR3 + 1, -8);
    public static final BlockPos LAB_BARREL_1 = new BlockPos(-5, FLOOR3 + 1, -4);
    public static final BlockPos LAB_BARREL_2 = new BlockPos(6, FLOOR3 + 1, 1);
    public static final BlockPos LAB_BARREL_3 = new BlockPos(1, FLOOR3 + 1, 1);
    public static final BlockPos LAB_BARREL_4 = new BlockPos(-5, FLOOR3 + 1, 7);
    public static final BlockPos LAB_BARREL_SEALED = new BlockPos(9, FLOOR3 + 1, -8);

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
        if (surface + FLOOR3 < level.getMinBuildHeight() + 4 || surface + 2 >= level.getMaxBuildHeight()) {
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
        if (!validLowerLevel(level, base, rotation)) {
            return Result.UNDERGROUND;
        }

        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        // Ярус B1 (без изменений старых комнат, кейсов и входа).
        chambers(plan);
        storage(plan);
        workshop(plan);
        access(plan);
        ruinedPerimeter(plan);
        shelterHatch(level, base, rotation, plan);
        wornApproach(level, base, rotation, plan);

        // Ярус B2: лестничный марш + 7 новых отсеков + аварийный выход.
        stairwellB1ToB2(plan);
        lowerShell(plan);
        generatorRoom(plan);
        barracks(plan);
        medbay(plan);
        armory(plan);
        serverRoom(plan);
        commandCenter(plan);
        int[] exitSpec = findEmergencyExit(level, base, rotation);
        emergencyExit(plan, exitSpec);

        // Ярус B3 (4.1.0): санпропускник и химическая лаборатория с повреждёнными бочками.
        chemicalLabB3(plan);

        for (BlockPos local : plan.keySet()) {
            BlockState state = level.getBlockState(worldPos(base, rotation, local));
            boolean forbiddenFluid = local.getY() > CEILING2
                    ? !state.getFluidState().isEmpty()
                    : state.getFluidState().is(FluidTags.LAVA);
            if (forbiddenFluid || state.hasBlockEntity()
                    || !(state.canBeReplaced() || isNaturalTerrain(state))) {
                return Result.BLOCKED;
            }
        }
        for (var entry : plan.entrySet()) {
            BlockPos pos = worldPos(base, rotation, entry.getKey());
            level.setBlock(pos, entry.getValue().rotate(rotation), Block.UPDATE_CLIENTS);
        }

        RandomSource rand = context.random();
        long complexSeed = rand.nextLong();
        String armoryPin = ComplexGeneratorBlockEntity.pinFor(complexSeed, 0);
        String commandPin = ComplexGeneratorBlockEntity.pinFor(complexSeed, 1);

        // Старые кейсы B1 (неизменны).
        fillChest(level, worldPos(base, rotation, STORAGE_CHEST), STORAGE_LOOT,
                "underground_complex_storage", rand);
        fillChest(level, worldPos(base, rotation, WORKSHOP_CHEST), WORKSHOP_LOOT,
                "underground_complex_workshop", rand);

        // Новые кейсы B2.
        fillChest(level, worldPos(base, rotation, BARRACKS_CRATE_POS), BARRACKS_LOOT,
                "complex_barracks", rand);
        fillChest(level, worldPos(base, rotation, MEDBAY_CRATE_POS), MEDBAY_LOOT,
                "complex_medbay", rand);
        fillChest(level, worldPos(base, rotation, GENERATOR_LOCKER_POS), GENERATOR_LOCKER_LOOT,
                "complex_generator_locker", rand);
        fillChest(level, worldPos(base, rotation, ARMORY_CRATE_POS), ARMORY_CRATE_LOOT,
                "complex_armory_crate", rand);

        // Кейсы химической лаборатории B3 (4.1.0).
        fillChest(level, worldPos(base, rotation, LAB_PREP_POS), LAB_PREP_LOOT,
                "complex_lab_prep", rand);
        fillChest(level, worldPos(base, rotation, LAB_LOCKER_POS), LAB_LOCKER_LOOT,
                "complex_lab_locker", rand);
        fillChest(level, worldPos(base, rotation, LAB_CRATE_POS), LAB_CRATE_LOOT,
                "complex_lab_crate", rand);

        // Привязка генератора, терминалов и сейфов (включая освещение B3).
        if (level.getBlockEntity(worldPos(base, rotation, GENERATOR_POS)) instanceof ComplexGeneratorBlockEntity gen) {
            BlockPos cornerA = worldPos(base, rotation, new BlockPos(-13, FLOOR3, -13));
            BlockPos cornerB = worldPos(base, rotation, new BlockPos(13, CEILING2, 12));
            gen.bindRegion(cornerA, cornerB);
        }
        if (level.getBlockEntity(worldPos(base, rotation, SERVER_TERMINAL_POS)) instanceof ComplexTerminalBlockEntity srv) {
            srv.setSafeCode(armoryPin);
        }
        if (level.getBlockEntity(worldPos(base, rotation, COMMAND_TERMINAL_POS)) instanceof ComplexTerminalBlockEntity cmd) {
            cmd.setSafeCode(commandPin);
        }
        if (level.getBlockEntity(worldPos(base, rotation, ARMORY_SAFE_POS)) instanceof ComplexSafeBlockEntity safe) {
            safe.seal(armoryPin, ARMORY_SAFE_LOOT, rand.nextLong(), "container.warstuff.complex_safe_armory");
        }
        if (level.getBlockEntity(worldPos(base, rotation, COMMAND_SAFE_POS)) instanceof ComplexSafeBlockEntity safe) {
            safe.seal(commandPin, COMMAND_SAFE_LOOT, rand.nextLong(), "container.warstuff.complex_safe_command");
        }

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
        // Кровля яруса B1 должна оставаться под естественным грунтом, не пересекая пещеры.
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

    /**
     * Ярус B2 лежит глубже (-19..-14): проверяем, что потолок остаётся под рельефом,
     * нет лавы, тайл-энтити и чужих построек. Водонепроницаемая бетонная оболочка B2
     * безопасно отсекает локальные подземные пещеры и грунтовые воды.
     */
    private static boolean validLowerLevel(WorldGenLevel level, BlockPos base, Rotation rotation) {
        for (int x = -13; x <= 13; x += 2) {
            for (int z = -13; z <= 12; z += 2) {
                BlockPos col = worldPos(base, rotation, new BlockPos(x, 0, z));
                int localSurf = level.getHeight(Heightmap.Types.OCEAN_FLOOR, col.getX(), col.getZ());
                if (localSurf < base.getY() + CEILING2 + 1) {
                    return false;
                }
            }
        }
        for (int x = -13; x <= 13; x++) {
            for (int z = -13; z <= 12; z++) {
                for (int y = FLOOR2; y <= CEILING2; y++) {
                    BlockState state = level.getBlockState(worldPos(base, rotation, new BlockPos(x, y, z)));
                    if (state.getFluidState().is(FluidTags.LAVA) || state.hasBlockEntity()
                            || !(state.canBeReplaced() || isNaturalTerrain(state))) {
                        return false;
                    }
                }
            }
        }
        // Проверка объёма яруса B3 (химическая лаборатория): водонепроницаемая оболочка отсекает пещеры и воду, но не лаву.
        for (int x = -11; x <= 11; x++) {
            for (int z = -10; z <= 10; z++) {
                for (int y = FLOOR3; y <= CEILING3; y++) {
                    BlockState state = level.getBlockState(worldPos(base, rotation, new BlockPos(x, y, z)));
                    if (state.getFluidState().is(FluidTags.LAVA) || state.hasBlockEntity()
                            || !(state.canBeReplaced() || isNaturalTerrain(state))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Подбираем безопасную точку выхода аварийной шахты на поверхность (или null, если над шахтой вода/обрыв). */
    private static int[] findEmergencyExit(WorldGenLevel level, BlockPos base, Rotation rotation) {
        for (int[] c : EXIT_CANDIDATES) {
            int ex = c[0], ez = c[1];
            BlockPos col = worldPos(base, rotation, new BlockPos(ex, 0, ez));
            int surf = surfaceUnderLeaves(level, col.getX(), col.getZ());
            int relY = surf - base.getY();
            if (relY < -5 || relY > 9 || surf + 2 >= level.getMaxBuildHeight()) continue;
            if (!CampsiteGround.isLandBiome(level, col.atY(surf))) continue;
            if (!isNaturalTerrain(level.getBlockState(col.atY(surf - 1)))
                    || !isFree(level.getBlockState(col.atY(surf)))
                    || !isFree(level.getBlockState(col.atY(surf + 1)))) continue;
            boolean shaftOk = true;
            for (int dx = -1; dx <= 1 && shaftOk; dx++) {
                for (int dz = -1; dz <= 1 && shaftOk; dz++) {
                    for (int y = CEILING2 + 1; y <= relY - 1; y++) {
                        BlockState st = level.getBlockState(worldPos(base, rotation, new BlockPos(ex + dx, y, ez + dz)));
                        if (!st.getFluidState().isEmpty() || st.hasBlockEntity()
                                || !(st.canBeReplaced() || isNaturalTerrain(st))) {
                            shaftOk = false;
                            break;
                        }
                    }
                }
            }
            if (shaftOk) {
                return new int[]{ex, ez, relY};
            }
        }
        return null;
    }

    private static int surfaceUnderLeaves(WorldGenLevel level, int wx, int wz) {
        int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, wx, wz);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(wx, y - 1, wz);
        while (pos.getY() > level.getMinBuildHeight() + 8) {
            BlockState st = level.getBlockState(pos);
            if (st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS) || st.is(Blocks.VINE) || st.canBeReplaced()) {
                pos.move(0, -1, 0);
            } else {
                break;
            }
        }
        return pos.getY() + 1;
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

    // ==================== ЯРУС B1 (оригинальный) ====================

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
        put(plan, -1, FLOOR, 1, Blocks.MOSSY_COBBLESTONE);
        put(plan, 1, FLOOR, 0, Blocks.CRACKED_DEEPSLATE_TILES);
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

        put(plan, -1, FLOOR + 1, ENTRANCE + 1, Blocks.MOSSY_COBBLESTONE);
        put(plan, -1, FLOOR + 2, ENTRANCE + 1, Blocks.SPRUCE_SLAB);
        put(plan, -1, FLOOR + 1, ENTRANCE, Blocks.COBBLED_DEEPSLATE_SLAB);
        put(plan, -1, FLOOR + 1, ENTRANCE - 1, Blocks.CRACKED_STONE_BRICKS);
        put(plan, 0, FLOOR + 1, ENTRANCE + 1, Blocks.MOSSY_COBBLESTONE_SLAB);
        put(plan, -1, -6, ENTRANCE - 1, Blocks.CHAIN);
        put(plan, -1, -7, ENTRANCE - 1, Blocks.CHAIN);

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
        plan.put(new BlockPos(1, -2, ENTRANCE),
                Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
    }

    private static void ruinedPerimeter(Map<BlockPos, BlockState> plan) {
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

    // ==================== ЯРУС B2 (4.0.0 — СЕКРЕТНЫЙ КОМПЛЕКС) ====================

    /** Двухмаршевая бетонная лестница из северного торца коридора B1 (z = -8) вниз на ярус B2. */
    private static void stairwellB1ToB2(Map<BlockPos, BlockState> plan) {
        Block steel = WBlocks.WREINFORCEDIRON.get();
        Block reinforced = WBlocks.WREINFORCEDSTONE.get();
        // Заполняем каркас лестничной клетки сплошным бетоном/сталью, затем прорезаем марши.
        for (int x = -2; x <= 2; x++) {
            for (int z = -13; z <= -8; z++) {
                for (int y = FLOOR2; y <= CEILING; y++) {
                    if (z == -8 && y >= FLOOR) continue;
                    boolean wall = Math.abs(x) == 2 || z == -13;
                    put(plan, x, y, z, wall ? reinforced : steel);
                }
            }
        }
        // Портал спуска в северной стене коридора B1 (z = -8): проход слева (x = -1), перила справа.
        put(plan, -1, FLOOR, -8, WBlocks.WKEEPCLEAR1.get());
        put(plan, 0, FLOOR, -8, Blocks.DEEPSLATE_TILES);
        put(plan, 1, FLOOR, -8, Blocks.DEEPSLATE_TILES);
        for (int y = FLOOR + 1; y <= CEILING - 1; y++) {
            put(plan, -1, y, -8, Blocks.AIR);
            put(plan, 0, y, -8, y == FLOOR + 1 ? Blocks.IRON_BARS : Blocks.AIR);
            put(plan, 1, y, -8, y == FLOOR + 1 ? Blocks.IRON_BARS : Blocks.AIR);
        }
        put(plan, -1, CEILING, -8, steel);
        put(plan, 0, CEILING, -8, steel);
        put(plan, 1, CEILING, -8, steel);

        // Марш 1 (x = -1, спуск на север z = -9..-11, ступени смотрят на юг: -12, -13, -14).
        BlockState stairSouth = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.SOUTH);
        for (int step = 0; step < 3; step++) {
            int z = -9 - step;
            int sy = FLOOR - step; // -12, -13, -14
            plan.put(new BlockPos(-1, sy, z), stairSouth);
            for (int y = sy + 1; y <= sy + 3; y++) {
                put(plan, -1, y, z, Blocks.AIR);
            }
        }

        // Промежуточная площадка (x = -1..1, z = -12, пол y = -15, воздух -14..-12).
        for (int x = -1; x <= 1; x++) {
            put(plan, x, -15, -12, Blocks.DEEPSLATE_TILES);
            for (int y = -14; y <= -12; y++) {
                put(plan, x, y, -12, Blocks.AIR);
            }
        }

        // Марш 2 (x = 1, спуск на юг z = -11..-8, ступени смотрят на север: -15, -16, -17, -18 -> пол B2 -19).
        BlockState stairNorth = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.NORTH);
        for (int step = 0; step < 4; step++) {
            int z = -11 + step;
            int sy = -15 - step; // -15, -16, -17, -18
            plan.put(new BlockPos(1, sy, z), stairNorth);
            for (int y = sy + 1; y <= sy + 3; y++) {
                put(plan, 1, y, z, Blocks.AIR);
            }
        }
    }

    /** Несущая оболочка, перегородки, центральный коридор и секционные лампы яруса B2. */
    private static void lowerShell(Map<BlockPos, BlockState> plan) {
        Block reinforced = WBlocks.WREINFORCEDSTONE.get();
        Block steel = WBlocks.WREINFORCEDIRON.get();
        Block wallGray = WBlocks.WCARBONWALLINGGRAY.get();
        for (int x = -13; x <= 13; x++) {
            for (int z = -13; z <= 12; z++) {
                // Лестничная шахта (x = -2..2, z = -13..-9) уже сформирована выше.
                if (Math.abs(x) <= 2 && z <= -9) continue;
                boolean outer = Math.abs(x) == 13 || z == -13 || z == 12;
                boolean spineWall = Math.abs(x) == 2 && z <= 5;
                boolean northMidWall = z == -2 && Math.abs(x) >= 2;
                boolean southMidWall = z == 5 && Math.abs(x) >= 2;
                boolean southSplit = (x == -6 || x == 6) && z >= 5;
                boolean wall = outer || spineWall || northMidWall || southMidWall || southSplit;

                Block floor = Math.abs(x) <= 1 ? Blocks.DEEPSLATE_TILES
                        : (Math.floorMod(x + z, 5) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.POLISHED_DEEPSLATE);
                put(plan, x, FLOOR2, z, floor);
                put(plan, x, CEILING2, z, Math.abs(x) <= 1 ? steel : reinforced);
                for (int y = FLOOR2 + 1; y < CEILING2; y++) {
                    Block b = Blocks.AIR;
                    if (outer) {
                        b = y == FLOOR2 + 1 ? reinforced : wallGray;
                    } else if (wall) {
                        b = y == FLOOR2 + 1 || y == CEILING2 - 1 ? steel : wallGray;
                    }
                    put(plan, x, y, z, b);
                }
            }
        }
        // Открытые переходы центрального коридора (доступны без питания с фонариком).
        // Вход в генераторную: x = -1..1, z = 5 (3 блока шириной).
        for (int x = -1; x <= 1; x++) {
            put(plan, x, FLOOR2, 5, WBlocks.WKEEPCLEAR1.get());
            for (int y = FLOOR2 + 1; y <= FLOOR2 + 3; y++) {
                put(plan, x, y, 5, Blocks.AIR);
            }
        }
        // Вход в казарму (x = -2, z = 1..2) и медотсек (x = 2, z = 1..2).
        for (int z : new int[]{1, 2}) {
            put(plan, -2, FLOOR2, z, Blocks.DEEPSLATE_TILES);
            put(plan, 2, FLOOR2, z, Blocks.DEEPSLATE_TILES);
            for (int y = FLOOR2 + 1; y <= FLOOR2 + 2; y++) {
                put(plan, -2, y, z, Blocks.AIR);
                put(plan, 2, y, z, Blocks.AIR);
            }
            put(plan, -2, CEILING2 - 1, z, WBlocks.WCARBONWALLINGGREEN.get());
            put(plan, 2, CEILING2 - 1, z, WBlocks.WCARBONWALLINGCYAN.get());
        }
        // Выход из марша 2 в центральный коридор (x = -1..0, z = -8; на x = 1 стоит нижняя ступень марша 2).
        for (int x = -1; x <= 0; x++) {
            put(plan, x, FLOOR2, -8, Blocks.DEEPSLATE_TILES);
            for (int y = FLOOR2 + 1; y < CEILING2; y++) {
                put(plan, x, y, -8, Blocks.AIR);
            }
        }
        // Нижняя ступень марша 2 на (1, -18, -8) остаётся поверх пола B2 (1, -19, -8), потолок -14.
        put(plan, 1, FLOOR2, -8, Blocks.DEEPSLATE_TILES);
        plan.put(new BlockPos(1, FLOOR2 + 1, -8), Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.NORTH));
        for (int y = FLOOR2 + 2; y < CEILING2; y++) {
            put(plan, 1, y, -8, Blocks.AIR);
        }
        // Силовой кабель-канал под потолком центрального коридора (медная шина).
        for (int z = -7; z <= 5; z++) {
            put(plan, 1, CEILING2 - 1, z, Blocks.WAXED_EXPOSED_COPPER_GRATE);
        }
        // Секция 1: потолочные лампы центрального коридора (исходно выключены!).
        placeLamp(plan, 0, CEILING2 - 1, -5, Direction.NORTH, 1);
        placeLamp(plan, 0, CEILING2 - 1, 1, Direction.NORTH, 1);
    }

    /** 1. Генераторная (x = -5..5, z = 6..11, Секция 1). */
    private static void generatorRoom(Map<BlockPos, BlockState> plan) {
        Block steel = WBlocks.WREINFORCEDIRON.get();
        // Промышленная решётка вокруг дизель-генератора.
        for (int x = -2; x <= 2; x++) {
            for (int z = 8; z <= 10; z++) {
                put(plan, x, FLOOR2, z, (x == 0 && z == 9) ? WBlocks.WKEEPCLEAR1.get() : Blocks.WAXED_WEATHERED_COPPER_GRATE);
            }
        }
        // Резервный дизель-генератор (0, -19, 9) лицом на север.
        plan.put(GENERATOR_POS, WBlocks.COMPLEX_GENERATOR.get().defaultBlockState()
                .setValue(ComplexGeneratorBlock.FACING, Direction.NORTH)
                .setValue(ComplexGeneratorBlock.STAGE, 0));
        // Выхлопная труба и силовой шинопровод по бокам генератора.
        put(plan, -1, FLOOR2 + 1, 9, Blocks.WAXED_COPPER_BLOCK);
        put(plan, -1, FLOOR2 + 2, 9, Blocks.LIGHTNING_ROD);
        put(plan, 1, FLOOR2 + 1, 9, steel);
        put(plan, 1, FLOOR2 + 2, 9, Blocks.CHAIN);
        put(plan, 1, FLOOR2 + 3, 9, Blocks.WAXED_EXPOSED_COPPER_GRATE);
        // Топливные бочки и щиток на южной стене.
        put(plan, -4, FLOOR2 + 1, 11, WBlocks.WCARBONWALLINGRED.get());
        put(plan, -3, FLOOR2 + 1, 11, WBlocks.WCARBONWALLINGRED.get());
        put(plan, -4, FLOOR2 + 2, 11, Blocks.IRON_TRAPDOOR);
        put(plan, 3, FLOOR2 + 1, 11, steel);
        put(plan, 3, FLOOR2 + 2, 11, WBlocks.WCARBONWALLINGYELLOW.get());
        // Ящик генераторной с гарантированной канистрой топлива!
        plan.put(GENERATOR_LOCKER_POS, Style.CARGO.facing(Direction.WEST));
        // Лампы секции 1.
        placeLamp(plan, -3, CEILING2 - 1, 8, Direction.EAST, 1);
        placeLamp(plan, 3, CEILING2 - 1, 8, Direction.EAST, 1);
    }

    /** 2. Казарма (x = -12..-3, z = -1..4, Секция 2, открыта без питания). */
    private static void barracks(Map<BlockPos, BlockState> plan) {
        // Три армейских двухъярусных места вдоль западной и северной стен.
        placeBunk(plan, -12, -1, Direction.EAST);
        placeBunk(plan, -12, 1, Direction.EAST);
        placeBunk(plan, -7, -1, Direction.SOUTH);
        // Полевой стол и табуреты в центре казармы.
        put(plan, -6, FLOOR2 + 1, 2, Blocks.SPRUCE_FENCE);
        put(plan, -6, FLOOR2 + 2, 2, Blocks.SPRUCE_PRESSURE_PLATE);
        put(plan, -7, FLOOR2 + 1, 2, Blocks.SPRUCE_SLAB);
        put(plan, -5, FLOOR2 + 1, 2, Blocks.SPRUCE_SLAB);
        // Шкафчики бойцов у южной стены (z = 4).
        for (int x = -9; x <= -6; x++) {
            put(plan, x, FLOOR2 + 1, 4, WBlocks.WCARBONWALLINGGREEN.get());
            put(plan, x, FLOOR2 + 2, 4, WBlocks.WCARBONWALLINGGREEN.get());
        }
        // Кейс казармы с гарантированным предохранителем #1!
        plan.put(BARRACKS_CRATE_POS, Style.BARRACKS.facing(Direction.EAST));
        placeLamp(plan, -6, CEILING2 - 1, 1, Direction.NORTH, 2);
        placeLamp(plan, -10, CEILING2 - 1, 2, Direction.NORTH, 2);
    }

    private static void placeBunk(Map<BlockPos, BlockState> plan, int x, int z, Direction facing) {
        BlockState head = Blocks.GREEN_BED.defaultBlockState()
                .setValue(BedBlock.FACING, facing)
                .setValue(BedBlock.PART, BedPart.HEAD);
        BlockState foot = Blocks.GREEN_BED.defaultBlockState()
                .setValue(BedBlock.FACING, facing)
                .setValue(BedBlock.PART, BedPart.FOOT);
        BlockPos footPos = new BlockPos(x, FLOOR2 + 1, z);
        BlockPos headPos = footPos.relative(facing);
        plan.put(footPos, foot);
        plan.put(headPos, head);
        // Опорная стойка и верхняя полка армейской двухъярусной койки (без парящих блоков).
        BlockPos postBase = headPos.relative(facing);
        put(plan, postBase.getX(), FLOOR2 + 1, postBase.getZ(), Blocks.SPRUCE_FENCE);
        put(plan, postBase.getX(), FLOOR2 + 2, postBase.getZ(), Blocks.SPRUCE_FENCE);
        put(plan, postBase.getX(), FLOOR2 + 3, postBase.getZ(), Blocks.SPRUCE_FENCE);
        plan.put(footPos.above(2), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM));
        plan.put(headPos.above(2), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM));
    }

    /** 3. Медицинский отсек (x = 3..12, z = -1..4, Секция 2, открыт без питания). */
    private static void medbay(Map<BlockPos, BlockState> plan) {
        // Светлые стерильные панели на внутренней отделке стен медотсека.
        for (int x = 4; x <= 11; x++) {
            put(plan, x, FLOOR2 + 2, -2, WBlocks.WCARBONWALLINGWHITE.get());
        }
        // Две медицинские кушетки с ширмой между ними.
        for (int bx : new int[]{6, 10}) {
            plan.put(new BlockPos(bx, FLOOR2 + 1, 0), Blocks.WHITE_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
            plan.put(new BlockPos(bx, FLOOR2 + 1, -1), Blocks.WHITE_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
        }
        // Ширма между кушетками.
        put(plan, 8, FLOOR2 + 1, -1, Blocks.IRON_BARS);
        put(plan, 8, FLOOR2 + 2, -1, Blocks.IRON_BARS);
        put(plan, 8, FLOOR2 + 1, 0, Blocks.IRON_BARS);
        put(plan, 8, FLOOR2 + 2, 0, Blocks.IRON_BARS);
        // Лабораторная мойка и процедурный столик у южной стены (z = 4).
        put(plan, 5, FLOOR2 + 1, 4, Blocks.WATER_CAULDRON);
        put(plan, 6, FLOOR2 + 1, 4, Blocks.QUARTZ_SLAB);
        put(plan, 7, FLOOR2 + 1, 4, Blocks.QUARTZ_BLOCK);
        put(plan, 7, FLOOR2 + 2, 4, Blocks.BREWING_STAND);
        // Медкейс с гарантированным предохранителем #2!
        plan.put(MEDBAY_CRATE_POS, Style.MEDICAL.facing(Direction.WEST));
        placeLamp(plan, 6, CEILING2 - 1, 1, Direction.NORTH, 2);
        placeLamp(plan, 10, CEILING2 - 1, 2, Direction.NORTH, 2);
    }

    /** 4. Оружейная (x = 7..12, z = 6..11, Секция 3, за гермодверью #1). */
    private static void armory(Map<BlockPos, BlockState> plan) {
        // Гермодверь из генераторной в оружейную (x = 6, z = 8, FACING = WEST наружу в генераторную).
        placeBlastDoor(plan, ARMORY_DOOR_POS, Direction.WEST, 3);
        put(plan, 5, FLOOR2, 8, WBlocks.WKEEPCLEAR1.get());
        // Бронированные решётки-витрины и верстак оружейника.
        for (int z = 6; z <= 11; z++) {
            put(plan, 12, FLOOR2 + 1, z, z == 8 || z == 9 ? Blocks.SMITHING_TABLE : WBlocks.WREINFORCEDIRON.get());
            if (z == 6 || z == 11) {
                put(plan, 12, FLOOR2 + 2, z, Blocks.IRON_BARS);
            }
        }
        put(plan, 12, FLOOR2 + 2, 8, Blocks.GRINDSTONE);
        put(plan, 8, FLOOR2 + 1, 11, WBlocks.WCARBONWALLINGGRAY.get());
        put(plan, 9, FLOOR2 + 1, 11, WBlocks.WCARBONWALLINGGRAY.get());
        // Кейс боеприпасов и бронированный сейф оружейной (код — в серверной).
        plan.put(ARMORY_CRATE_POS, Style.ARMORY.facing(Direction.NORTH));
        plan.put(ARMORY_SAFE_POS, WBlocks.COMPLEX_SAFE.get().defaultBlockState()
                .setValue(ComplexSafeBlock.FACING, Direction.WEST)
                .setValue(ComplexSafeBlock.UNLOCKED, false));
        placeLamp(plan, 9, CEILING2 - 1, 8, Direction.EAST, 3);
    }

    /** 5. Серверная (x = 3..12, z = -12..-3, Секция 3, за гермодверью #2). */
    private static void serverRoom(Map<BlockPos, BlockState> plan) {
        // Гермодверь из центрального коридора (x = 2, z = -5, FACING = WEST наружу в коридор).
        placeBlastDoor(plan, SERVER_DOOR_POS, Direction.WEST, 3);
        put(plan, 1, FLOOR2, -5, WBlocks.WKEEPCLEAR1.get());
        // Фальшпол охлаждения из медных решёток.
        for (int x = 4; x <= 11; x++) {
            for (int z = -11; z <= -4; z++) {
                if (x == 6 || x == 7 || z == -5) {
                    put(plan, x, FLOOR2, z, Blocks.WAXED_WEATHERED_COPPER_GRATE);
                }
            }
        }
        // Два ряда серверных стоек высотой в 2 блока (оживают при подаче питания секции 3!).
        BlockState rackEast = WBlocks.COMPLEX_RACK.get().defaultBlockState()
                .setValue(ServerRackBlock.FACING, Direction.EAST).setValue(ServerRackBlock.POWERED, false);
        BlockState rackWest = WBlocks.COMPLEX_RACK.get().defaultBlockState()
                .setValue(ServerRackBlock.FACING, Direction.WEST).setValue(ServerRackBlock.POWERED, false);
        for (int z : new int[]{-11, -10, -8, -7}) {
            plan.put(new BlockPos(5, FLOOR2 + 1, z), rackEast);
            plan.put(new BlockPos(5, FLOOR2 + 2, z), rackEast);
            plan.put(new BlockPos(9, FLOOR2 + 1, z), rackWest);
            plan.put(new BlockPos(9, FLOOR2 + 2, z), rackWest);
        }
        // Рабочий серверный терминал (содержит код от сейфа оружейной).
        plan.put(SERVER_TERMINAL_POS, WBlocks.COMPLEX_TERMINAL.get().defaultBlockState()
                .setValue(ComplexTerminalBlock.FACING, Direction.WEST)
                .setValue(ComplexTerminalBlock.POWERED, false)
                .setValue(ComplexTerminalBlock.ROLE, ComplexTerminalBlock.Role.SERVER));
        placeLamp(plan, 7, CEILING2 - 1, -9, Direction.NORTH, 3);
        placeLamp(plan, 10, CEILING2 - 1, -5, Direction.NORTH, 3);
    }

    /** 6. Командный центр (x = -12..-3, z = -12..-3, Секция 4, за гермодверью #3). */
    private static void commandCenter(Map<BlockPos, BlockState> plan) {
        // Главная гермодверь командного центра (x = -2, z = -5, FACING = EAST наружу в коридор).
        placeBlastDoor(plan, COMMAND_DOOR_POS, Direction.EAST, 4);
        put(plan, -1, FLOOR2, -5, WBlocks.WKEEPCLEAR1.get());
        // Бронированное смотровое окно в коридор.
        put(plan, -2, FLOOR2 + 2, -7, WBlocks.WREINFORCEDGLASS.get());
        put(plan, -2, FLOOR2 + 2, -8, WBlocks.WREINFORCEDGLASS.get());
        // Тактический штабной стол в центре зала (x = -8..-6, z = -9..-7).
        for (int x = -8; x <= -6; x++) {
            for (int z = -9; z <= -7; z++) {
                put(plan, x, FLOOR2 + 1, z, (x == -7 && z == -8)
                        ? WBlocks.WCARBONWALLINGGREEN.get() : Blocks.POLISHED_DEEPSLATE_SLAB);
                if (x == -7 && z == -8) {
                    put(plan, x, FLOOR2 + 2, z, Blocks.GREEN_CARPET);
                }
            }
        }
        // Командный пульт и настенные щиты.
        put(plan, -12, FLOOR2 + 1, -11, WBlocks.WCARBONWALLINGBLUE.get());
        put(plan, -12, FLOOR2 + 2, -11, WBlocks.WCARBONWALLINGBLUE.get());
        put(plan, -11, FLOOR2 + 1, -12, WBlocks.WREINFORCEDIRON.get());
        put(plan, -10, FLOOR2 + 1, -12, WBlocks.WREINFORCEDIRON.get());
        // Командный терминал (код главного сейфа + выгрузка района поверхности на разведкарту).
        plan.put(COMMAND_TERMINAL_POS, WBlocks.COMPLEX_TERMINAL.get().defaultBlockState()
                .setValue(ComplexTerminalBlock.FACING, Direction.EAST)
                .setValue(ComplexTerminalBlock.POWERED, false)
                .setValue(ComplexTerminalBlock.ROLE, ComplexTerminalBlock.Role.COMMAND));
        // Главный бронированный сейф командного центра.
        plan.put(COMMAND_SAFE_POS, WBlocks.COMPLEX_SAFE.get().defaultBlockState()
                .setValue(ComplexSafeBlock.FACING, Direction.EAST)
                .setValue(ComplexSafeBlock.UNLOCKED, false));
        placeLamp(plan, -7, CEILING2 - 1, -8, Direction.NORTH, 4);
        placeLamp(plan, -10, CEILING2 - 1, -5, Direction.NORTH, 4);
    }

    /** 7. Аварийный выход (x = -12..-7, z = 6..11): всегда открыт и выводит на поверхность без питания. */
    private static void emergencyExit(Map<BlockPos, BlockState> plan, int[] exitSpec) {
        // Всегда открытый механический проём из генераторной (x = -6, z = 8..9).
        for (int z : new int[]{8, 9}) {
            put(plan, -6, FLOOR2, z, WBlocks.WKEEPCLEAR2.get());
            put(plan, -6, FLOOR2 + 1, z, Blocks.AIR);
            put(plan, -6, FLOOR2 + 2, z, Blocks.AIR);
            put(plan, -6, CEILING2 - 1, z, WBlocks.WCARBONWALLINGLIME.get());
        }
        placeLamp(plan, -8, CEILING2 - 1, 8, Direction.EAST, 1);

        if (exitSpec == null) {
            return;
        }
        int ex = exitSpec[0], ez = exitSpec[1], relSurf = exitSpec[2];
        Block reinforced = WBlocks.WREINFORCEDSTONE.get();
        Block steel = WBlocks.WREINFORCEDIRON.get();
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);

        // Вертикальная защищённая шахта от пола B2 (-19) до поверхности (relSurf - 1).
        for (int y = FLOOR2 + 1; y <= relSurf - 1; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    // На уровне B2 (y <= -17) оставляем проём со стороны востока (dx = +1, dz = 0), чтобы свободно зайти на лестницу.
                    if (y <= FLOOR2 + 2 && dx == 1 && dz == 0) {
                        put(plan, ex + dx, y, ez + dz, Blocks.AIR);
                        continue;
                    }
                    boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
                    if (y == relSurf - 1) {
                        put(plan, ex + dx, y, ez + dz, corner ? Blocks.MOSSY_STONE_BRICKS : reinforced);
                    } else {
                        put(plan, ex + dx, y, ez + dz, corner ? reinforced : steel);
                    }
                }
            }
            if (y < relSurf - 1) {
                plan.put(new BlockPos(ex, y, ez), ladder);
            }
        }
        // Механический верхний люк (открывается вручную с любой стороны, без питания).
        plan.put(new BlockPos(ex, relSurf - 1, ez), Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.EAST)
                .setValue(TrapDoorBlock.HALF, Half.TOP));
        put(plan, ex, relSurf, ez, Blocks.AIR);
        put(plan, ex, relSurf + 1, ez, Blocks.AIR);
        put(plan, ex + 1, relSurf, ez, Blocks.AIR);
        put(plan, ex + 1, relSurf + 1, ez, Blocks.AIR);
        // Маркерный бордюр на поверхности.
        put(plan, ex - 1, relSurf, ez, Blocks.MOSSY_STONE_BRICK_SLAB);
    }

    // ==================== ЯРУС B3 (4.1.0 — ХИМИЧЕСКАЯ ЛАБОРАТОРИЯ) ====================

    /**
     * Ярус B3 (y = -25..-20, x = -11..11, z = -10..10):
     * безопасный санпропускник (спуск из генераторной B2 через биолюк), смотровые окна
     * из защитного стекла, гермодверь-шлюз, основная химлаборатория с повреждёнными
     * бочками и склад костюмов химзащиты.
     */
    private static void chemicalLabB3(Map<BlockPos, BlockState> plan) {
        Block reinforced = WBlocks.WREINFORCEDSTONE.get();
        Block steel = WBlocks.WREINFORCEDIRON.get();
        Block whiteWall = WBlocks.WCARBONWALLINGWHITE.get();
        Block grayWall = WBlocks.WCARBONWALLINGGRAY.get();
        Block yellowWall = WBlocks.WCARBONWALLINGYELLOW.get();
        Block hazGlass = WBlocks.WHAZARDGLASS.get();

        // 1. Водонепроницаемая бетонная оболочка и внутренние перегородки B3.
        for (int x = -11; x <= 11; x++) {
            for (int z = -10; z <= 10; z++) {
                boolean outer = Math.abs(x) == 11 || Math.abs(z) == 10;
                boolean southSplit = z == 5 && !outer;
                boolean airlockWestWall = x == 1 && z >= 6 && z <= 9;
                Block floor = (z >= 6 && x >= 2)
                        ? ((x + z) % 2 == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.POLISHED_ANDESITE)
                        : ((x + z) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.SMOOTH_QUARTZ);
                put(plan, x, FLOOR3, z, outer ? reinforced : floor);
                put(plan, x, CEILING3, z, reinforced);
                for (int y = FLOOR3 + 1; y < CEILING3; y++) {
                    Block b = Blocks.AIR;
                    if (outer) {
                        b = y == FLOOR3 + 1 ? yellowWall : (y == CEILING3 - 1 ? grayWall : whiteWall);
                    } else if (southSplit || airlockWestWall) {
                        b = y == FLOOR3 + 1 || y == CEILING3 - 1 ? steel : whiteWall;
                    }
                    put(plan, x, y, z, b);
                }
            }
        }

        // 2. Спуск из генераторной B2 (4, -19, 6) в безопасный санпропускник B3.
        put(plan, 3, FLOOR2, 6, WBlocks.WKEEPCLEAR1.get());
        put(plan, 5, FLOOR2, 6, WBlocks.WKEEPCLEAR1.get());
        put(plan, 4, FLOOR2, 7, WBlocks.WKEEPCLEAR2.get());
        plan.put(LAB_HATCH_POS, Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.SOUTH)
                .setValue(TrapDoorBlock.HALF, Half.TOP));
        BlockState shaftLadder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y = FLOOR3 + 1; y <= CEILING3; y++) {
            put(plan, 4, y, 5, steel);
            plan.put(new BlockPos(4, y, 6), shaftLadder);
        }

        // 3. Герметичная шлюзовая дверь между санпропускником (z = 6..9) и лабораторией (z = -9..4).
        put(plan, 3, FLOOR3, 5, WBlocks.WKEEPCLEAR1.get());
        BlockState airlockLower = Blocks.IRON_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
                .setValue(DoorBlock.OPEN, false)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        plan.put(LAB_AIRLOCK_DOOR_POS, airlockLower);
        plan.put(LAB_AIRLOCK_DOOR_POS.above(), airlockLower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        // Кнопки открытия шлюза с обеих сторон (невозможно оказаться запертым).
        plan.put(new BlockPos(2, FLOOR3 + 2, 6), Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL)
                .setValue(ButtonBlock.FACING, Direction.SOUTH));
        plan.put(new BlockPos(2, FLOOR3 + 2, 4), Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL)
                .setValue(ButtonBlock.FACING, Direction.NORTH));

        // Большое смотровое окно химзащиты из санпропускника в задымлённую лабораторию (x = 5..8, z = 5).
        for (int x = 5; x <= 8; x++) {
            put(plan, x, FLOOR3 + 2, 5, hazGlass);
            put(plan, x, FLOOR3 + 3, 5, hazGlass);
        }
        // Боковое смотровое окно на запад в склад костюмов химзащиты (x = 1, z = 7..8).
        for (int z = 7; z <= 8; z++) {
            put(plan, 1, FLOOR3 + 2, z, hazGlass);
            put(plan, 1, FLOOR3 + 3, z, hazGlass);
        }

        // 4. Оборудование санпропускника (x = 2..10, z = 6..9): дезактивация + шкафчик экипировки.
        put(plan, 8, FLOOR3, 7, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        put(plan, 9, FLOOR3 + 1, 6, Blocks.WATER_CAULDRON);
        put(plan, 9, FLOOR3 + 3, 6, Blocks.IRON_TRAPDOOR);
        put(plan, 6, FLOOR3 + 1, 9, Blocks.QUARTZ_SLAB);
        put(plan, 7, FLOOR3 + 1, 9, Blocks.QUARTZ_BLOCK);
        put(plan, 7, FLOOR3 + 2, 9, Blocks.BREWING_STAND);
        plan.put(LAB_PREP_POS, Style.MEDICAL.facing(Direction.WEST));
        // Дежурный светильник санпропускника (яркий чистый свет) + секционная лампа от генератора.
        plan.put(new BlockPos(6, CEILING3 - 1, 7), Blocks.WAXED_COPPER_BULB.defaultBlockState()
                .setValue(BlockStateProperties.LIT, true));
        placeLamp(plan, 4, CEILING3 - 1, 8, Direction.NORTH, 2);

        // 5. Основная химическая лаборатория (x = -10..10, z = -9..4): столы, реактивы и протекающие бочки.
        // Проход в склад костюмов химзащиты (x = -3..-2, z = 5).
        for (int x : new int[]{-3, -2}) {
            put(plan, x, FLOOR3, 5, WBlocks.WKEEPCLEAR1.get());
            put(plan, x, FLOOR3 + 1, 5, Blocks.AIR);
            put(plan, x, FLOOR3 + 2, 5, Blocks.AIR);
            put(plan, x, CEILING3 - 1, 5, yellowWall);
        }
        // Дренажные решётки вдоль прохода лаборатории.
        for (int x = -8; x <= 8; x += 4) {
            put(plan, x, FLOOR3, 0, Blocks.WAXED_WEATHERED_COPPER_GRATE);
            put(plan, x, FLOOR3, -6, Blocks.WAXED_WEATHERED_COPPER_GRATE);
        }
        // Центральный химический остров (x = -1..2, z = -4..-2).
        for (int x = -1; x <= 2; x++) {
            for (int z = -4; z <= -2; z++) {
                put(plan, x, FLOOR3 + 1, z, (x == 0 && z == -3) ? Blocks.WATER_CAULDRON : Blocks.SMOOTH_QUARTZ);
            }
        }
        put(plan, -1, FLOOR3 + 2, -3, Blocks.BREWING_STAND);
        put(plan, 2, FLOOR3 + 2, -3, Blocks.BREWING_STAND);
        put(plan, 1, FLOOR3 + 2, -2, Blocks.IRON_BARS);

        // Северный аналитический стенд (x = -6..-1, z = -9).
        for (int x = -6; x <= -1; x++) {
            put(plan, x, FLOOR3 + 1, -9, x % 2 == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.QUARTZ_SLAB);
        }
        put(plan, -5, FLOOR3 + 2, -9, Blocks.BREWING_STAND);
        put(plan, -2, FLOOR3 + 2, -9, Blocks.WATER_CAULDRON);

        // Повреждённые бочки с локальными облаками токсичного газа!
        placeBarrel(plan, LAB_BARREL_1, Direction.EAST, true);
        placeBarrel(plan, LAB_BARREL_2, Direction.SOUTH, true);
        placeBarrel(plan, LAB_BARREL_3, Direction.SOUTH, true);
        // Целая (неповреждённая) бочка в углу у стеллажей для контраста.
        placeBarrel(plan, LAB_BARREL_SEALED, Direction.WEST, false);
        put(plan, 10, FLOOR3 + 1, -8, steel);
        put(plan, 10, FLOOR3 + 2, -8, WBlocks.WCARBONWALLINGLIME.get());

        // Контейнер ценных реагентов и наград в глубине заражённого зала.
        plan.put(LAB_CRATE_POS, Style.SIGNALS.facing(Direction.EAST));

        // Освещение лаборатории: дежурный светильник над островом + мощные лампы секции 4 от генератора.
        plan.put(new BlockPos(0, CEILING3 - 1, -3), Blocks.WAXED_COPPER_BULB.defaultBlockState()
                .setValue(BlockStateProperties.LIT, true));
        placeLamp(plan, 0, CEILING3 - 1, -7, Direction.NORTH, 4);
        placeLamp(plan, 0, CEILING3 - 1, 2, Direction.NORTH, 4);
        placeLamp(plan, -6, CEILING3 - 1, -4, Direction.NORTH, 4);
        placeLamp(plan, 6, CEILING3 - 1, -4, Direction.NORTH, 4);
        placeLamp(plan, -6, CEILING3 - 1, 2, Direction.NORTH, 4);
        placeLamp(plan, 6, CEILING3 - 1, 2, Direction.NORTH, 4);

        // 6. Склад костюмов химзащиты и реагентов (x = -10..0, z = 6..9).
        for (int z = 6; z <= 9; z++) {
            put(plan, -10, FLOOR3 + 1, z, z == 8 ? steel : WBlocks.WCARBONWALLINGYELLOW.get());
        }
        placeBarrel(plan, LAB_BARREL_4, Direction.EAST, true);
        plan.put(LAB_LOCKER_POS, Style.STORAGE.facing(Direction.EAST));
        placeLamp(plan, -6, CEILING3 - 1, 7, Direction.EAST, 4);
    }

    private static void placeBarrel(Map<BlockPos, BlockState> plan, BlockPos pos, Direction facing, boolean leaking) {
        plan.put(pos, WBlocks.HAZARD_BARREL.get().defaultBlockState()
                .setValue(HazardBarrelBlock.FACING, facing)
                .setValue(HazardBarrelBlock.LEAKING, leaking));
    }

    private static void placeLamp(Map<BlockPos, BlockState> plan, int x, int y, int z, Direction facing, int section) {
        plan.put(new BlockPos(x, y, z), WBlocks.COMPLEX_LAMP.get().defaultBlockState()
                .setValue(ComplexLampBlock.FACING, facing)
                .setValue(ComplexLampBlock.LIT, false)
                .setValue(ComplexLampBlock.SECTION, section));
    }

    private static void placeBlastDoor(Map<BlockPos, BlockState> plan, BlockPos lower, Direction outward, int section) {
        BlockState base = WBlocks.BLAST_DOOR.get().defaultBlockState()
                .setValue(BlastDoorBlock.FACING, outward)
                .setValue(BlastDoorBlock.OPEN, false)
                .setValue(BlastDoorBlock.POWERED, false)
                .setValue(BlastDoorBlock.SECTION, section);
        plan.put(lower, base.setValue(BlastDoorBlock.HALF, DoubleBlockHalf.LOWER));
        plan.put(lower.above(), base.setValue(BlastDoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/" + name));
    }

    private static void fillChest(WorldGenLevel level, BlockPos pos, ResourceKey<LootTable> loot, String name, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof wSupplyCrateBlockEntity chest) {
            chest.setSiteLoot(loot, random.nextLong());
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
