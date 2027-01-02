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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.state.BlockState;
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

/** Заброшенный дорожный блокпост с повреждённым шлагбаумом и будкой охраны. */
public final class CheckpointFeature extends SiteFeature {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "chests/checkpoint"));
    private static final BlockPos CHEST = new BlockPos(4, 1, -1);
    private static final BlockPos SIGN = new BlockPos(2, 2, 3);

    public CheckpointFeature(Codec<NoneFeatureConfiguration> codec) {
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
        Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        Map<BlockPos, BlockState> parts = new LinkedHashMap<>();
        // Износ меняется от места к месту, не затрагивая выбор поворота и лута.
        boolean wornLeft = (origin.hashCode() & 1) == 0;
        road(floor, wornLeft);
        barrier(parts, bags);
        guardhouse(floor, parts);
        BattleScars.weather(parts, origin.asLong());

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
                return Result.GROUND;
            }
            surfaces.put(column, surface);
            highest = Math.max(highest, surface);
            lowest = Math.min(lowest, surface);
        }
        if (highest - lowest > 2) {
            return Result.SLOPE;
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
                    return Result.BLOCKED;
                }
                placement.put(pos, Blocks.COARSE_DIRT.defaultBlockState());
            }
            placement.put(column.atY(highest - 1), entry.getValue());
            // Резервируем свободный рост игрока на проезде и внутри поста.
            for (int y = 0; y <= 2; y++) {
                BlockPos pos = column.atY(highest + y);
                if (!canReplace(level, pos)) {
                    return Result.BLOCKED;
                }
                placement.put(pos, Blocks.AIR.defaultBlockState());
            }
        }
        for (var entry : parts.entrySet()) {
            BlockPos pos = base.offset(entry.getKey().rotate(rotation));
            if (!canReplace(level, pos)) {
                return Result.BLOCKED;
            }
            placement.put(pos, entry.getValue().rotate(rotation));
        }
        addApproaches(level, placement, base, rotation);

        for (var entry : placement.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_CLIENTS);
        }
        markEntrance(level, base.offset(SIGN.rotate(rotation)));
        BlockPos chestPos = base.offset(CHEST.rotate(rotation));
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest) {
            chest.setLootTable(LOOT, context.random().nextLong());
            chest.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
                    .set(DataComponents.CUSTOM_NAME, Component.translatable("container.warstuff.checkpoint"))
                    .build());
        }
        BattleScars.aroundCheckpoint(level, base, rotation, bags);
        return Result.OK;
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

    private static void road(Map<BlockPos, BlockState> floor, boolean wornLeft) {
        for (int z = -5; z <= 5; z++) {
            for (int x = -2; x <= 1; x++) {
                putFloor(floor, x, z, paving(x, z, wornLeft).defaultBlockState());
            }
            if (Math.abs(z) < 5) {
                putFloor(floor, -3, z, Blocks.COARSE_DIRT.defaultBlockState());
            }
            if (Math.abs(z) >= 3) {
                putFloor(floor, 2, z, Blocks.COARSE_DIRT.defaultBlockState());
            }
        }
        for (int z = -3; z <= 3; z++) {
            putFloor(floor, -4, z, (z == 1 ? Blocks.ANDESITE : Blocks.COARSE_DIRT).defaultBlockState());
        }
    }

    private static Block paving(int x, int z, boolean wornLeft) {
        // У стоп-линии одна кромка выбита, две тёмные полосы обрываются перед ней.
        if (z == 2) {
            if (x == (wornLeft ? -2 : 1)) {
                return Blocks.ANDESITE;
            }
            return x == -1 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.SMOOTH_STONE;
        }
        if (z >= 3 && Math.abs(x) == 1) {
            return z == 5 && x == (wornLeft ? -1 : 1) ? Blocks.GRAY_CONCRETE : Blocks.SMOOTH_BASALT;
        }
        if (x == 0 && z % 2 == 0) {
            return z == -2 || z == 4 ? Blocks.YELLOW_TERRACOTTA : Blocks.YELLOW_CONCRETE;
        }
        if ((x == -2 && (z == -4 || z == 4)) || (x == 1 && z == -5)) {
            return Blocks.ANDESITE;
        }
        return Blocks.GRAY_CONCRETE;
    }

    private static void barrier(Map<BlockPos, BlockState> parts, BlockState bags) {
        BlockState stone = WBlocks.WREINFORCEDSTONE.get().defaultBlockState();
        BlockState steel = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        // Уцелевшие секции заканчиваются у пролома. На Z=1 и 2 свободен и нижний ряд.
        for (int z = -3; z <= 0; z++) {
            put(parts, -4, 0, z, z == -3 || z == 0 ? stone : bags);
            put(parts, -4, 1, z, Blocks.IRON_BARS.defaultBlockState()
                    .setValue(IronBarsBlock.NORTH, z > -3)
                    .setValue(IronBarsBlock.SOUTH, z < 0)
                    .setValue(IronBarsBlock.EAST, z == 0));
        }
        put(parts, -4, 0, 3, stone);
        put(parts, -4, 1, 3, Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true));
        put(parts, -3, 0, 3, bags);
        put(parts, -3, 1, 3, bags);
        put(parts, -3, 0, -1, Blocks.IRON_TRAPDOOR.defaultBlockState());
        BlockState barricade = WBlocks.WBARRICADEKC.get().defaultBlockState();
        put(parts, -3, 0, -3, barricade);
        put(parts, 2, 0, -3, barricade);
        put(parts, -2, 0, 3, barricade);

        // Просевшая стрела. Перепад в полблока перекрывает белая секция.
        put(parts, -3, 0, 0, steel);
        put(parts, -3, 1, 0, WBlocks.WKEEPCLEAR1.get().defaultBlockState());
        put(parts, -3, 2, 0, Blocks.REDSTONE_TORCH.defaultBlockState());
        BlockState red = Blocks.RED_NETHER_BRICK_SLAB.defaultBlockState();
        put(parts, -2, 1, 0, red.setValue(SlabBlock.TYPE, SlabType.TOP));
        put(parts, -1, 1, 0, Blocks.QUARTZ_STAIRS.defaultBlockState()
                .setValue(StairBlock.HALF, Half.TOP).setValue(StairBlock.FACING, Direction.EAST));
        put(parts, 0, 1, 0, red);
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
        // Обзор вдоль дороги и через переднее окно с выбитой створкой.
        put(parts, 2, 1, -1, glass);
        put(parts, 2, 1, 0, glass);
        parts.remove(new BlockPos(2, 0, 1));
        parts.remove(new BlockPos(2, 1, 1));
        put(parts, 3, 1, 2, glass);
        put(parts, 4, 1, 2, Blocks.COBWEB.defaultBlockState());
        put(parts, 5, 1, 0, glass);
        put(parts, 3, 1, -2, glass);
        parts.put(SIGN, Blocks.RED_WALL_BANNER.defaultBlockState()
                .setValue(WallBannerBlock.FACING, Direction.SOUTH));

        // Караульный стол, оставленные бумаги и табурет у окна.
        BlockState desk = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP);
        put(parts, 3, 0, -1, desk.setValue(StairBlock.FACING, Direction.WEST));
        put(parts, 4, 0, -1, desk.setValue(StairBlock.FACING, Direction.EAST));
        put(parts, 3, 1, -1, Blocks.WHITE_CARPET.defaultBlockState());
        parts.put(CHEST, Style.CHECKPOINT.facing(Direction.SOUTH));
        put(parts, 4, 0, 1, Blocks.SPRUCE_SLAB.defaultBlockState());
        put(parts, 4, 2, 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        // Край козырька осыпался над дальним окном. Кронштейн оставляет два блока над входом.
        BlockState rim = Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState();
        for (int z = -1; z <= 2; z++) {
            put(parts, 1, 3, z, z == -1 ? Blocks.COBBLESTONE_SLAB.defaultBlockState() : rim);
        }
        put(parts, 1, 2, 2, Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState()
                .setValue(StairBlock.HALF, Half.TOP).setValue(StairBlock.FACING, Direction.EAST));
        put(parts, 2, 3, 2, rim);
        put(parts, 3, 3, 2, rim);
        put(parts, 4, 3, 2, Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState());
        put(parts, 5, 3, 2, rim);
        put(parts, 4, 3, -1, steel);
        put(parts, 4, 4, -1, Blocks.IRON_BARS.defaultBlockState());
        put(parts, 4, 5, -1, Blocks.LIGHTNING_ROD.defaultBlockState());
    }

    private static void markEntrance(WorldGenLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof BannerBlockEntity sign) {
            var patterns = level.registryAccess().registryOrThrow(Registries.BANNER_PATTERN);
            var layers = new BannerPatternLayers.Builder()
                    .add(patterns.getHolderOrThrow(BannerPatterns.STRIPE_MIDDLE), DyeColor.WHITE)
                    .add(patterns.getHolderOrThrow(BannerPatterns.BORDER), DyeColor.RED)
                    .add(patterns.getHolderOrThrow(BannerPatterns.STRIPE_TOP), DyeColor.BLACK)
                    .add(patterns.getHolderOrThrow(BannerPatterns.STRIPE_BOTTOM), DyeColor.BLACK)
                    .build();
            sign.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
                    .set(DataComponents.BANNER_PATTERNS, layers).build());
        }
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
