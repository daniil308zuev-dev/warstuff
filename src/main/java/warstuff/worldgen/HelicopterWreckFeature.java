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
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;

/** Сбитый вертолёт с проломом в борту, следом удара и обломками на грунте. */
public final class HelicopterWreckFeature extends SiteFeature {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/helicopter_wreck"));
    private static final BlockPos CHEST = new BlockPos(-1, 2, 2);

    public HelicopterWreckFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    Result tryPlace(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (origin.getY() <= level.getMinBuildHeight() || origin.getY() + 7 >= level.getMaxBuildHeight()) {
            return Result.HEIGHT;
        }
        if (!CampsiteGround.isLandBiome(level, origin)) {
            return Result.BIOME;
        }
        Rotation rotation = Rotation.getRandom(context.random());
        // Четыре точки опоры полозьев, допускаем ступень рельефа в два блока.
        int highest = origin.getY();
        int lowest = origin.getY();
        for (int x : new int[]{-2, 2}) {
            for (int z : new int[]{-3, 2}) {
                BlockPos foot = world(origin, rotation, x, 0, z);
                int y = groundHeight(level, foot);
                BlockPos ground = foot.atY(y - 1);
                if (!CampsiteGround.isNaturalBase(level.getBlockState(ground))) {
                    return Result.GROUND;
                }
                highest = Math.max(highest, y);
                lowest = Math.min(lowest, y);
            }
        }
        if (highest - lowest > 2 || highest + 6 >= level.getMaxBuildHeight()) {
            return Result.SLOPE;
        }
        origin = origin.atY(highest);

        Map<BlockPos, BlockState> wreck = new LinkedHashMap<>();
        for (var part : fuselage().entrySet()) {
            wreck.put(origin.offset(part.getKey().rotate(rotation)), part.getValue().rotate(rotation));
        }
        for (int x : new int[]{-2, 2}) {
            for (int z : new int[]{-3, 2}) {
                BlockPos foot = world(origin, rotation, x, 0, z);
                int groundY = groundHeight(level, foot);
                for (int y = groundY; y < foot.getY(); y++) {
                    wreck.put(foot.atY(y), Blocks.DEEPSLATE_TILES.defaultBlockState());
                }
            }
        }
        boolean frontSteps = addBoardingSteps(level, wreck, origin, rotation, 0);
        boolean rearSteps = addBoardingSteps(level, wreck, origin, rotation, 1);
        if (!frontSteps && !rearSteps) {
            return Result.ENTRANCE;
        }
        BlockPos tail = surface(level, world(origin, rotation, 2, 0, 10));
        if (tail == null) {
            return Result.TAIL;
        }
        wreck.put(tail, WBlocks.WREINFORCEDIRON.get().defaultBlockState());
        // Сначала проверяем весь корпус и проход. Необязательные обломки подбирают высоту отдельно.
        for (BlockPos pos : wreck.keySet()) {
            if (!canReplace(level.getBlockState(pos))) {
                return Result.BLOCKED;
            }
        }
        addScuffAndDebris(level, wreck, origin, rotation);
        for (var part : wreck.entrySet()) {
            level.setBlock(part.getKey(), part.getValue(), Block.UPDATE_CLIENTS);
        }
        BlockPos chestPos = origin.offset(CHEST.rotate(rotation));
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest) {
            chest.setLootTable(LOOT, context.random().nextLong());
            chest.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
                    .set(DataComponents.CUSTOM_NAME, Component.translatable("container.warstuff.helicopter_wreck"))
                    .build());
        }
        return Result.OK;
    }

    /** Нос на север, грузовая дверь на восток. */
    private static Map<BlockPos, BlockState> fuselage() {
        Map<BlockPos, BlockState> parts = new LinkedHashMap<>();
        BlockState olive = Blocks.GREEN_TERRACOTTA.defaultBlockState();
        BlockState panels = WBlocks.WCARBONWALLINGGREEN.get().defaultBlockState();
        BlockState metal = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        BlockState glass = Blocks.GRAY_STAINED_GLASS.defaultBlockState();
        BlockState windshield = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        BlockState dark = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState slab = Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState();
        BlockState nose = Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.SOUTH);
        BlockState air = Blocks.AIR.defaultBlockState();

        // Два отдельных полоза с поперечинами, корпус поднят над землёй.
        for (int z = -5; z <= 4; z++) {
            put(parts, -2, 0, z, slab);
            put(parts, 2, 0, z, z == 4 ? metal : slab);
        }
        for (int z : new int[]{-3, 2}) {
            for (int x = -2; x <= 2; x++) {
                put(parts, x, 0, z, dark);
            }
        }
        put(parts, 0, 0, 0, air);

        // Широкий низ, плавное сужение носа и кормы, свободный проход внутри.
        for (int z = -4; z <= 3; z++) {
            for (int x = -2; x <= 2; x++) {
                put(parts, x, 1, z, Math.abs(x) == 2 ? olive : metal);
                put(parts, x, 2, z, air);
                put(parts, x, 3, z, air);
                if (Math.abs(x) <= 1) {
                    put(parts, x, 4, z, olive);
                }
            }
        }
        // Скруглённая кабина: нос выступает на два блока, широкое лобовое стекло.
        for (int x = -1; x <= 1; x++) {
            put(parts, x, 1, -5, nose);
            put(parts, x, 2, -5, olive);
            put(parts, x, 3, -5, windshield);
        }
        put(parts, 0, 1, -6, nose);
        put(parts, 0, 2, -6, panels);
        put(parts, 0, 3, -6, windshield);
        put(parts, 0, 4, -5, nose);
        for (int x : new int[]{-2, 2}) {
            put(parts, x, 2, -4, olive);
            put(parts, x, 3, -4, windshield);
            put(parts, x, 2, -3, panels);
            put(parts, x, 3, -3, windshield);
            put(parts, x, 4, -4, Blocks.DARK_PRISMARINE_SLAB.defaultBlockState());
            put(parts, x, 4, -3, Blocks.DARK_PRISMARINE_SLAB.defaultBlockState());
        }
        put(parts, -1, 2, -4, nose);
        put(parts, 1, 2, -4, nose);
        put(parts, 0, 2, -4, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
        put(parts, 0, 3, -4, air);
        put(parts, 1, 3, -5, air); // выбитое лобовое стекло
        put(parts, 1, 2, -5, metal);
        put(parts, 2, 3, -4, air);
        put(parts, 2, 2, -4, Blocks.WAXED_EXPOSED_CUT_COPPER_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.WEST));
        put(parts, -2, 2, -4, metal);

        for (int z = -2; z <= 3; z++) {
            put(parts, -2, 2, z, z == 1 ? panels : olive);
            put(parts, -2, 3, z, z <= 0 ? glass : olive);
            put(parts, -2, 4, z, Blocks.DARK_PRISMARINE_SLAB.defaultBlockState());
            put(parts, 2, 4, z, z == 2 ? metal : Blocks.DARK_PRISMARINE_SLAB.defaultBlockState());
        }
        // У сорванной двери остались направляющая, оборванная цепь и обгоревший шпангоут.
        BlockState soot = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState rust = Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB.defaultBlockState();
        put(parts, 2, 2, -2, panels);
        put(parts, 2, 3, -2, glass);
        put(parts, 2, 1, -2, dark);
        put(parts, 2, 1, -1, metal);
        put(parts, 2, 4, -1, metal);
        put(parts, 2, 3, -1, Blocks.CHAIN.defaultBlockState());
        put(parts, 2, 4, 0, air);
        put(parts, 2, 4, 1, rust);
        put(parts, 2, 1, 2, soot);
        put(parts, 2, 2, 2, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.SOUTH));
        put(parts, 2, 2, 3, metal);
        put(parts, 2, 3, 3, panels);
        put(parts, 2, 4, 3, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
        put(parts, 1, 4, 2, air);
        put(parts, 1, 4, 3, soot);
        put(parts, -2, 3, 1, air);
        put(parts, -2, 2, 2, panels);
        // Низкие кожухи двигателей оставляют просвет под несущим винтом.
        for (int x : new int[]{-1, 1}) {
            put(parts, x, 5, -2, slab);
            put(parts, x, 5, -1, panels);
            put(parts, x, 5, 0, x < 0 ? metal : soot);
            put(parts, x, 5, 1, x < 0 ? slab : rust);
        }
        // Скамья вдоль целого борта. Кейс у заднего крепления оставляет проход свободным.
        for (int z = -2; z <= 0; z++) {
            put(parts, -1, 2, z, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.WEST));
        }
        put(parts, -1, 2, 1, slab);
        put(parts, -1, 2, 3, metal);
        put(parts, -1, 3, 3, Blocks.IRON_BARS.defaultBlockState());
        put(parts, 1, 2, 3, rust);
        parts.put(CHEST, Style.RESCUE.facing(Direction.EAST));
        for (int x = -1; x <= 1; x++) {
            put(parts, x, 1, 4, olive);
            put(parts, x, 2, 4, olive);
            put(parts, x, 3, 4, x == 0 ? panels : olive);
        }
        put(parts, 0, 4, 4, slab);

        // Узкая хвостовая балка, вертикальный киль и боковой хвостовой винт.
        for (int z = 5; z <= 8; z++) {
            put(parts, 0, 3, z, z == 6 ? panels : olive);
            if (z <= 6) {
                put(parts, 0, 2, z, olive);
            }
        }
        put(parts, -1, 2, 6, slab);
        put(parts, 1, 2, 6, slab);
        put(parts, 0, 4, 7, olive);
        put(parts, 0, 5, 8, Blocks.RED_TERRACOTTA.defaultBlockState());
        put(parts, 0, 4, 8, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        put(parts, 0, 3, 5, metal);
        put(parts, 0, 3, 9, metal); // оборванный конец балки
        put(parts, 1, 4, 8, metal);
        put(parts, 1, 5, 8, Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState());
        put(parts, 1, 3, 8, Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState());
        put(parts, 1, 4, 7, slab);
        put(parts, 1, 4, 9, slab);

        // Длинные тонкие лопасти, одна явно обломана, крепление над крышей.
        put(parts, 0, 5, -1, Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState());
        put(parts, 0, 6, -1, metal);
        BlockState blade = slab.setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState tip = Blocks.CUT_RED_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int x = -7; x <= 5; x++) {
            if (x != 0) {
                put(parts, x, 6, -1, x == 5 ? slab : blade);
            }
        }
        for (int z = -7; z <= -2; z++) {
            put(parts, 0, 6, z, z == -7 ? tip : blade);
        }
        for (int z = 0; z <= 2; z++) {
            put(parts, 0, 6, z, blade);
        }
        return parts;
    }

    /** Вход со стороны сорванной двери. Каждая половина трапа может закончиться на своей высоте. */
    private static boolean addBoardingSteps(WorldGenLevel level, Map<BlockPos, BlockState> wreck,
            BlockPos origin, Rotation rotation, int z) {
        Map<BlockPos, BlockState> steps = new LinkedHashMap<>();
        BlockState stair = Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, rotation.rotate(Direction.WEST));
        BlockState metal = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        steps.put(world(origin, rotation, 2, 0, z), metal);
        steps.put(world(origin, rotation, 2, 1, z), stair);
        // От порога спускаемся на блок за шаг, пока не встретим естественную площадку.
        for (int x = 3; x <= 6; x++) {
            BlockPos ground = surface(level, world(origin, rotation, x, 0, z));
            int stepY = origin.getY() + 3 - x;
            if (ground == null || ground.getY() > stepY + (x == 3 ? 1 : 2)) {
                return false;
            }
            if (ground.getY() > stepY) {
                if (ground.getY() == stepY + 2) {
                    // Борт склона уже на уровне верхней ступени. Продлеваем площадку.
                    steps.put(world(origin, rotation, x - 1, 4 - x, z), metal);
                }
                steps.put(ground, air);
                steps.put(ground.above(), air);
                if (steps.keySet().stream().anyMatch(p -> !canReplace(level.getBlockState(p)))) {
                    return false;
                }
                wreck.putAll(steps);
                return true;
            }
            BlockPos step = ground.atY(stepY);
            for (int y = ground.getY(); y < stepY; y++) {
                steps.put(ground.atY(y), metal);
            }
            steps.put(step, stair);
            steps.put(step.above(), air);
            steps.put(step.above(2), air);
        }
        return false;
    }

    private static void addScuffAndDebris(WorldGenLevel level, Map<BlockPos, BlockState> wreck,
            BlockPos origin, Rotation rotation) {
        // От первого касания хвостом до носа. Земля по краям, тёмная неглубокая колея в середине.
        for (int z = 12; z >= 3; z--) {
            int center = (z - 3) / 3;
            int width = z >= 11 ? 1 : 2;
            for (int dx = -width; dx <= width; dx++) {
                if ((z == 12 && dx != 0) || (z == 9 && dx == -2) || (z == 6 && dx == 2)) {
                    continue;
                }
                Block material = Math.abs(dx) == width ? Blocks.COARSE_DIRT
                        : dx == 0 && z < 11 ? Blocks.TUFF_SLAB : Blocks.GRAVEL;
                scuff(level, wreck, world(origin, rotation, center + dx, 0, z), material);
            }
        }
        for (int x : new int[]{-2, 2}) {
            for (int z = 2; z >= -4; z--) {
                scuff(level, wreck, world(origin, rotation, x, 0, z), Blocks.COARSE_DIRT);
            }
        }
        for (int z = -5; z >= -8; z--) {
            int width = z + 8;
            for (int x = -width; x <= width; x++) {
                Block material = Math.abs(x) == width ? Blocks.COARSE_DIRT
                        : x == 0 ? Blocks.COBBLED_DEEPSLATE_SLAB : Blocks.GRAVEL;
                scuff(level, wreck, world(origin, rotation, x, 0, z), material);
            }
        }

        // Ободранная обшивка и обломок лопасти с той же краской, что на целом конце винта.
        fragment(level, wreck, origin, rotation, 2, 11, WBlocks.WCARBONWALLINGGREEN.get());
        fragment(level, wreck, origin, rotation, 1, 11, Blocks.DARK_PRISMARINE_SLAB);
        fragment(level, wreck, origin, rotation, -2, 7, Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB);
        fragment(level, wreck, origin, rotation, 3, 4, Blocks.POLISHED_BLACKSTONE_SLAB);
        fragment(level, wreck, origin, rotation, 4, 5, Blocks.POLISHED_DEEPSLATE_SLAB);
        fragment(level, wreck, origin, rotation, 4, 6, Blocks.POLISHED_DEEPSLATE_SLAB);
        fragment(level, wreck, origin, rotation, 5, 6, Blocks.POLISHED_DEEPSLATE_SLAB);
        fragment(level, wreck, origin, rotation, 6, 6, Blocks.POLISHED_DEEPSLATE_SLAB);
        fragment(level, wreck, origin, rotation, 6, 7, Blocks.CUT_RED_SANDSTONE_SLAB);
        fragment(level, wreck, origin, rotation, 3, -5, Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB);
    }

    private static void scuff(WorldGenLevel level, Map<BlockPos, BlockState> wreck, BlockPos column, Block material) {
        BlockPos top = surface(level, column);
        if (top == null || !canReplace(level.getBlockState(top))) {
            return;
        }
        // Над пустотой не оставляем ни провал, ни падающий гравий.
        if (!level.getBlockState(top.below(2)).isFaceSturdy(level, top.below(2), Direction.UP)) {
            material = Blocks.COARSE_DIRT;
        }
        if (material instanceof SlabBlock && wreck.containsKey(top)) {
            material = Blocks.TUFF;
        }
        wreck.putIfAbsent(top.below(), material.defaultBlockState());
        wreck.putIfAbsent(top, Blocks.AIR.defaultBlockState());
    }

    private static void fragment(WorldGenLevel level, Map<BlockPos, BlockState> wreck,
            BlockPos origin, Rotation rotation, int x, int z, Block block) {
        BlockPos top = surface(level, world(origin, rotation, x, 0, z));
        if (top == null || !canReplace(level.getBlockState(top)) || !wreck.getOrDefault(top,
                Blocks.AIR.defaultBlockState()).isAir()) {
            return;
        }
        BlockPos support = top.below();
        if (wreck.getOrDefault(support, level.getBlockState(support)).isFaceSturdy(level, support, Direction.UP)) {
            wreck.put(top, block.defaultBlockState());
        }
    }

    private static int groundHeight(WorldGenLevel level, BlockPos column) {
        // В готовом чанке Minecraft больше не обновляет карту высот этапа генерации.
        Heightmap.Types type = level instanceof WorldGenRegion
                ? Heightmap.Types.OCEAN_FLOOR_WG : Heightmap.Types.OCEAN_FLOOR;
        return level.getHeight(type, column.getX(), column.getZ());
    }

    private static BlockPos surface(WorldGenLevel level, BlockPos near) {
        int y = groundHeight(level, near);
        if (Math.abs(y - near.getY()) > 2 || y <= level.getMinBuildHeight() || y + 1 >= level.getMaxBuildHeight()) {
            return null;
        }
        BlockPos top = near.atY(y);
        BlockPos support = top.below();
        BlockState base = level.getBlockState(support);
        return CampsiteGround.isNaturalBase(base) && base.isFaceSturdy(level, support, Direction.UP) ? top : null;
    }

    private static boolean canReplace(BlockState state) {
        return state.canBeReplaced() && state.getFluidState().isEmpty() && !state.hasBlockEntity();
    }

    private static BlockPos world(BlockPos origin, Rotation rotation, int x, int y, int z) {
        return origin.offset(new BlockPos(x, y, z).rotate(rotation));
    }

    private static void put(Map<BlockPos, BlockState> parts, int x, int y, int z, BlockState state) {
        parts.put(new BlockPos(x, y, z), state);
    }
}
