package warstuff.block;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;
import warstuff.registry.WItems;

/**
 * Раскладки лагерей (2.2): настоящие палатки из ткани и скатов и заглублённый бункер.
 *
 * <p>Раскладка строится программно: малая палатка 6x7 снаружи (внутри 4x5, стены 2, скат по
 * 3 блока), большая 8x11 (внутри 6x9, стены 3, скат по 4 блока), бункер - подземное
 * сооружение 9x9 (комната 7x7x4) с камуфляжной крышей вровень с землёй, замаскированным
 * люком в центре крыши и заросшим бугром маскировки вокруг; под которым лестница ведёт вниз. Вход в палатки с
 * юга (+Z), в бункер - сверху через люк.</p>
 *
 * <p>Одна и та же раскладка используется для разворачивания, проверки целостности при
 * сворачивании и для аудита, поэтому постройка и её «паспорт» не могут разойтись.</p>
 */
public final class CampStructures {
    public enum Layout {
        LEGACY, FIELD, SUPPLY
    }

    /**
     * Один блок раскладки: смещение от origin, состояние и признак декорации.
     * Декорация (маскировка бункера: камуфляжные кочки, сети, трава) не входит в проверку
     * целостности: её можно сломать или не ставить, лагерь всё равно считается целым и
     * сворачивается; при сворачивании уцелевшая декорация убирается.
     */
    public record Placement(int dx, int dy, int dz, BlockState state, boolean decor) {
        BlockPos pos(BlockPos origin) {
            return origin.offset(this.dx, this.dy, this.dz);
        }
    }

    private CampStructures() {
    }

    // ------------------------------------------------------------------ выбор блоков по цвету

    private static BlockState camo(int color) {
        return switch (Math.floorMod(color, 3)) {
            case 0 -> WBlocks.FCAMO.get().defaultBlockState();
            case 1 -> WBlocks.DCAMO.get().defaultBlockState();
            default -> WBlocks.SCAMO.get().defaultBlockState();
        };
    }

    private static BlockState canvas(int color) {
        return switch (Math.floorMod(color, 3)) {
            case 0 -> WBlocks.WTENTCANVAS_F.get().defaultBlockState();
            case 1 -> WBlocks.WTENTCANVAS_D.get().defaultBlockState();
            default -> WBlocks.WTENTCANVAS_S.get().defaultBlockState();
        };
    }

    private static BlockState sandbag(int color) {
        return switch (Math.floorMod(color, 3)) {
            case 0 -> WBlocks.WFSANDBAGS.get().defaultBlockState();
            case 1 -> WBlocks.WDSANDBAGS.get().defaultBlockState();
            default -> WBlocks.WSSANDBAGS.get().defaultBlockState();
        };
    }

    /** Маскировочная сеть для декораций бункера. */
    private static BlockState camoNet(int color) {
        return switch (Math.floorMod(color, 3)) {
            case 0 -> WBlocks.FCAMONET.get().defaultBlockState();
            case 1 -> WBlocks.DCAMONET.get().defaultBlockState();
            default -> WBlocks.SCAMONET.get().defaultBlockState();
        };
    }

    /** Трава/папоротник для маскировки: детерминированно чередуются по координате. */
    private static BlockState plant(int x, int z) {
        return (Math.floorMod(x * 7 + z * 11, 5) < 2 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState();
    }

    private static BlockState roof(int color, TentRoofBlock.RampSide side, TentRoofBlock.RampProfile profile) {
        BlockState base = switch (Math.floorMod(color, 3)) {
            case 0 -> WBlocks.WTENTROOF_F.get().defaultBlockState();
            case 1 -> WBlocks.WTENTROOF_D.get().defaultBlockState();
            default -> WBlocks.WTENTROOF_S.get().defaultBlockState();
        };
        return base.setValue(TentRoofBlock.SIDE, side).setValue(TentRoofBlock.PROFILE, profile);
    }

    private static BlockState bed(int color, Layout layout, BedPart part, Direction facing) {
        Block block = layout == Layout.LEGACY ? Blocks.RED_BED : switch (Math.floorMod(color, 3)) {
            case 0 -> Blocks.GREEN_BED;
            case 1 -> Blocks.BROWN_BED;
            default -> Blocks.LIGHT_GRAY_BED;
        };
        return block.defaultBlockState()
                .setValue(BedBlock.PART, part)
                .setValue(BedBlock.FACING, facing)
                .setValue(BlockStateProperties.OCCUPIED, false);
    }

    private static BlockState chest(ChestType type) {
        return Blocks.CHEST.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(ChestBlock.TYPE, type);
    }

    private static BlockState chest() {
        return chest(ChestType.SINGLE);
    }

    private static BlockState furnace() {
        return Blocks.FURNACE.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.LIT, false);
    }

