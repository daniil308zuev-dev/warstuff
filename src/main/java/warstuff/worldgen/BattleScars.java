package warstuff.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import warstuff.registry.WBlocks;

/**
 * Следы боя вокруг базы и блокпоста: воронки, колеи, окопы и вытоптанная земля.
 *
 * <p>Меняется только природный грунт за пределами постройки. Каждый след сначала проверяется
 * целиком, поэтому на склоне, у воды или под деревом он просто не появится.
 */
final class BattleScars {
    private final WorldGenLevel level;
    private final BlockPos base;
    private final Rotation rotation;
    private final RandomSource random;
    /** Полуразмеры постройки вместе с подходом к ней. */
    private final int halfX;
    private final int halfZ;

    private BattleScars(WorldGenLevel level, BlockPos base, Rotation rotation, int halfX, int halfZ) {
        this.level = level;
        this.base = base;
        this.rotation = rotation;
        this.halfX = halfX;
        this.halfZ = halfZ;
        this.random = RandomSource.create(base.asLong() ^ level.getSeed());
    }

    static void aroundBase(WorldGenLevel level, BlockPos base, Rotation rotation, BlockState bags) {
        BattleScars scars = new BattleScars(level, base, rotation, 12, 14);
        scars.ruts(15, 21, -1, 1);
        int[][] trenches = {{4, 10, 16}, {-10, -4, 16}, {-8, 0, -14}, {2, 9, -14}};
        int dug = 0;
        for (int[] t : trenches) {
            if (dug < 2 && scars.trench(t[0], t[1], t[2], bags)) dug++;
        }
        scars.craters(4, 15, 20);
        scars.wornGround(240, 8);
    }

    static void aroundCheckpoint(WorldGenLevel level, BlockPos base, Rotation rotation, BlockState bags) {
        BattleScars scars = new BattleScars(level, base, rotation, 6, 8);
        scars.ruts(8, 14, -2, 1);
        scars.ruts(-14, -8, -2, 1);
        if (!scars.trench(3, 8, 10, bags)) scars.trench(-9, -4, -11, bags);
        scars.craters(2, 9, 13);
        scars.wornGround(100, 6);
    }

