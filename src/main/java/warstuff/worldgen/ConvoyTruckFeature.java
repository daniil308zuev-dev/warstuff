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
import warstuff.item.ConvoyLog.Role;
import warstuff.registry.WBlocks;
import warstuff.registry.WItems;

/** The origin is the passenger-side front wheel. The route always goes outwards. */
public final class ConvoyTruckFeature extends Feature<NoneFeatureConfiguration> {
    private final Role role;

    public ConvoyTruckFeature() { this(Role.DRIVER); }
    public ConvoyTruckFeature(Role role) {
        super(NoneFeatureConfiguration.CODEC);
        this.role = role;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        return attempt(ctx.level(), ctx.origin(), Direction.from2DDataValue(ctx.random().nextInt(4)), role);
    }

    // Only after all retries for the primary site fail. Do not consume the feature RNG.
    static boolean fallback(WorldGenLevel level, BlockPos start) {
        int x = (start.getX() & ~15) + 7, z = (start.getZ() & ~15) + 7;
        int roll = ConvoyRoute.serial(level.getSeed(), x, z);
        Role preferred = Role.values()[ConvoyRoute.serial(level.getSeed() ^ 0x55F001L, x, z) % 4];
        // If a larger scene cannot fit, keep the first valid driver site as a fallback.
        BlockPos first = null;
        Direction firstSide = null;
        // Wheel stays in the candidate chunk. Even the furthest cache neighbour
        // (20 blocks plus one support check) stays inside the writable 3x3 area.
        for (int step = 0; step < 16; step++) {
            for (int i = 0; i < 4; i++) {
                Direction right = Direction.from2DDataValue((roll + i) & 3);
                BlockPos p = candidate(x, z, right, step);
                int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ());
                if (attempt(level, p.atY(y), right, preferred)) return true;
                if (preferred != Role.DRIVER && first == null && fitsTruck(level, p.atY(y), right)) {
                    first = p.atY(y);
                    firstSide = right;
                }
            }
        }
        return first != null && attempt(level, first, firstSide);
    }

    private static boolean fitsTruck(WorldGenLevel w, BlockPos wheel, Direction right) {
        return plan(w, wheel, right, Role.DRIVER, false);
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
        return attempt(w, wheel, right, Role.DRIVER);
    }

    public static boolean attempt(WorldGenLevel w, BlockPos wheel, Direction right, Role role) {
        return plan(w, wheel, right, role, true);
    }

    private static boolean plan(WorldGenLevel w, BlockPos wheel, Direction right, Role role, boolean commit) {
        if (w.getLevel().dimension() != Level.OVERWORLD || right.getAxis().isVertical()
                || wheel.getY() < w.getMinBuildHeight() + 6 || wheel.getY() + 10 >= w.getMaxBuildHeight()
                || !CampsiteGround.isLandBiome(w, wheel)) return false;
        Direction front = right.getCounterClockWise();
        var remove = new java.util.ArrayList<BlockPos>();
        var fill = new java.util.ArrayList<BlockPos>();
        if (role == Role.SCOUT) {
            // Refuse closed-in observation sites. Both lines of sight need open sky at eye level.
            for (int i = 4; i <= 13; i++) {
                for (int u : new int[]{-3,-1}) {
                    BlockPos q = wheel.relative(front, i).relative(right, u).above(3);
                    if (!clear(w.getBlockState(q)) || !clear(w.getBlockState(q.above()))) return false;
                }
            }
            if (wheel.getY() < w.getSeaLevel() + 6) return false;
        }
        for (int u = role == Role.COMMANDER ? -12 : -5; u <= 1; u++) {
            for (int v = -8; v <= 3; v++) {
                BlockPos p = wheel.relative(right, u).relative(front, v);
                if (!CampsiteGround.isNaturalBase(w.getBlockState(p.below()))) {
                    if (!CampsiteGround.canFill(w, p.below(), w.getBlockState(p.below()))) return false;
                    fill.add(p.below());
                }
                // Allow one layer of soil on slopes, only during natural generation.
                for (int h = 0; h <= (role == Role.SIGNAL ? 9 : 5); h++) {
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
        if (!commit) return true;
        for (var q : remove) w.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        CampsiteGround.fill(w, fill);
        Route route = new Route(wheel, right, distance, serial, role);
        var truck = new Truck(w, wheel, right, front);
        if (role == Role.SCOUT) truck.lookout();
        else truck.build(route);
        if (role == Role.COMMANDER) {
            var second = new Truck(w, wheel.relative(right, -7), right, front);
            second.build(route);
            truck.barricade();
        }
        if (role == Role.SIGNAL) truck.radio();
        truck.stock(route);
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
        }

        void barricade() {
            for (int x = -10; x <= -5; x++) {
                put(x, 0, 3, x == -6 ? Blocks.YELLOW_TERRACOTTA : Blocks.DARK_OAK_PLANKS);
                if (x != -8) put(x, 1, 3, x % 2 == 0 ? Blocks.YELLOW_CONCRETE : Blocks.BLACK_CONCRETE);
            }
            put(-6, 0, 0, Blocks.SPRUCE_PLANKS);
            put(-6, 1, 0, Blocks.SPRUCE_TRAPDOOR);
            put(-5, 0, -3, Blocks.COBWEB);
            put(-6, 0, -5, Blocks.COMPOSTER);
            // White chevron identifies the lead vehicle, with no second loot roll.
            for (int z = -6; z <= -4; z++) put(z == -5 ? -2 : -3, 4, z, Blocks.WHITE_WOOL);
            put(0, 2, 1, Blocks.WHITE_TERRACOTTA);
        }

        void radio() {
            for (int x = -4; x <= 0; x++) {
                for (int z = -7; z <= -3; z++) {
                    if (x == -4 || x == 0 || z == -3 || z == -7) {
                        if (x == 0 && z == -4) continue;
                        for (int h=2;h<=4;h++)
                            put(x,h,z,h==3 && z==-6 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.CYAN_TERRACOTTA);
                    }
                    slab(x,5,z,Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB,false);
                }
            }
            for (int h=5;h<=9;h++) put(-3,h,-6,Blocks.IRON_BARS);
            for (int x=-4;x<=-2;x++) put(x,8,-6,Blocks.IRON_BARS);
            put(-2,2,-5,Blocks.NOTE_BLOCK);
            put(-1,2,-5,Blocks.SPRUCE_SLAB);
            put(-1,2,-4,Blocks.AIR);
            put(1,0,-6,Blocks.DARK_OAK_LOG);
            put(1,1,-6,Blocks.SPRUCE_SLAB);
        }

        void lookout() {
            for (int x=-4;x<=0;x++) {
                for (int z=-4;z<=1;z++) {
                    put(x,0,z,Blocks.SPRUCE_PLANKS);
                    if (x == 0 && z == -1) continue;
                    if (x == 0 || x == -4 || z == 1) put(x,1,z,WBlocks.WFSANDBAGS.get());
                    if ((x == -4 || x == 0) && (z == -4 || z == 1)) {
                        for (int h=2;h<=3;h++) put(x,h,z,Blocks.DARK_OAK_FENCE);
                    }
                    if (x + z != -4 || z == 1)
                        put(x,4,z,(x+z)%3 == 0 ? Blocks.BROWN_WOOL : Blocks.GREEN_WOOL);
                }
            }
            put(-3,1,-3,Blocks.SPRUCE_STAIRS);
            put(-3,1,0,Blocks.CARTOGRAPHY_TABLE);
            put(-1,1,-1,Blocks.SPRUCE_PLANKS);
            put(-4,2,0,Blocks.COBWEB);
            put(0,1,0,Blocks.YELLOW_TERRACOTTA);
            put(0,1,-1,Blocks.SPRUCE_SLAB);
            put(-2,0,-5,Blocks.SPRUCE_SLAB);
        }

        void stock(Route route) {
            BlockPos locker = at(-1, 2, -1);
            level.setBlock(locker, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, right), Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(locker) instanceof BarrelBlockEntity barrel) {
                barrel.setItem(11, route.paper(true));
                barrel.setItem(13, new ItemStack(WItems.METAL_DETECTOR.get()));
                barrel.setItem(15, new ItemStack(WItems.ENTRENCHING_TOOL.get()));
                if (route.role() == Role.SIGNAL) barrel.setItem(22, new ItemStack(WItems.FIELD_RADIO.get()));
            }
        }
    }
}