    private static BlockState planks() {
        return Blocks.SPRUCE_PLANKS.defaultBlockState();
    }

    private static BlockState log() {
        return Blocks.STRIPPED_OAK_LOG.defaultBlockState();
    }

    /** Фонарь под потолком (висит на потолке, не стоит на полу). */
    private static BlockState hangingLantern() {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    /** Обычный фонарь, стоящий на блоке. */
    private static BlockState standingLantern() {
        return Blocks.LANTERN.defaultBlockState();
    }

    /** Лестница на северной стороне клетки (крепление к южной стене). */
    private static BlockState ladder() {
        return Blocks.LADDER.defaultBlockState()
                .setValue(LadderBlock.FACING, Direction.NORTH)
                .setValue(BlockStateProperties.WATERLOGGED, false);
    }

    /** Люк бункера: закрытая камуфляжная плита в верхней части клетки крыши (заподлицо с землёй). */
    private static BlockState hatch(int color) {
        BlockState base = switch (Math.floorMod(color, 3)) {
            case 0 -> WBlocks.WCAMOHATCH_F.get().defaultBlockState();
            case 1 -> WBlocks.WCAMOHATCH_D.get().defaultBlockState();
            default -> WBlocks.WCAMOHATCH_S.get().defaultBlockState();
        };
        return base.setValue(TrapDoorBlock.FACING, Direction.NORTH)
                .setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.OPEN, false)
                .setValue(TrapDoorBlock.POWERED, false)
                .setValue(TrapDoorBlock.WATERLOGGED, false);
    }

    private static BlockState crafting() {
        return Blocks.CRAFTING_TABLE.defaultBlockState();
    }