    /** Часть стальных деталей проржавела, в бетоне трещины, в ограде не хватает прутьев. */
    static void weather(Map<BlockPos, BlockState> parts, long seed) {
        RandomSource random = RandomSource.create(seed);
        for (var entry : parts.entrySet()) {
            BlockState state = entry.getValue();
            if (state.is(WBlocks.WREINFORCEDIRON.get()) && random.nextInt(5) < 2) {
                entry.setValue(WBlocks.RUSTY_PLATING.get().defaultBlockState());
            } else if (state.is(WBlocks.WREINFORCEDSTONE.get()) && random.nextInt(7) == 0) {
                entry.setValue(Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
            } else if (state.getBlock() instanceof IronBarsBlock && entry.getKey().getY() == 1
                    && Math.max(Math.abs(entry.getKey().getX()), Math.abs(entry.getKey().getZ())) >= 10
                    && random.nextInt(6) == 0) {
                entry.setValue(Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** Двор, по которому годами ходили: трава осталась лишь островками. Песок и камень не меняются. */
    static BlockState trampled(BlockState ground, RandomSource random) {
        if (!ground.is(BlockTags.DIRT)) return ground;
        int roll = random.nextInt(12);
        return roll < 6 ? Blocks.COARSE_DIRT.defaultBlockState() : roll < 8 ? Blocks.PACKED_MUD.defaultBlockState()
                : roll < 9 ? Blocks.GRAVEL.defaultBlockState() : ground;
    }

    private BlockPos column(int x, int z) {
        return this.base.offset(new BlockPos(x, 0, z).rotate(this.rotation));
    }

    private boolean inside(int x, int z) {
        return Math.abs(x) <= this.halfX && Math.abs(z) <= this.halfZ;
    }

    /** При генерации доступны только соседние чанки. Игровая проверка пишет на каждый отказ ошибку в журнал. */
    private boolean writable(BlockPos pos) {
        if (!(this.level instanceof WorldGenRegion region)) return true;
        return Math.abs((pos.getX() >> 4) - region.getCenter().x) <= 1
                && Math.abs((pos.getZ() >> 4) - region.getCenter().z) <= 1;
    }

    /** Клетка над природным грунтом или null, если трогать столбец нельзя. */
    private BlockPos surface(int x, int z) {
        BlockPos column = column(x, z);
        if (!writable(column)) return null;
        int y = this.level.getHeight(Heightmap.Types.OCEAN_FLOOR, column.getX(), column.getZ());
        if (Math.abs(y - this.base.getY()) > 6 || y <= this.level.getMinBuildHeight() + 6) return null;
        BlockPos top = column.atY(y);
        return CampsiteGround.isNaturalBase(this.level.getBlockState(top.below()))
                && free(this.level.getBlockState(top)) ? top : null;
    }

    private static boolean free(BlockState state) {
        return state.canBeReplaced() && state.getFluidState().isEmpty() && !state.hasBlockEntity();
    }

    private void set(BlockPos pos, BlockState state) {
        this.level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    /** Снимает траву и снег, в том числе верхнюю половину высокой травы. */
    private void strip(BlockPos top) {
        for (int y = 1; y >= 0; y--) {
            BlockState plant = this.level.getBlockState(top.above(y));
            if (!plant.isAir() && free(plant)) set(top.above(y), Blocks.AIR.defaultBlockState());
        }
    }

    private BlockState soil(BlockState ground) {
        if (ground.is(BlockTags.SAND)) {
            return (this.random.nextInt(3) == 0 ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState();
        }
        int roll = this.random.nextInt(10);
        return (roll < 6 ? Blocks.COARSE_DIRT : roll < 8 ? Blocks.GRAVEL : roll < 9 ? Blocks.ROOTED_DIRT
                : Blocks.TUFF).defaultBlockState();
    }

    /** Под сыпучим слоем нужна опора, вода рядом затопила бы яму. */
    private boolean diggable(BlockPos top, int depth) {
        for (int y = 1; y <= depth + 2; y++) {
            BlockPos pos = top.below(y);
            if (!CampsiteGround.isNaturalBase(this.level.getBlockState(pos))) return false;
            if (y > depth + 1) continue;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (!this.level.getFluidState(pos.relative(side)).isEmpty()) return false;
            }
        }
        return true;
    }

    private void craters(int count, int near, int far) {
        int made = 0;
        for (int i = 0; i < 30 && made < count; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2;
            double distance = near + this.random.nextDouble() * (far - near);
            int radius = made == 0 ? 3 : 2;
            if (crater((int) Math.round(Math.cos(angle) * distance), (int) Math.round(Math.sin(angle) * distance), radius)) {
                made++;
            }
        }
    }

    private boolean crater(int cx, int cz, int radius) {
        record Dig(BlockPos top, int depth) {}
        List<Dig> digs = new ArrayList<>();
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                double distance = Math.hypot(dx, dz) + this.random.nextDouble() * 0.35;
                if (distance > radius + 0.8) continue;
                // Подъезд к воротам и сама постройка остаются целыми.
                if (inside(cx + dx, cz + dz) || Math.abs(cx + dx) <= 2) return false;
                BlockPos top = surface(cx + dx, cz + dz);
                int depth = distance < radius - 1.2 ? 2 : distance < radius - 0.2 ? 1 : 0;
                if (top == null || !diggable(top, depth)) return false;
                low = Math.min(low, top.getY());
                high = Math.max(high, top.getY());
                digs.add(new Dig(top, depth));
            }
        }
        if (high - low > 1) return false;
        for (Dig dig : digs) {
            strip(dig.top());
            BlockState ground = this.level.getBlockState(dig.top().below());
            for (int y = 1; y <= dig.depth(); y++) set(dig.top().below(y), Blocks.AIR.defaultBlockState());
            if (dig.depth() > 0 || this.random.nextInt(3) > 0) set(dig.top().below(dig.depth() + 1), soil(ground));
        }
        return true;
    }

    /** Две колеи на ширину грузовика: укатанная земля, местами размытая до грязи. */
    private void ruts(int from, int to, int left, int right) {
        for (int x : new int[]{left, right}) {
            for (int z = from; z <= to; z++) {
                int drift = Math.floorDiv(Math.abs(z) - Math.min(Math.abs(from), Math.abs(to)), 4) * (this.halfX % 2 == 0 ? 1 : -1);
                BlockPos top = surface(x + drift, z);
                if (top == null || this.random.nextInt(9) == 0) continue;
                strip(top);
                BlockState ground = this.level.getBlockState(top.below());
                BlockState track = !ground.is(BlockTags.DIRT) ? soil(ground)
                        : switch (this.random.nextInt(5)) {
                            case 0, 1, 2 -> Blocks.DIRT_PATH.defaultBlockState();
                            case 3 -> Blocks.COARSE_DIRT.defaultBlockState();
                            default -> Blocks.PACKED_MUD.defaultBlockState();
                        };
                set(top.below(), track);
            }
        }
    }

    /** Окоп вдоль фасада: глубина два блока, по краям ступени, с внешней стороны мешки. */
    private boolean trench(int x0, int x1, int z, BlockState bags) {
        List<BlockPos> tops = new ArrayList<>();
        int level0 = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int x = x0; x <= x1; x++) {
            BlockPos top = surface(x, z);
            if (top == null || !diggable(top, 3)) return false;
            tops.add(top);
            level0 = Math.min(level0, top.getY());
            high = Math.max(high, top.getY());
        }
        if (high - level0 > 1) return false;
        int outward = z > 0 ? 1 : -1;
        for (int i = 0; i < tops.size(); i++) {
            BlockPos top = tops.get(i);
            int depth = i == 0 || i == tops.size() - 1 ? 1 : 2;
            strip(top);
            int floor = level0 - depth - 1;
            for (int y = top.getY() - 1; y > floor; y--) set(top.atY(y), Blocks.AIR.defaultBlockState());
            set(top.atY(floor), (depth == 2 && i % 3 != 0 ? Blocks.SPRUCE_PLANKS : Blocks.COARSE_DIRT).defaultBlockState());
            if (i == 0 || i == tops.size() - 1 || this.random.nextInt(6) == 0) continue;
            BlockPos parapet = surface(x0 + i, z + outward);
            if (parapet != null) {
                strip(parapet);
                set(parapet, bags);
            }
        }
        return true;
    }

    /** Вытоптанные пятна, которые редеют с удалением от постройки. */
    private void wornGround(int count, int width) {
        for (int i = 0; i < count; i++) {
            int x = this.random.nextInt(2 * (this.halfX + width) + 1) - this.halfX - width;
            int z = this.random.nextInt(2 * (this.halfZ + width) + 1) - this.halfZ - width;
            int out = Math.max(Math.abs(x) - this.halfX, Math.abs(z) - this.halfZ);
            if (out <= 0 || this.random.nextInt(width) < out - 1) continue;
            for (int dx = 0; dx <= this.random.nextInt(3); dx++) {
                BlockPos top = surface(x + dx, z);
                if (top == null || !this.level.getBlockState(top.below()).is(BlockTags.DIRT)
                        || !CampsiteGround.isNaturalBase(this.level.getBlockState(top.below(2)))) continue;
                strip(top);
                set(top.below(), soil(this.level.getBlockState(top.below())));
            }
        }
    }
}
