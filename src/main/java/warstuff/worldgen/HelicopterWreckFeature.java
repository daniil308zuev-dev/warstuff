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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.block.HelicopterPartBlock;
import warstuff.block.HelicopterShape;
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
        wreck.put(tail, debris(HelicopterShape.DOOR, rotation));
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

    /** Нос на север, грузовая дверь на восток. Корпус собран из клеток единой модели. */
    private static Map<BlockPos, BlockState> fuselage() {
        Map<BlockPos, BlockState> parts = new LinkedHashMap<>();
        // Салон и место под днищем должны быть свободны.
        for (int z = -4; z <= 3; z++) {
            for (int x = -2; x <= 2; x++) {
                for (int y = 0; y <= 3; y++) {
                    put(parts, x, y, z, Blocks.AIR.defaultBlockState());
                }
            }
        }
        BlockState part = WBlocks.HELICOPTER_PART.get().defaultBlockState();
        for (int cell = 0; cell < HelicopterShape.BODY; cell++) {
            int[] at = HelicopterShape.CELLS[cell];
            put(parts, at[0], at[1], at[2], cell == HelicopterShape.ENGINE
                    ? WBlocks.HELICOPTER_ENGINE.get().defaultBlockState()
                    : part.setValue(HelicopterPartBlock.CELL, cell));
        }
        parts.put(CHEST, Style.RESCUE.facing(Direction.EAST));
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
        fragment(level, wreck, origin, rotation, 2, 11, HelicopterShape.SKIN);
        fragment(level, wreck, origin, rotation, 1, 11, HelicopterShape.SKIN);
        fragment(level, wreck, origin, rotation, -3, 7, HelicopterShape.SKIN);
        fragment(level, wreck, origin, rotation, 4, 6, HelicopterShape.BLADE);
        fragment(level, wreck, origin, rotation, 5, 6, HelicopterShape.BLADE);
        fragment(level, wreck, origin, rotation, 6, 7, HelicopterShape.BLADE_TIP);
        fragment(level, wreck, origin, rotation, 3, -5, HelicopterShape.SKIN);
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
            BlockPos origin, Rotation rotation, int x, int z, int cell) {
        BlockPos top = surface(level, world(origin, rotation, x, 0, z));
        if (top == null || !canReplace(level.getBlockState(top)) || !wreck.getOrDefault(top,
                Blocks.AIR.defaultBlockState()).isAir()) {
            return;
        }
        BlockPos support = top.below();
        if (wreck.getOrDefault(support, level.getBlockState(support)).isFaceSturdy(level, support, Direction.UP)) {
            wreck.put(top, debris(cell, rotation));
        }
    }

    private static BlockState debris(int cell, Rotation rotation) {
        return WBlocks.HELICOPTER_PART.get().defaultBlockState().setValue(HelicopterPartBlock.CELL, cell).rotate(rotation);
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