    private static BlockState barrel(Direction facing) {
        return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing);
    }

    private static BlockState carpet(int color) {
        return switch (Math.floorMod(color, 3)) {
            case 0 -> Blocks.GREEN_CARPET.defaultBlockState();
            case 1 -> Blocks.BROWN_CARPET.defaultBlockState();
            default -> Blocks.LIGHT_GRAY_CARPET.defaultBlockState();
        };
    }

    private static BlockState bench() {
        return Blocks.SPRUCE_SLAB.defaultBlockState();
    }

    // ------------------------------------------------------------------ сборщик раскладки

    private static final class Builder {
        private final Map<BlockPos, Placement> map = new LinkedHashMap<>();

        void put(int dx, int dy, int dz, BlockState state) {
            this.map.put(new BlockPos(dx, dy, dz), new Placement(dx, dy, dz, state, false));
        }

        /** Декорация: ставится, но не обязательна для целостности лагеря. */
        void decor(int dx, int dy, int dz, BlockState state) {
            this.map.put(new BlockPos(dx, dy, dz), new Placement(dx, dy, dz, state, true));
        }

        /** Воздух для расчистки: не перезаписывает уже поставленную мебель. */
        void air(int dx, int dy, int dz) {
            this.map.putIfAbsent(new BlockPos(dx, dy, dz),
                    new Placement(dx, dy, dz, Blocks.AIR.defaultBlockState(), false));
        }

        void fillAir(int x0, int x1, int y0, int y1, int z0, int z1) {
            for (int x = x0; x <= x1; x++) {
                for (int y = y0; y <= y1; y++) {
                    for (int z = z0; z <= z1; z++) {
                        this.air(x, y, z);
                    }
                }
            }
        }

        List<Placement> build() {
            return List.copyOf(this.map.values());
        }
    }

    // ------------------------------------------------------------------ малая палатка

    private static List<Placement> smallTent(int color, Layout layout) {
        Builder b = new Builder();
        BlockState canvas = canvas(color);
        BlockState log = log();

        // пол 6x7
        for (int x = -3; x <= 2; x++) {
            for (int z = -3; z <= 3; z++) {
                b.put(x, -1, z, planks());
            }
        }
        // стены (2 блока высотой)
        for (int y = 0; y <= 1; y++) {
            b.put(-3, y, -3, log);
            b.put(2, y, -3, log);
            b.put(-3, y, 3, log);
            b.put(2, y, 3, log);
            for (int z = -2; z <= 2; z++) {
                b.put(-3, y, z, canvas);
                b.put(2, y, z, canvas);
            }
            for (int x = -2; x <= 1; x++) {
                b.put(x, y, -3, canvas);
            }
            b.put(-2, y, 3, canvas);
            b.put(1, y, 3, canvas);
        }
        // скат: 3 блока на сторону (p1..p3), конёк 12 px
        for (int z = -3; z <= 3; z++) {
            b.put(-3, 2, z, roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P1));
            b.put(-2, 2, z, roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P2));
            b.put(-1, 2, z, roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P3));
            b.put(0, 2, z, roof(color, TentRoofBlock.RampSide.WEST, TentRoofBlock.RampProfile.P3));
            b.put(1, 2, z, roof(color, TentRoofBlock.RampSide.WEST, TentRoofBlock.RampProfile.P2));
            b.put(2, 2, z, roof(color, TentRoofBlock.RampSide.WEST, TentRoofBlock.RampProfile.P1));
        }
        // мебель: кровать вплотную к западной и северной стенам (изголовье к стене),
        // печь, верстак и сундук у северной стены, фонарь под потолком
        b.put(-2, 0, -2, bed(color, layout, BedPart.HEAD, Direction.NORTH));
        b.put(-2, 0, -1, bed(color, layout, BedPart.FOOT, Direction.NORTH));
        b.put(-1, 0, -2, furnace());
        b.put(0, 0, -2, crafting());
        b.put(1, 0, -2, chest());
        b.put(0, 1, -2, standingLantern()); // фонарь на верстаке, головой не задеваешь
        if (layout != Layout.LEGACY) {
            // Полевой быт: сиденье и запасная бочка у стены, проход в центре.
            b.put(1, 0, 0, barrel(Direction.WEST));
            b.put(1, 0, 1, bench());
            for (int z = 0; z <= 2; z++) {
                b.put(-1, 0, z, carpet(color));
            }
        }
        // расчистка: интерьер 4x5x2 и дверной проём 2x2
        b.fillAir(-2, 1, 0, 1, -2, 2);
        b.fillAir(-1, 0, 0, 1, 3, 3);
        return b.build();
    }

    // ------------------------------------------------------------------ большая палатка

    private static List<Placement> bigTent(int color, Layout layout) {
        Builder b = new Builder();
        BlockState canvas = canvas(color);
        BlockState log = log();

        // пол 8x11
        for (int x = -4; x <= 3; x++) {
            for (int z = -5; z <= 5; z++) {
                b.put(x, -1, z, planks());
            }
        }
        // стены (3 блока высотой)
        for (int y = 0; y <= 2; y++) {
            for (int z = -5; z <= 5; z += 10) {
                b.put(-4, y, z, log);
                b.put(3, y, z, log);
            }
            b.put(-2, y, 5, log);
            b.put(1, y, 5, log);
            for (int z = -4; z <= 4; z++) {
                b.put(-4, y, z, canvas);
                b.put(3, y, z, canvas);
            }
            for (int x = -3; x <= 2; x++) {
                b.put(x, y, -5, canvas);
            }
            b.put(-3, y, 5, canvas);
            b.put(2, y, 5, canvas);
            if (y == 2) {
                b.put(-1, y, 5, canvas);
                b.put(0, y, 5, canvas);
            }
        }
        // скат: 4 блока на сторону (p1..p4), конёк 16 px
        for (int z = -5; z <= 5; z++) {
            b.put(-4, 3, z, roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P1));
            b.put(-3, 3, z, roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P2));
            b.put(-2, 3, z, roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P3));
            b.put(-1, 3, z, roof(color, TentRoofBlock.RampSide.EAST, TentRoofBlock.RampProfile.P4));
            b.put(0, 3, z, roof(color, TentRoofBlock.RampSide.WEST, TentRoofBlock.RampProfile.P4));
            b.put(1, 3, z, roof(color, TentRoofBlock.RampSide.WEST, TentRoofBlock.RampProfile.P3));
            b.put(2, 3, z, roof(color, TentRoofBlock.RampSide.WEST, TentRoofBlock.RampProfile.P2));
            b.put(3, 3, z, roof(color, TentRoofBlock.RampSide.WEST, TentRoofBlock.RampProfile.P1));
        }
        // мебель: кровати у западной и восточной стен изголовьями к северной, между ними
        // двойной сундук (две половины), печь и верстак; фонари под потолком
        b.put(-3, 0, -4, bed(color, layout, BedPart.HEAD, Direction.NORTH));
        b.put(-3, 0, -3, bed(color, layout, BedPart.FOOT, Direction.NORTH));
        b.put(2, 0, -4, bed(color, layout, BedPart.HEAD, Direction.NORTH));
        b.put(2, 0, -3, bed(color, layout, BedPart.FOOT, Direction.NORTH));
        b.put(-2, 0, -4, chest(ChestType.RIGHT)); // западная половина двойного сундука
        b.put(-1, 0, -4, chest(ChestType.LEFT));  // восточная половина
        b.put(0, 0, -4, furnace());
        b.put(1, 0, -4, crafting());
        b.put(-1, 2, -2, hangingLantern());
        b.put(0, 2, 1, hangingLantern());
        if (layout != Layout.LEGACY) {
            b.put(-3, 0, 0, barrel(Direction.EAST));
            b.put(-3, 0, 1, bench());
            b.put(-3, 0, 2, bench());
            b.put(-3, 0, 3, bench());
            // Рабочая сторона: груз на нижнем ярусе и деревянная полка над ним.
            b.put(2, 0, 0, barrel(Direction.WEST));
            b.put(2, 0, 1, planks());
            b.put(2, 0, 2, barrel(Direction.WEST));
            for (int z = 0; z <= 2; z++) {
                b.put(2, 1, z, bench());
            }
            for (int z = -2; z <= 3; z++) {
                b.put(-1, 0, z, carpet(color));
                b.put(0, 0, z, carpet(color));
            }
        }
        // расчистка: интерьер 6x9x3 и дверной проём 2x2
        b.fillAir(-3, 2, 0, 2, -4, 4);
        b.fillAir(-1, 0, 0, 1, 5, 5);
        return b.build();
    }

    // ------------------------------------------------------------------ заглублённый бункер

    static List<Placement> bunker(int color, Layout layout, boolean generated) {
        Builder b = new Builder();
        BlockState camo = camo(color);
        BlockState net = camoNet(color);
        BlockState reinforcedStone = WBlocks.WREINFORCEDSTONE.get().defaultBlockState();
        BlockState reinforcedIron = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        // Общая геометрия старого и сгенерированного бункеров. Люк всегда в центре.
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                b.put(x, -6, z, reinforcedStone);
            }
        }
        // Литой цоколь, камуфляжный пояс и рёбра по углам.
        for (int y = -6; y <= -2; y++) {
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
                    if (!edge) {
                        continue;
                    }
                    boolean corner = Math.abs(x) == 4 && Math.abs(z) == 4;
                    BlockState panel = camo;
                    if (generated && y != -4) {
                        panel = (y == -5 ? Blocks.TUFF_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
                    }
                    b.put(x, y, z, corner ? reinforcedIron : panel);
                }
            }
        }
        if (generated) {
            bunkerRoof(b, color);
        } else {
            legacyRoof(b, camo);
        }
        b.put(0, -1, 0, hatch(color));
        for (int y = -5; y <= -2; y++) {
            b.put(0, y, 0, ladder());
            b.put(0, y, 1, camo);
        }
        // Мебель: кровать слева (западная стена) и кровать справа от сундука (восточная
        // стена), обе изголовьями к северной; между ними печь, верстак и сундук.
        b.put(-3, -5, -3, bed(color, layout, BedPart.HEAD, Direction.NORTH));
        b.put(-3, -5, -2, bed(color, layout, BedPart.FOOT, Direction.NORTH));
        int secondBedX = layout == Layout.SUPPLY ? -3 : 3;
        int secondBedZ = layout == Layout.SUPPLY ? 1 : -3;
        b.put(secondBedX, -5, secondBedZ, bed(color, layout, BedPart.HEAD, Direction.NORTH));
        b.put(secondBedX, -5, secondBedZ + 1, bed(color, layout, BedPart.FOOT, Direction.NORTH));
        b.put(-1, -5, -3, furnace());
        b.put(0, -5, -3, crafting());
        if (generated) {
            b.put(1, -5, -3, WBlocks.WREINFORCEDIRON.get().defaultBlockState());
            b.put(1, -4, -3, wSupplyCrateBlock.Style.BUNKER.facing(Direction.SOUTH));
        } else {
            b.put(1, -5, -3, chest());
        }
        b.put(-2, -2, -2, hangingLantern());
        b.put(2, -2, 2, hangingLantern());
        if (layout != Layout.LEGACY) {
            BlockState metal = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
            for (int z = -2; z <= 3; z++) {
                b.put(-1, -6, z, metal);
                b.put(1, -6, z, metal);
            }
            if (layout == Layout.FIELD) {
                // Жилой бункер: две койки, скамья и рабочая сторона.
                b.put(-3, -5, 1, barrel(Direction.EAST));
                b.put(-3, -5, 2, bench());
                b.put(-3, -5, 3, bench());
                b.put(3, -5, 1, barrel(Direction.WEST));
                b.put(3, -5, 2, planks());
                b.put(3, -5, 3, barrel(Direction.WEST));
                for (int z = 1; z <= 3; z++) {
                    b.put(3, -4, z, bench());
                }
            } else {
                // Складской бункер: обе койки слева, два стеллажа справа.
                for (int z : new int[]{-3, -1, 1, 3}) {
                    b.put(3, -5, z, barrel(Direction.WEST));
                    b.put(3, -4, z, bench());
                }
                for (int z : new int[]{-2, 0, 2}) {
                    b.put(3, -5, z, planks());
                    b.put(3, -4, z, bench());
                }
            }
        }
        if (generated) {
            bunkerInterior(b, color, layout);
        }
        b.fillAir(-3, 3, -5, -2, -3, 3);
        if (generated) {
            return b.build();
        }

        // ---- Маскировка снаружи (декорации, не обязательные для целостности) ----
        // Раскладка маскировки 2.5 сохранена один в один: над крышей - неровный заросший
        // бугор, в центре - неглубокая «воронка» 3x3 с сетями по углам и свободным крестом
        // к люку; за пределами квадрата 7x7 - рваный контур из кочек, сетей и травы.
        int[][] roofCamo = {
                {-2, -3}, {2, -3}, {-3, -2}, {3, -2}, {-2, -2}, {2, -2},
                {-2, -1}, {2, -1}, {-2, 1}, {2, 1},
                {-3, 2}, {3, 2}, {-2, 2}, {2, 2}, {-2, 3}, {2, 3}
        };
        for (int[] c : roofCamo) {
            b.decor(c[0], 0, c[1], camo);
        }
        int[][] roofNets = {
                {-1, -3}, {1, -3}, {-3, -1}, {3, -1},
                {-3, 0}, {3, 0},
                {-3, 1}, {3, 1}, {-1, 3}, {1, 3},
                // углы центральной воронки
                {-1, -1}, {1, -1}, {-1, 1}, {1, 1}
        };
        for (int[] n : roofNets) {
            b.decor(n[0], 0, n[1], net);
        }
        int[][] roofGrass = {
                {-3, -3}, {0, -3}, {3, -3},
                {-1, -2}, {0, -2}, {1, -2},
                {-2, 0}, {2, 0},
                {-1, 2}, {0, 2}, {1, 2},
                {-3, 3}, {0, 3}, {3, 3}
        };
        for (int[] g : roofGrass) {
            b.decor(g[0], 0, g[1], Blocks.GRASS_BLOCK.defaultBlockState());
        }
        // Трава на травяных кочках крыши (dy=1): растёт только на земле, поэтому ставим её
        // на травяные блоки, а не на камуфляж - так она не пропадает от обновлений блоков.
        int[][] roofTufts = {
                {-3, -3}, {3, -3}, {-1, -2}, {1, -2},
                {-2, 0}, {2, 0}, {-1, 2}, {1, 2}, {-3, 3}, {3, 3}
        };
        for (int[] t : roofTufts) {
            b.decor(t[0], 1, t[1], plant(t[0], t[1]));
        }
        // Продолжение бугра за пределами квадрата крыши: камуфляж, сети, травяные кочки и
        // трава на земле - контур получается рваным, бункер похож на заросший пригорок.
        int[][] outerCamo = {{-4, -3}, {4, -3}, {-4, 3}, {4, 3}};
        for (int[] c : outerCamo) {
            b.decor(c[0], 0, c[1], camo);
        }
        int[][] outerGrass = {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}};
        for (int[] g : outerGrass) {
            b.decor(g[0], 0, g[1], Blocks.GRASS_BLOCK.defaultBlockState());
            b.decor(g[0], 1, g[1], plant(g[0], g[1]));
        }
        int[][] outerNets = {
                {-4, -2}, {-4, 0}, {-4, 1},
                {4, -1}, {4, 0}, {4, 2},
                {-1, -4}, {1, -4},
                {0, 4}, {-2, 4}, {2, 4}
        };
        for (int[] n : outerNets) {
            b.decor(n[0], 0, n[1], net);
        }
        int[][] outerPlants = {
                {-4, -1}, {-4, 2}, {4, 1},
                {-2, -4}, {2, -4},
                {-3, 4}, {3, 4}, {-1, 4}, {1, 4}, {0, -4}
        };
        for (int[] p : outerPlants) {
            b.decor(p[0], 0, p[1], plant(p[0], p[1]));
        }
        // Над люком и вокруг него - воздух: ничего не должно перекрывать вход.
        b.air(0, 0, 0);
        b.air(-1, 0, 0);
        b.air(1, 0, 0);
        b.air(0, 0, -1);
        b.air(0, 0, 1);
        return b.build();
    }

    /** Разорванная обваловка. Между южными краями остаётся тропа к люку. */
    private static void bunkerRoof(Builder b, int color) {
        BlockState ground = (color == 2 ? Blocks.SNOW_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                b.decor(x, -1, z, ground);
            }
        }
        // На обычной земле при следующем этапе генерации вырастает трава и перехватывает ПКМ.
        BlockState track = (color == 2 ? Blocks.SNOW_BLOCK : Blocks.PACKED_MUD).defaultBlockState();
        for (int z = 1; z <= 4; z++) {
            b.decor(0, -1, z, z == 2 ? Blocks.DIRT_PATH.defaultBlockState() : track);
        }
        b.decor(-1, -1, 2, track);
        b.decor(1, -1, 1, track);
        b.decor(-1, -1, 0, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
        b.decor(1, -1, 0, Blocks.STONE_BRICKS.defaultBlockState());
        b.decor(0, -1, -1, Blocks.POLISHED_TUFF.defaultBlockState());

        // Патрубок над печью, на одной оси с дымоходом в мастерской.
        b.put(-1, -1, -3, Blocks.POLISHED_TUFF.defaultBlockState());
        b.put(-1, 0, -3, Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState());
        b.decor(-1, 1, -3, Blocks.IRON_TRAPDOOR.defaultBlockState());
        for (int[] p : new int[][]{{-4,-1}, {-3,-2}, {-3,-1}, {-3,0}, {-3,1}, {-2,2},
                {-2,-3}, {0,-3}, {1,-3}, {1,-4}, {2,-2}, {3,-1}, {3,0}, {4,0}, {3,2}, {2,3}, {2,4}}) {
            b.decor(p[0], 0, p[1], ground);
            if (color != 2 && (p[0] + 2 * p[1]) % 3 != 0) {
                b.decor(p[0], 1, p[1], plant(p[0], p[1]));
            }
        }
        for (int[] p : new int[][]{{-2,-2}, {-2,-1}, {-2,0}, {-1,-2}, {0,-2}, {1,-2},
                {2,-1}, {2,0}, {2,1}, {3,1}, {-3,2}}) {
            b.decor(p[0], 0, p[1], camoNet(color));
        }
        for (int[] p : new int[][]{{-1,-1}, {1,-1}, {-2,1}, {1,2}, {2,2}}) {
            b.decor(p[0], 0, p[1], sandbag(color));
        }
        b.fillAir(-4, 4, 0, 0, -4, 4);
    }

    /** Несущие рёбра, ниша для инструмента и обжитая сторона подальше от люка. */
    private static void bunkerInterior(Builder b, int color, Layout layout) {
        BlockState metal = WBlocks.WREINFORCEDIRON.get().defaultBlockState();
        BlockState lining = Blocks.POLISHED_TUFF_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (x == 0 && (z == 0 || z == 1)) {
                    continue;
                }
                if (x == z && Math.abs(x) == 2) {
                    b.put(x, -1, z, metal); // опора фонаря
                    continue;
                }
                b.put(x, -2, z, Math.abs(x) == 2 ? Blocks.POLISHED_TUFF.defaultBlockState() : lining);
            }
        }
        for (int y = -5; y <= -2; y++) {
            b.put(0, y, 1, y == -3 ? camo(color) : metal);
        }

        // Обрамление ниши, вытяжка и свет. Над крышкой кейса оставлен полный блок воздуха.
        for (int x : new int[]{-2, 2}) {
            b.put(x, -5, -3, metal);
            b.put(x, -4, -3, Blocks.TUFF_BRICKS.defaultBlockState());
            b.put(x, -3, -3, Blocks.POLISHED_TUFF.defaultBlockState());
            b.put(x, -4, 3, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
            b.put(x, -5, 3, metal);
            b.put(x, -3, 3, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
        }
        b.put(-1, -4, -3, Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
        b.put(-1, -3, -3, Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState());
        b.put(-1, -2, -3, Blocks.POLISHED_TUFF.defaultBlockState());
        b.put(0, -2, -3, metal);
        b.put(0, -3, -3, hangingLantern());
        b.put(0, -4, -4, Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        b.put(1, -3, -4, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
        b.put(-3, -4, 4, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        b.put(-4, -3, -2, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
        b.put(-4, -4, 0, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        b.put(4, -3, 2, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());

        // Южная ниша у коек. По центру остаётся проход между колонной и столешницей.
        for (int x = -1; x <= 1; x++) {
            b.put(x, -5, 3, bench().setValue(SlabBlock.TYPE, SlabType.TOP));
            b.put(x, -3, 3, bench().setValue(SlabBlock.TYPE, SlabType.TOP));
        }
        b.put(-1, -4, 3, Blocks.FLOWER_POT.defaultBlockState());
        b.put(1, -4, 3, layout == Layout.FIELD ? Blocks.POTTED_DEAD_BUSH.defaultBlockState()
                : Blocks.STONECUTTER.defaultBlockState());
        b.put(-3, -3, 3, Blocks.COBWEB.defaultBlockState());
        b.put(-2, -5, -1, carpet(color));
        b.put(-2, -5, 0, carpet(color));
        if (layout == Layout.SUPPLY) {
            for (int z : new int[]{-3, 0, 3}) {
                b.put(3, -4, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                b.put(3, -3, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            }
            for (int z : new int[]{-2, -1, 1, 2}) {
                b.put(3, -3, z, bench().setValue(SlabBlock.TYPE, SlabType.TOP));
            }
        } else {
            b.put(2, -5, -1, carpet(color));
            b.put(2, -5, 0, carpet(color));
        }
    }

    private static void legacyRoof(Builder b, BlockState camo) {
        // Крыша dy=-1 вровень с землёй: сплошной камуфляж под всей маскировкой 9x9, в центре
        // клетка под люк.
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (x == 0 && z == 0) {
                    continue;
                }
                b.put(x, -1, z, camo);
            }
        }
        // Клетки кольца, где снаружи виден грунт: под открытыми клетками и под травой, растущей
        // прямо на земле (outerPlants), крыша - травяной блок, а не камуфляж. Иначе трава
        // снаружи стояла бы на камуфляже и пропадала от обновлений, а снаружи было бы видно
        // камуфляж вместо земли. Под остальными клетками кольца (сети, кочки, камуфляж) -
        // камуфляж, он всё равно прикрыт декором сверху.
        int[][] ringGrassRoof = {
                // открытые клетки кольца (в 2.5 там был виден грунт)
                {-3, -4}, {3, -4}, {4, -2},
                // клетки, на которых растёт трава прямо на земле
                {-4, -1}, {-4, 2}, {4, 1},
                {-2, -4}, {2, -4},
                {-3, 4}, {3, 4}, {-1, 4}, {1, 4}, {0, -4}
        };
        for (int[] g : ringGrassRoof) {
            b.put(g[0], -1, g[1], Blocks.GRASS_BLOCK.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------ общий API

    public static List<Placement> build(CampType type, int color) {
        return build(type, color, Layout.FIELD);
    }

    public static List<Placement> build(CampType type, int color, Layout layout) {
        return switch (type) {
            case SMALL_TENT -> smallTent(color, layout);
            case BIG_TENT -> bigTent(color, layout);
            case BUNKER -> bunker(color, layout, false);
        };
    }

    /** Можно ли свернуть лагерь кликом по этому блоку: мебель и сундук не трогаем. */
    static boolean isFoldableShell(BlockState state) {
        Block b = state.getBlock();
        return !(b instanceof ChestBlock || b instanceof BedBlock || b instanceof FurnaceBlock
                || b instanceof BarrelBlock || b instanceof CarpetBlock || b instanceof SlabBlock
                || b == Blocks.CRAFTING_TABLE || b == Blocks.LANTERN);
    }

    /** Предмет-ящик для сворачивания и возврата игроку. */
    static Item foldItem(CampType type, int color) {
        Item item = BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, type.itemId(color)));
        if (item == null || item == Items.AIR) {
            throw new IllegalStateException("Нет предмета лагеря: " + type.itemId(color));
        }
        return item;
    }
    /** Постоянный бункер мира. Не попадает в список переносных лагерей. */
    public static void placeGenerated(LevelAccessor level, BlockPos origin, int color) {
        placeGenerated(level, origin, color, Layout.FIELD);
    }

    public static void placeGenerated(LevelAccessor level, BlockPos origin, int color, Layout layout) {
        BlockState site = level.getBlockState(origin.below());
        boolean sandy = site.is(Blocks.SAND) || site.is(Blocks.RED_SAND);
        for (Placement p : bunker(color, layout, true)) {
            BlockPos pos = p.pos(origin);
            BlockState state = p.state();
            if (p.dy() > 0 && !level.getBlockState(pos).canBeReplaced()) {
                continue;
            }
            // В саванне и пустыне один цвет камуфляжа, но грунт разный.
            if (sandy && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PACKED_MUD))) {
                state = (site.is(Blocks.RED_SAND) ? Blocks.RED_SANDSTONE : Blocks.SANDSTONE).defaultBlockState();
            }
            if (isPlantState(state) && !state.canSurvive(level, pos)) {
                continue;
            }
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
        fillContainer(level, origin.offset(1, -4, -3), CampType.BUNKER, color);
    }

    /** Трава/папоротник маскировки (для проверки опоры при генерации). */
    public static boolean isPlantState(BlockState state) {
        return state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
    }

    /** Наполняет сундук лагеря лутом после завершения разворачивания (или генерации). */
    public static void fillLoot(BlockGetter level, BlockPos origin, CampType type, int color) {
        BlockPos chestPos = switch (type) {
            case SMALL_TENT -> origin.offset(1, 0, -2);
            case BIG_TENT -> origin.offset(-2, 0, -4);
            case BUNKER -> origin.offset(1, -5, -3);
        };
        fillContainer(level, chestPos, type, color);
    }

    private static void fillContainer(BlockGetter level, BlockPos chestPos, CampType type, int color) {
        if (!(level.getBlockEntity(chestPos) instanceof RandomizableContainerBlockEntity chest)) {
            return;
        }
        ItemStack cloth = new ItemStack(switch (Math.floorMod(color, 3)) {
            case 0 -> WItems.F_CAMO_CLOTH.get();
            case 1 -> WItems.D_CAMO_CLOTH.get();
            default -> WItems.S_CAMO_CLOTH.get();
        });
        switch (type) {
            case SMALL_TENT -> {
                chest.setItem(0, new ItemStack(Items.TORCH, 8));
                chest.setItem(1, new ItemStack(Items.COAL, 8));
                chest.setItem(2, new ItemStack(Items.COOKED_PORKCHOP, 4));
                cloth.setCount(2);
                chest.setItem(3, cloth);
            }
            case BIG_TENT -> {
                chest.setItem(0, new ItemStack(Items.TORCH, 16));
                chest.setItem(1, new ItemStack(Items.COAL, 16));
                chest.setItem(2, new ItemStack(Items.COOKED_PORKCHOP, 8));
                cloth.setCount(4);
                chest.setItem(3, cloth);
                chest.setItem(4, new ItemStack(Items.WHITE_WOOL, 4));
            }
            case BUNKER -> {
                chest.setItem(0, new ItemStack(Items.IRON_INGOT, 8));
                chest.setItem(1, new ItemStack(Items.COAL, 16));
                chest.setItem(2, new ItemStack(Items.COOKED_PORKCHOP, 8));
                chest.setItem(3, new ItemStack(Items.TORCH, 8));
                cloth.setCount(4);
                chest.setItem(4, cloth);
            }
        }
    }
}
