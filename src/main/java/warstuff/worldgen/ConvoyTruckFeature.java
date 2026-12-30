package warstuff.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import warstuff.block.ConvoyCacheEntity;
import warstuff.item.ConvoyLog.Route;
import warstuff.registry.WBlocks;
import warstuff.registry.WItems;

/** The origin is the passenger-side front wheel. The route always goes outwards. */
public final class ConvoyTruckFeature extends Feature<NoneFeatureConfiguration> {
    public ConvoyTruckFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        return attempt(ctx.level(), ctx.origin(), Direction.from2DDataValue(ctx.random().nextInt(4)));
    }

    // Only after all retries for the primary site fail. Do not consume the feature RNG.
    static boolean fallback(WorldGenLevel level, BlockPos start) {
        int x = (start.getX() & ~15) + 7, z = (start.getZ() & ~15) + 7;
        int roll = ConvoyRoute.serial(level.getSeed(), x, z);
        // A small dry footprint and a clear path to buried soil gate the actual rarity.
        // Wheel stays in the candidate chunk. Even the furthest cache neighbour
        // (20 blocks plus one support check) stays inside the writable 3x3 area.
        for (int step = 0; step < 16; step++) {
            for (int i = 0; i < 4; i++) {
                Direction right = Direction.from2DDataValue((roll + i) & 3);
                BlockPos p = candidate(x, z, right, step);
                int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ());
                if (attempt(level, p.atY(y), right)) return true;
            }
        }
        return false;
    }

    private static BlockPos candidate(int x, int z, Direction right, int step) {
        int along = SiteLayout.wheelOffset(step);
        int cross = SiteLayout.lateralOffset(step);
        return new BlockPos(x, 0, z).relative(right, along).relative(right.getClockWise(), cross);
    }

    private static boolean clear(BlockState state) {
        return state.getFluidState().isEmpty() && !state.hasBlockEntity() && state.canBeReplaced();
    }

    private static boolean soil(BlockState s) {
        return s.getFluidState().isEmpty() && !s.hasBlockEntity()
                && (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL));
    }

    public static boolean attempt(WorldGenLevel w, BlockPos wheel, Direction right) {
        if (w.getLevel().dimension() != Level.OVERWORLD || right.getAxis().isVertical()
                || wheel.getY() < w.getMinBuildHeight() + 6 || wheel.getY() + 6 >= w.getMaxBuildHeight()
                || !CampsiteGround.isLandBiome(w, wheel)) return false;
        Direction front = right.getCounterClockWise();
        var remove = new java.util.ArrayList<BlockPos>();
        var fill = new java.util.ArrayList<BlockPos>();
        for (int u = -5; u <= 1; u++) {
            for (int v = -8; v <= 3; v++) {
                BlockPos p = wheel.relative(right, u).relative(front, v);
                if (!CampsiteGround.isNaturalBase(w.getBlockState(p.below()))) {
                    if (!CampsiteGround.canFill(w, p.below(), w.getBlockState(p.below()))) return false;
                    fill.add(p.below());
                }
                // Allow one layer of soil on slopes, only during natural generation.
                for (int h = 0; h <= 5; h++) {
                    BlockPos q = p.above(h);
                    BlockState state = w.getBlockState(q);
                    if (state.isAir()) continue;
                    if (!clear(state) && !(h == 0 && soil(state) && w instanceof net.minecraft.server.level.WorldGenRegion))
                        return false;
                    remove.add(q);
                }
            }
        }
        int serial = ConvoyRoute.serial(w.getSeed(), wheel.getX(), wheel.getZ());
        int preferred = 12 + serial % 9;
        int distance = 0;
        BlockPos cache = null;
        int y = wheel.getY();
        for (int i = 2; i <= 20; i++) {
            BlockPos p = wheel.relative(right, i).atY(y);
            if (!clear(w.getBlockState(p))) p = p.above();
            else if (clear(w.getBlockState(p.below()))) p = p.below();
            if (Math.abs(p.getY() - wheel.getY()) > 3 || !CampsiteGround.isNaturalBase(w.getBlockState(p.below()))
                    || !clear(w.getBlockState(p)) || !clear(w.getBlockState(p.above()))) break;
            y = p.getY();
            if (i < 12 || Math.abs(i - preferred) >= Math.abs(distance - preferred)) continue;
            BlockPos buried = p.below(2 + (serial & 1));
            if (!validBurial(w, buried, y)) continue;
            distance = i;
            cache = buried;
            if (distance == preferred) break;
        }

        if (cache == null) return false;
        for (var q : remove) w.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        CampsiteGround.fill(w, fill);
        Route route = new Route(wheel, right, distance, serial);
        new Truck(w, wheel, right, front).build(route);
        w.setBlock(cache, WBlocks.CONVOY_CACHE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        if (w.getBlockEntity(cache) instanceof ConvoyCacheEntity box) box.stock(route);
        return true;
    }

    private static boolean validBurial(WorldGenLevel w, BlockPos cache, int y) {
        if (!CampsiteGround.isNaturalBase(w.getBlockState(cache))) return false;
        for (int h = cache.getY() + 1; h < y; h++) if (!soil(w.getBlockState(cache.atY(h)))) return false;
        if (!CampsiteGround.isNaturalBase(w.getBlockState(cache.below()))) return false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!CampsiteGround.isNaturalBase(w.getBlockState(cache.relative(d)))) return false;
        }
        return true;
    }

    private record Truck(WorldGenLevel level, BlockPos wheel, Direction right, Direction front) {
        private BlockPos at(int side, int h, int length) {
            return wheel.relative(right, side).relative(front, length).above(h);
        }

        private void put(int side, int h, int length, Block block) {
            level.setBlock(at(side, h, length), block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        private void slab(int side, int h, int length, Block block, boolean high) {
            level.setBlock(at(side, h, length), block.defaultBlockState()
                    .setValue(SlabBlock.TYPE, high ? SlabType.TOP : SlabType.BOTTOM), Block.UPDATE_CLIENTS);
        }

        void build(Route route) {
            Block paint = Blocks.GREEN_TERRACOTTA;
            Block steel = Blocks.POLISHED_DEEPSLATE;
            Block rim = Blocks.POLISHED_BLACKSTONE_SLAB;
            for (int x = -3; x <= -1; x++) {
                for (int z = -7; z <= 2; z++) {
                    put(x, 1, z, z < -2 ? Blocks.DARK_OAK_PLANKS : steel);
                    if (z >= 0) put(x, 2, z, paint);
                }
                slab(x, 1, 3, rim, true);
                for (int z = -2; z <= 0; z++) slab(x, 4, z, Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB, false);
                put(x, 2, -2, paint);
                put(x, 3, -2, x == -2 ? Blocks.GRAY_STAINED_GLASS : paint);
                if (x != -1) put(x, 3, 0, Blocks.LIGHT_BLUE_STAINED_GLASS);
            }
            put(-2, 2, 2, Blocks.CHISELED_DEEPSLATE);
            put(-2, 2, -1, Blocks.DARK_OAK_SLAB);
            for (int x : new int[]{-4, 0}) {
                for (int z : new int[]{0, -5, -6}) {
                    put(x, 0, z, Blocks.BLACK_CONCRETE);
                    put(x, 1, z, Blocks.POLISHED_BLACKSTONE);
                    slab(x, 2, z, rim, false);
                }
                slab(x, 1, -1, Blocks.SPRUCE_SLAB, false);
                put(x, 2, 2, x == 0 ? Blocks.YELLOW_TERRACOTTA : Blocks.LIGHT_GRAY_TERRACOTTA);
                put(x, 2, 1, paint);
                for (int z = -7; z <= -3; z++) {
                    if (x == 0 && z == -4) continue;
                    if (z != -5 && z != -6) put(x, 2, z, Blocks.SPRUCE_PLANKS);
                    put(x, 3, z, z == -7 || z == -3 ? Blocks.DARK_OAK_FENCE : Blocks.GREEN_WOOL);
                }
                put(x, 3, -2, paint);
                put(x, 3, 0, paint);
            }
            for (int x = -4; x <= 0; x++) {
                for (int z = -7; z <= -3; z++) {
                    if ((z == -5 && x >= -2) || (z == -4 && x == 0)) continue;
                    put(x, 4, z, (x + z + route.serial()) % 4 == 0 ? Blocks.BROWN_WOOL : Blocks.GREEN_WOOL);
                }
            }
            put(-3, 2, -6, Blocks.COMPOSTER);
            put(-1, 2, -4, Blocks.COBWEB);
            put(-4, 2, -1, paint);
            put(-4, 3, -1, Blocks.GRAY_STAINED_GLASS);
            put(-3, 2, -1, Blocks.BROWN_WOOL);
            put(-1, 3, 0, Blocks.COBWEB);
            for (int z = -8; z <= -1; z++) {
                if (z != -3) put(-4, -1, z, Blocks.COARSE_DIRT);
                if (z % 3 != 0) put(0, -1, z, Blocks.COARSE_DIRT);
            }
            BlockPos locker = at(-1, 2, -1);
            level.setBlock(locker, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, right), Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(locker) instanceof BarrelBlockEntity barrel) {
                barrel.setItem(11, route.paper(true));
                barrel.setItem(13, new ItemStack(WItems.METAL_DETECTOR.get()));
                barrel.setItem(15, new ItemStack(WItems.ENTRENCHING_TOOL.get()));
            }
        }
    }
}
