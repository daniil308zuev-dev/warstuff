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
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import warstuff.block.ConvoyCacheEntity;
import warstuff.block.TruckPartBlock;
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
                int y = surfaceY(level, p.getX(), p.getZ());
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
        return state.getFluidState().isEmpty() && !state.hasBlockEntity()
                && (state.canBeReplaced() || state.is(Blocks.SNOW));
    }

    private static boolean naturalFoliage(BlockState state) {
        return state.getFluidState().isEmpty() && !state.hasBlockEntity()
                && ((state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT)
                && !state.getValue(LeavesBlock.PERSISTENT)) || state.is(Blocks.VINE));
    }

    /** Steps down past natural forest canopy leaves to find actual ground surface. */
    private static int surfaceY(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        if (!(level instanceof net.minecraft.server.level.WorldGenRegion) || y <= level.getMinBuildHeight()) return y;
        int limit = Math.max(level.getMinBuildHeight() + 2, y - 24);
        while (y > limit) {
            BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));
            if (below.isAir() || clear(below) || naturalFoliage(below)) y--;
            else break;
        }
        return y;
    }

    private static boolean soil(BlockState s) {
        return s.getFluidState().isEmpty() && !s.hasBlockEntity()
                && (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK));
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
                // Allow one layer of soil on slopes and overhanging natural canopy leaves during natural worldgen.
                boolean worldgen = w instanceof net.minecraft.server.level.WorldGenRegion;
                for (int h = 0; h <= (role == Role.SIGNAL ? 9 : 5); h++) {
                    BlockPos q = p.above(h);
                    BlockState state = w.getBlockState(q);
                    if (state.isAir()) continue;
                    if (!clear(state) && !(worldgen && ((h == 0 && soil(state)) || (h >= 2 && naturalFoliage(state)))))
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
        boolean worldgen = w instanceof net.minecraft.server.level.WorldGenRegion;
        for (int i = 2; i <= 20; i++) {
            BlockPos col = wheel.relative(right, i);
            BlockPos p = col.atY(y);
            if (!w.getFluidState(p).isEmpty() || !w.getFluidState(p.below()).isEmpty()) break;
            if (worldgen) {
                int sy = surfaceY(w, col.getX(), col.getZ());
                p = col.atY(sy);
                if (!w.getFluidState(p).isEmpty() || !w.getFluidState(p.below()).isEmpty()) break;
                if (Math.abs(sy - wheel.getY()) > 3) {
                    if (i < 12 && Math.abs(sy - wheel.getY()) <= 5) continue;
                    break;
                }
                y = sy;
                if (i < 12) continue;
                if (!CampsiteGround.isNaturalBase(w.getBlockState(p.below()))
                        || !(clear(w.getBlockState(p)) || naturalFoliage(w.getBlockState(p)))
                        || !(clear(w.getBlockState(p.above())) || naturalFoliage(w.getBlockState(p.above())))) continue;
            } else {
                if (!clear(w.getBlockState(p))) p = p.above();
                else if (clear(w.getBlockState(p.below()))) p = p.below();
                if (Math.abs(p.getY() - wheel.getY()) > 3 || !CampsiteGround.isNaturalBase(w.getBlockState(p.below()))
                        || !clear(w.getBlockState(p)) || !clear(w.getBlockState(p.above()))) break;
                y = p.getY();
                if (i < 12) continue;
            }
            if (distance != 0 && Math.abs(i - preferred) >= Math.abs(distance - preferred)) continue;
            int prefDepth = 2 + (serial & 1);
            BlockPos buried = p.below(prefDepth);
            if (!validBurial(w, buried, y)) {
                if (prefDepth == 3 && validBurial(w, p.below(2), y)) buried = p.below(2);
                else continue;
            }
            distance = i;
            cache = buried;
            if (distance == preferred) break;
        }

        if (cache == null) return false;
        if (!commit) return true;
        for (var q : remove) w.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        CampsiteGround.fill(w, fill);
        Route route = new Route(wheel, right, distance, serial, role);
        Camo camo = Camo.forBiome(w, wheel);
        var truck = new Truck(w, wheel, right, front, camo);
        if (role == Role.SCOUT) truck.lookout();
        else truck.build(route, role == Role.COMMANDER);
        if (role == Role.COMMANDER) {
            var second = new Truck(w, wheel.relative(right, -7), right, front, camo);
            second.build(route, false);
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

    private record Camo(Block bags, Block net, Block canvas, Block barricade) {
        static Camo forBiome(WorldGenLevel level, BlockPos pos) {
            float temp = level.getBiome(pos).value().getBaseTemperature();
            if (temp >= 1.0F) {
                return new Camo(WBlocks.WDSANDBAGS.get(), WBlocks.DCAMONET.get(),
                        WBlocks.WTENTCANVAS_D.get(), WBlocks.WDBARRICADEKC.get());
            }
            if (temp <= 0.15F) {
                return new Camo(WBlocks.WSSANDBAGS.get(), WBlocks.SCAMONET.get(),
                        WBlocks.WTENTCANVAS_S.get(), WBlocks.WSBARRICADEKC.get());
            }
            return new Camo(WBlocks.WFSANDBAGS.get(), WBlocks.FCAMONET.get(),
                    WBlocks.WTENTCANVAS_F.get(), WBlocks.WFBARRICADEKC.get());
        }
    }

    private record Truck(WorldGenLevel level, BlockPos wheel, Direction right, Direction front, Camo camo) {
        private BlockPos at(int side, int h, int length) {
            return wheel.relative(right, side).relative(front, length).above(h);
        }

        private void put(int side, int h, int length, Block block) {
            level.setBlock(at(side, h, length), block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        private void set(int side, int h, int length, BlockState state) {
            level.setBlock(at(side, h, length), state, Block.UPDATE_CLIENTS);
        }

        private void slab(int side, int h, int length, Block block, boolean high) {
            level.setBlock(at(side, h, length), block.defaultBlockState()
                    .setValue(SlabBlock.TYPE, high ? SlabType.TOP : SlabType.BOTTOM), Block.UPDATE_CLIENTS);
        }

        void build(Route route, boolean marked) {
            Direction left = right.getOpposite();
            Direction back = front.getOpposite();
            BlockState body = WBlocks.TRUCK_BODY.get().defaultBlockState();
            BlockState bodyStripe = body.setValue(TruckPartBlock.Panel.STRIPE, Boolean.TRUE);
            BlockState bed = WBlocks.TRUCK_BED.get().defaultBlockState();
            BlockState floorSteel = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
            BlockState leftWheel = WBlocks.TRUCK_WHEEL.get().defaultBlockState().setValue(TruckPartBlock.FACING, left);
            BlockState rightWheel = WBlocks.TRUCK_WHEEL.get().defaultBlockState().setValue(TruckPartBlock.FACING, right);
            BlockState axleShaft = WBlocks.TRUCK_CHASSIS.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.LEFT);
            BlockState axleDiff = WBlocks.TRUCK_CHASSIS.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.CENTER);
            BlockState tankLeft = WBlocks.TRUCK_CHASSIS.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, left)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.RIGHT);
            BlockState tankRight = WBlocks.TRUCK_CHASSIS.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, right)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.RIGHT);
            BlockState bumperLeft = WBlocks.TRUCK_BUMPER.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.LEFT);
            BlockState bumperCenter = WBlocks.TRUCK_BUMPER.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.CENTER);
            BlockState bumperRight = WBlocks.TRUCK_BUMPER.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.RIGHT);
            BlockState grilleLeft = WBlocks.TRUCK_GRILLE.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.LEFT)
                    .setValue(TruckPartBlock.Grille.LOWER, Boolean.FALSE);
            BlockState grilleCenter = WBlocks.TRUCK_GRILLE.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.CENTER)
                    .setValue(TruckPartBlock.Grille.LOWER, Boolean.FALSE);
            BlockState grilleRight = WBlocks.TRUCK_GRILLE.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.RIGHT)
                    .setValue(TruckPartBlock.Grille.LOWER, Boolean.FALSE);
            BlockState grilleLeftLow = grilleLeft.setValue(TruckPartBlock.Grille.LOWER, Boolean.TRUE);
            BlockState grilleCenterLow = grilleCenter.setValue(TruckPartBlock.Grille.LOWER, Boolean.TRUE);
            BlockState grilleRightLow = grilleRight.setValue(TruckPartBlock.Grille.LOWER, Boolean.TRUE);
            BlockState frontFender = WBlocks.TRUCK_FENDER.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.LEFT);
            BlockState archFender = WBlocks.TRUCK_FENDER.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.CENTER);
            BlockState rearLamp = WBlocks.TRUCK_FENDER.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.RIGHT);
            BlockState hoodLeft = WBlocks.TRUCK_HOOD.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.LEFT);
            BlockState hoodCenter = WBlocks.TRUCK_HOOD.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.CENTER);
            BlockState hoodRight = WBlocks.TRUCK_HOOD.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.RIGHT);
            BlockState pillarLeft = WBlocks.TRUCK_PILLAR.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Variant.ALT, Boolean.FALSE);
            BlockState pillarRight = WBlocks.TRUCK_PILLAR.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Variant.ALT, Boolean.TRUE);
            BlockState doorLeft = WBlocks.TRUCK_DOOR.get().defaultBlockState().setValue(TruckPartBlock.FACING, left);
            BlockState dashWheel = WBlocks.TRUCK_DASH.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, back)
                    .setValue(TruckPartBlock.Variant.ALT, Boolean.FALSE);
            BlockState dashConsole = WBlocks.TRUCK_DASH.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, back)
                    .setValue(TruckPartBlock.Variant.ALT, Boolean.TRUE);
            BlockState windFront = WBlocks.TRUCK_WINDSHIELD.get().defaultBlockState().setValue(TruckPartBlock.FACING, front);
            BlockState windLeft = WBlocks.TRUCK_WINDSHIELD.get().defaultBlockState().setValue(TruckPartBlock.FACING, left);
            BlockState windRear = WBlocks.TRUCK_WINDSHIELD.get().defaultBlockState().setValue(TruckPartBlock.FACING, back);
            BlockState roofLeft = WBlocks.TRUCK_ROOF.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.LEFT);
            BlockState roofCenter = WBlocks.TRUCK_ROOF.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.CENTER);
            BlockState roofRightSide = WBlocks.TRUCK_ROOF.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, back)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.LEFT);
            BlockState roofRightStack = WBlocks.TRUCK_ROOF.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.RIGHT);
            BlockState slatsLeft = WBlocks.TRUCK_SLATS.get().defaultBlockState().setValue(TruckPartBlock.FACING, left);
            BlockState slatsRight = WBlocks.TRUCK_SLATS.get().defaultBlockState().setValue(TruckPartBlock.FACING, right);
            BlockState seat = WBlocks.TRUCK_SEAT.get().defaultBlockState().setValue(TruckPartBlock.FACING, front);
            BlockState cabStep = WBlocks.TRUCK_STEP.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, left)
                    .setValue(TruckPartBlock.Variant.ALT, Boolean.FALSE);
            BlockState tailgate = WBlocks.TRUCK_STEP.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Variant.ALT, Boolean.TRUE);

            // 6x6 wheels, steel axles with center differentials and saddle fuel tanks.
            for (int z : new int[]{0, -5, -6}) {
                set(-4, 0, z, leftWheel);
                set(-3, 0, z, axleShaft);
                set(-2, 0, z, axleDiff);
                set(-1, 0, z, axleShaft);
                set(0, 0, z, rightWheel);
            }
            set(-4, 0, -1, tankLeft);
            set(-4, 0, -2, tankLeft);
            set(0, 0, -2, tankRight);

            // Full-width M35A2 olive slab bumper with front recovery tow shackles.
            set(-4, 0, 3, bumperLeft);
            set(-3, 0, 3, bumperCenter);
            set(-2, 0, 3, bumperCenter);
            set(-1, 0, 3, bumperCenter);
            set(0, 0, 3, bumperRight);

            // Sloped front fenders with amber turn signals, full-height wire-mesh radiator grille & rounded hood.
            set(-4, 1, 2, frontFender);
            set(0, 1, 2, frontFender);
            set(-4, 1, 1, archFender);
            set(0, 1, 1, archFender);
            set(-3, 1, 2, grilleLeftLow);
            set(-2, 1, 2, grilleCenterLow);
            set(-1, 1, 2, grilleRightLow);
            for (int x = -3; x <= -1; x++) set(x, 1, 1, body);
            set(-3, 2, 2, grilleLeft);
            set(-2, 2, 2, grilleCenter);
            set(-1, 2, 2, grilleRight);
            set(-3, 2, 1, hoodLeft);
            set(-2, 2, 1, hoodCenter);
            set(-1, 2, 1, hoodRight);

            // Cab: cowl, analog dashboard + 3D steering wheel, split windshield, A-pillars & exhaust stack.
            for (int z = -2; z <= 0; z++) {
                for (int x = -3; x <= -1; x++) set(x, 1, z, floorSteel);
                set(-4, 4, z, roofLeft);
                set(-3, 4, z, roofCenter);
                set(-2, 4, z, roofCenter);
                set(-1, 4, z, roofCenter);
                set(0, 4, z, z == 0 ? roofRightStack : roofRightSide);
            }
            set(-4, 1, 0, marked ? bodyStripe : body);
            set(0, 1, 0, marked ? bodyStripe : body);
            set(-4, 2, 0, marked ? bodyStripe : body);
            set(0, 2, 0, marked ? bodyStripe : body);
            set(-3, 2, 0, dashWheel);
            set(-2, 2, 0, dashConsole);
            set(-1, 2, 0, dashConsole);
            set(-4, 3, 0, pillarLeft);
            set(-3, 3, 0, windFront);
            set(-2, 3, 0, windFront);
            set(-1, 3, 0, windFront);
            set(0, 3, 0, pillarRight);

            // Cab interior: left stamped door & window, open right doorway with running board, seat & locker slot.
            set(-4, 1, -1, body);
            set(0, 1, -1, cabStep);
            set(-4, 2, -1, doorLeft);
            set(-4, 3, -1, windLeft);
            set(-3, 2, -1, seat);

            // Cab rear wall with observation window.
            set(-4, 1, -2, body);
            set(0, 1, -2, body);
            for (int x = -4; x <= 0; x++) {
                set(x, 2, -2, body);
                set(x, 3, -2, x == -2 ? windRear : body);
            }

            // Cargo bed: oak-and-steel flatbed, rear taillights, open-slat troop racks & dropped tailgate.
            for (int z = -7; z <= -3; z++) {
                for (int x = -3; x <= -1; x++) set(x, 1, z, bed);
                BlockState sideRail = z == -7 ? rearLamp : (marked && z == -4 ? bodyStripe : body);
                set(-4, 1, z, sideRail);
                set(0, 1, z, sideRail);
                set(-4, 2, z, slatsLeft);
                set(0, 2, z, slatsRight);
            }
            for (int x = -3; x <= -1; x++) set(x, 1, -8, tailgate);

            // Sweeping arched torn tarpaulin over the front/mid cargo bed (white stripe on lead truck).
            for (int z = -4; z <= -3; z++) {
                boolean stripe = marked && z == -4;
                set(-4, 3, z, canopy(TruckPartBlock.Canopy.Profile.SIDE, left, stripe));
                set(0, 3, z, canopy(TruckPartBlock.Canopy.Profile.SIDE, right, stripe));
                set(-4, 4, z, canopy(TruckPartBlock.Canopy.Profile.EDGE, left, stripe));
                set(-3, 4, z, canopy(TruckPartBlock.Canopy.Profile.SLOPE, left, stripe));
                set(-2, 4, z, canopy(TruckPartBlock.Canopy.Profile.CROWN, front, stripe));
                set(-1, 4, z, canopy(TruckPartBlock.Canopy.Profile.SLOPE, right, stripe));
                set(0, 4, z, canopy(TruckPartBlock.Canopy.Profile.EDGE, right, stripe));
            }
            set(-4, 3, -5, canopy(TruckPartBlock.Canopy.Profile.SIDE, left, false));
            put(0, 3, -5, Blocks.IRON_BARS);
            set(-4, 4, -5, canopy(TruckPartBlock.Canopy.Profile.EDGE, left, false));
            set(-3, 4, -5, canopy(TruckPartBlock.Canopy.Profile.SLOPE, left, false));
            put(-2, 4, -5, camo.net());
            put(-4, 3, -6, camo.net());

            // Shifted military cargo props inside bed.
            put(-3, 2, -3, camo.bags());
            put(-1, 2, -3, camo.bags());
            put(-3, 2, -6, Blocks.COMPOSTER);
            put(-1, 2, -4, Blocks.COBWEB);

            // Ground tire ruts behind and under the chassis.
            for (int z = -8; z <= -1; z++) {
                if (z != -3) put(-4, -1, z, Blocks.COARSE_DIRT);
                if (z % 3 != 0) put(0, -1, z, Blocks.COARSE_DIRT);
            }
        }

        private BlockState canopy(TruckPartBlock.Canopy.Profile profile, Direction facing, boolean stripe) {
            return WBlocks.TRUCK_CANVAS.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, facing)
                    .setValue(TruckPartBlock.Canopy.PROFILE, profile)
                    .setValue(TruckPartBlock.Canopy.STRIPE, stripe);
        }

        void barricade() {
            for (int x = -10; x <= -5; x++) {
                put(x, 0, 3, x % 2 == 0 ? camo.bags() : camo.barricade());
                if (x != -8 && x != -5) put(x, 1, 3, x % 2 == 0 ? camo.barricade() : camo.bags());
            }
            put(-6, 0, 0, camo.bags());
            put(-6, 1, 0, Blocks.SPRUCE_TRAPDOOR);
            put(-5, 0, -3, Blocks.COBWEB);
            put(-6, 0, -5, Blocks.COMPOSTER);
        }

        void radio() {
            Direction left = right.getOpposite();
            Direction back = front.getOpposite();
            BlockState shelter = WBlocks.TRUCK_SHELTER.get().defaultBlockState();
            BlockState windLeft = WBlocks.TRUCK_WINDSHIELD.get().defaultBlockState().setValue(TruckPartBlock.FACING, left);
            BlockState windRight = WBlocks.TRUCK_WINDSHIELD.get().defaultBlockState().setValue(TruckPartBlock.FACING, right);
            BlockState roofLeft = WBlocks.TRUCK_ROOF.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.LEFT);
            BlockState roofCenter = WBlocks.TRUCK_ROOF.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, front)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.CENTER);
            BlockState roofRight = WBlocks.TRUCK_ROOF.get().defaultBlockState()
                    .setValue(TruckPartBlock.FACING, back)
                    .setValue(TruckPartBlock.Triple.SECTION, TruckPartBlock.Triple.Section.LEFT);
            BlockState step = WBlocks.TRUCK_STEP.get().defaultBlockState().setValue(TruckPartBlock.FACING, left);

            // Replace open flatbed canopy & tailgate with an armored M109/KUNG radio communications shelter.
            for (int x = -3; x <= -1; x++) put(x, 1, -8, Blocks.AIR);
            for (int x = -4; x <= 0; x++) {
                for (int z = -7; z <= -3; z++) {
                    for (int h = 2; h <= 4; h++) put(x, h, z, Blocks.AIR);
                    if (x == -4 || x == 0 || z == -3 || z == -7) {
                        if (x == 0 && z == -4) {
                            set(0, 1, -4, step);
                            continue;
                        }
                        for (int h = 2; h <= 4; h++) {
                            if (h == 3 && z == -6 && (x == -4 || x == 0)) {
                                set(x, h, z, x == -4 ? windLeft : windRight);
                            } else {
                                set(x, h, z, shelter);
                            }
                        }
                    }
                    set(x, 5, z, x == -4 ? roofLeft : (x == 0 ? roofRight : roofCenter));
                }
            }
            for (int h = 5; h <= 9; h++) put(-3, h, -6, Blocks.IRON_BARS);
            for (int x = -4; x <= -2; x++) put(x, 8, -6, Blocks.IRON_BARS);
            put(-2, 2, -5, Blocks.NOTE_BLOCK);
            slab(-1, 2, -5, Blocks.SPRUCE_SLAB, false);
            put(-1, 2, -4, Blocks.AIR);
            put(1, 0, -6, WBlocks.WREINFORCEDIRON.get());
            slab(1, 1, -6, Blocks.POLISHED_DEEPSLATE_SLAB, false);
        }

        void lookout() {
            for (int x = -4; x <= 0; x++) {
                for (int z = -4; z <= 1; z++) {
                    put(x, 0, z, Blocks.SPRUCE_PLANKS);
                    if (x == 0 && z == -1) continue;
                    if (x == 0 || x == -4 || z == 1) put(x, 1, z, camo.bags());
                    if ((x == -4 || x == 0) && (z == -4 || z == 1)) {
                        for (int h = 2; h <= 3; h++) put(x, h, z, Blocks.DARK_OAK_FENCE);
                    }
                    if (x + z != -4 || z == 1)
                        put(x, 4, z, (x + z) % 3 == 0 ? camo.net() : camo.canvas());
                }
            }
            put(-3, 1, -3, Blocks.SPRUCE_STAIRS);
            put(-3, 1, 0, Blocks.CARTOGRAPHY_TABLE);
            put(-1, 1, -1, Blocks.SPRUCE_PLANKS);
            put(-4, 2, 0, camo.net());
            put(0, 1, 0, Blocks.YELLOW_TERRACOTTA);
            put(0, 1, -1, Blocks.SPRUCE_SLAB);
            put(-2, 0, -5, Blocks.SPRUCE_SLAB);
        }

        void stock(Route route) {
            BlockPos locker = at(-1, 2, -1);
            level.setBlock(locker, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, right), Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(locker) instanceof BarrelBlockEntity barrel) {
                barrel.setItem(11, route.paper(true));
                barrel.setItem(13, new ItemStack(WItems.METAL_DETECTOR.get()));
                barrel.setItem(15, new ItemStack(WItems.ENTRENCHING_TOOL.get()));
                if (route.role() == Role.SIGNAL) barrel.setItem(22, new ItemStack(WItems.FIELD_RADIO.get()));
                if (route.role() == Role.SCOUT) barrel.setItem(22, new ItemStack(WItems.BINOCULARS.get()));
            }
        }
    }
}
