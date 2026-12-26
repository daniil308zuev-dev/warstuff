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
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;

/** Заброшенный дорожный блокпост с повреждённым шлагбаумом и будкой охраны. */
public final class CheckpointFeature extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/checkpoint"));
    private static final BlockPos CHEST = new BlockPos(4, 1, -1);

    public CheckpointFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (!CampsiteGround.isLandBiome(level, origin)) {
            return false;
        }
        Rotation rotation = Rotation.getRandom(context.random());
        float temperature = level.getBiome(origin).value().getBaseTemperature();
        BlockState bags = (temperature >= 1.0F ? WBlocks.WDSANDBAGS
                : temperature <= 0.15F ? WBlocks.WSSANDBAGS : WBlocks.WFSANDBAGS).get().defaultBlockState();
        Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        Map<BlockPos, BlockState> parts = new LinkedHashMap<>();
        road(floor, parts, bags);
        guardhouse(floor, parts);

        // Все опорные столбцы сухие и допускают выравнивание подсыпкой до двух блоков.
        Map<BlockPos, Integer> surfaces = new LinkedHashMap<>();
        int highest = Integer.MIN_VALUE;
        int lowest = Integer.MAX_VALUE;
        for (BlockPos local : floor.keySet()) {
            BlockPos column = origin.offset(local.rotate(rotation));
            int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR, column.getX(), column.getZ());
            BlockPos ground = column.atY(surface - 1);
            if (surface <= level.getMinBuildHeight() || surface + 5 >= level.getMaxBuildHeight()
                    || !CampsiteGround.isNaturalBase(level.getBlockState(ground))) {
                return false;
            }
            surfaces.put(column, surface);
            highest = Math.max(highest, surface);
            lowest = Math.min(lowest, surface);
        }
        if (highest - lowest > 2) {
            return false;
        }
        BlockPos base = origin.atY(highest);
        Map<BlockPos, BlockState> placement = new LinkedHashMap<>();
        for (var entry : floor.entrySet()) {
            BlockPos column = origin.offset(entry.getKey().rotate(rotation));
            int surface = surfaces.get(column);
            // Проверяем будущую подсыпку, включая клетку пола. Вода, постройки и деревья защищены.
            for (int y = surface; y < highest; y++) {
                BlockPos pos = column.atY(y);
                if (!canReplace(level, pos)) {
                    return false;
                }
                placement.put(pos, Blocks.COARSE_DIRT.defaultBlockState());
            }
            placement.put(column.atY(highest - 1), entry.getValue());
            // Резервируем свободный рост игрока на проезде и внутри поста.
            for (int y = 0; y <= 2; y++) {
                BlockPos pos = column.atY(highest + y);
                if (!canReplace(level, pos)) {
                    return false;
                }
                placement.put(pos, Blocks.AIR.defaultBlockState());
            }
        }
        for (var entry : parts.entrySet()) {
            BlockPos pos = base.offset(entry.getKey().rotate(rotation));
            if (!canReplace(level, pos)) {
                return false;
            }
            placement.put(pos, entry.getValue().rotate(rotation));
        }
        addApproaches(level, placement, base, rotation);

        for (var entry : placement.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }
        BlockPos chestPos = base.offset(CHEST.rotate(rotation));
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest) {
            chest.setLootTable(LOOT, context.random().nextLong());
            chest.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
                    .set(DataComponents.CUSTOM_NAME, Component.translatable("container.warstuff.checkpoint"))
                    .build());
        }
        return true;
    }

    /** Короткие подходы продолжают проезд вниз по склону, если грунт свободен. */
    private static void addApproaches(WorldGenLevel level, Map<BlockPos, BlockState> placement,
            BlockPos base, Rotation rotation) {
        for (int sign : new int[]{-1, 1}) {
            Direction inward = sign < 0 ? Direction.SOUTH : Direction.NORTH;
            BlockState stair = Blocks.ANDESITE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, rotation.rotate(inward));
            for (int x = -1; x <= 1; x++) {
                Map<BlockPos, BlockState> approach = new LinkedHashMap<>();
                for (int step = 1; step <= 2; step++) {
                    BlockPos column = base.offset(new BlockPos(x, -step, sign * (5 + step)).rotate(rotation));
                    int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR, column.getX(), column.getZ());
                    if (Math.abs(surface - (column.getY() + 1)) > 2
                            || surface <= level.getMinBuildHeight()
                            || !CampsiteGround.isNaturalBase(level.getBlockState(column.atY(surface - 1)))
                            || !canReplace(level, column.atY(surface))
                            || !canReplace(level, column.atY(surface + 1))) {
                        approach.clear();
                        break;
                    }
                    if (surface > column.getY()) {
                        approach.put(column.atY(surface - 1), Blocks.COARSE_DIRT.defaultBlockState());
                        approach.put(column.atY(surface), Blocks.AIR.defaultBlockState());
                        approach.put(column.atY(surface + 1), Blocks.AIR.defaultBlockState());
                    } else {
                        boolean clear = true;
                        for (int y = surface; y <= column.getY() + 2; y++) {
                            if (!canReplace(level, column.atY(y))) {
                                clear = false;
                                break;
                            }
                        }
                        if (!clear) {
                            approach.clear();
                            break;
                        }
                        for (int y = surface; y < column.getY(); y++) {
                            approach.put(column.atY(y), Blocks.COARSE_DIRT.defaultBlockState());
                        }
                        approach.put(column, stair);
                        approach.put(column.above(), Blocks.AIR.defaultBlockState());
                        approach.put(column.above(2), Blocks.AIR.defaultBlockState());
                    }
                }
                placement.putAll(approach);
            }
        }
    }

    // Проезд вдоль Z, шлагбаум оставил узкий проход рядом с будкой.
    private static void road(Map<BlockPos, BlockState> floor, Map<BlockPos, BlockState> parts, BlockState bags) {
        BlockState concrete = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState worn = Blocks.ANDESITE.defaultBlockState();
        BlockState dirt = Blocks.COARSE_DIRT.defaultBlockState();
        BlockState stone = WBlocks.WREINFORCEDSTONE.get().defaultBlockState();
        BlockState steel = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        for (int z = -5; z <= 5; z++) {
            for (int x = -2; x <= 1; x++) {
                BlockState paving = concrete;
                if (x == 0 && z % 2 == 0) {
                    paving = Blocks.YELLOW_CONCRETE.defaultBlockState();
                } else if (x == -2 && z == -4 || x == 1 && z == 3 || x == -1 && z == 5) {
                    paving = worn;
                }
                putFloor(floor, x, z, paving);
            }
            if (z != -5 && z != 5) {
                putFloor(floor, -3, z, dirt);
            }
            if (Math.abs(z) >= 3) {
                putFloor(floor, 2, z, dirt);
            }
        }
        // Укреплённый карман со стороны старого ограждения: часть решётки сорвана.
        for (int z = -3; z <= 3; z++) {
            putFloor(floor, -4, z, dirt);
            put(parts, -4, 0, z, z == -3 || z == 0 || z == 3 ? stone : bags);
            if (z != 1 && z != 2) {
                BlockState fence = Blocks.IRON_BARS.defaultBlockState()
                        .setValue(IronBarsBlock.NORTH, z > -3 && z <= 0)
                        .setValue(IronBarsBlock.SOUTH, z < 0);
                put(parts, -4, 1, z, fence);
            }
        }
        put(parts, -3, 0, -3, WBlocks.WBARRICADEKC.get().defaultBlockState());
        put(parts, -3, 0, 3, bags);
        put(parts, -3, 1, 3, bags);
        put(parts, -3, 0, 0, steel);
        put(parts, -3, 1, 0, WBlocks.WKEEPCLEAR1.get().defaultBlockState());
        put(parts, -2, 1, 0, Blocks.RED_NETHER_BRICK_SLAB.defaultBlockState());
        put(parts, -1, 1, 0, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
        put(parts, 0, 1, 0, Blocks.RED_NETHER_BRICK_SLAB.defaultBlockState());
        put(parts, 1, 0, -2, WBlocks.WBARRICADEKC.get().defaultBlockState());
        put(parts, -2, 0, 3, WBlocks.WBARRICADEKC.get().defaultBlockState());
    }

    private static void guardhouse(Map<BlockPos, BlockState> floor, Map<BlockPos, BlockState> parts) {
        BlockState steel = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        BlockState panels = WBlocks.WCARBONWALLINGGREEN.get().defaultBlockState();
        BlockState stone = WBlocks.WREINFORCEDSTONE.get().defaultBlockState();
        BlockState glass = WBlocks.WREINFORCEDGLASS.get().defaultBlockState();
        BlockState roof = Blocks.STONE_BRICK_SLAB.defaultBlockState();
        for (int x = 2; x <= 5; x++) {
            for (int z = -2; z <= 2; z++) {
                putFloor(floor, x, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
                boolean side = x == 2 || x == 5;
                boolean end = z == -2 || z == 2;
                if (side || end) {
                    put(parts, x, 0, z, side && end ? steel : stone);
                    put(parts, x, 1, z, side && end ? steel : panels);
                    put(parts, x, 2, z, side && end ? steel : panels);
                }
                put(parts, x, 3, z, (x == 5 && z == -1) ? Blocks.COBBLESTONE_SLAB.defaultBlockState() : roof);
            }
        }
        // Наблюдательное окно над дорогой, вход рядом и разбитое стекло с тыльной стороны.
        put(parts, 2, 1, -1, glass);
        put(parts, 2, 1, 0, glass);
        parts.remove(new BlockPos(2, 0, 1));
        parts.remove(new BlockPos(2, 1, 1));
        put(parts, 3, 1, 2, glass);
        parts.remove(new BlockPos(4, 1, 2));
        put(parts, 5, 1, 0, glass);
        put(parts, 3, 0, -1, Blocks.SPRUCE_SLAB.defaultBlockState());
        put(parts, 4, 0, 1, Blocks.LANTERN.defaultBlockState());
        put(parts, 4, 0, -1, Blocks.SPRUCE_PLANKS.defaultBlockState());
        parts.put(CHEST, Style.CHECKPOINT.facing(Direction.SOUTH));
        // Козырёк и мачта над будкой.
        for (int z = -2; z <= 2; z++) {
            put(parts, 1, 3, z, roof);
        }
        put(parts, 4, 3, -1, steel);
        put(parts, 4, 4, -1, Blocks.IRON_BARS.defaultBlockState());
        put(parts, 4, 5, -1, Blocks.LIGHTNING_ROD.defaultBlockState());
    }

    private static boolean canReplace(WorldGenLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.canBeReplaced() && state.getFluidState().isEmpty() && !state.hasBlockEntity();
    }

    private static void putFloor(Map<BlockPos, BlockState> map, int x, int z, BlockState state) {
        put(map, x, -1, z, state);
    }

    private static void put(Map<BlockPos, BlockState> map, int x, int y, int z, BlockState state) {
        map.put(new BlockPos(x, y, z), state);
    }
}
