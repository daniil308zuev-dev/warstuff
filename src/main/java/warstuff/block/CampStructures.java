package warstuff.block;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;
import warstuff.registry.WItems;

/**
 * Раскладки лагерей (2.2): настоящие палатки из ткани и скатов и заглублённый бункер.
 *
 * <p>Раскладка строится программно: малая палатка 6x7 снаружи (внутри 4x5, стены 2, скат по
 * 3 блока), большая 8x11 (внутри 6x9, стены 3, скат по 4 блока), бункер - подземное
 * сооружение 7x7 на 3 блока ниже уровня земли с траншеей-лестницей с юга и низкой крышей
 * с бруствером из мешков. Вход у всех с юга (+Z).</p>
 *
 * <p>Одна и та же раскладка используется для разворачивания, проверки целостности при
 * сворачивании и для аудита, поэтому постройка и её «паспорт» не могут разойтись.</p>
 */
final class CampStructures {
    /** Один блок раскладки: смещение от origin и состояние. */
    record Placement(int dx, int dy, int dz, BlockState state) {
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

    private static BlockState window(int color) {
        return switch (Math.floorMod(color, 3)) {
            case 0 -> WBlocks.WFWINDOW.get().defaultBlockState();
            case 1 -> WBlocks.WDWINDOW.get().defaultBlockState();
            default -> WBlocks.WSWINDOW.get().defaultBlockState();
        };
    }

    private static BlockState roof(int color, TentRoofBlock.RampSide side, TentRoofBlock.RampProfile profile) {
        BlockState base = switch (Math.floorMod(color, 3)) {
            case 0 -> WBlocks.WTENTROOF_F.get().defaultBlockState();
            case 1 -> WBlocks.WTENTROOF_D.get().defaultBlockState();
            default -> WBlocks.WTENTROOF_S.get().defaultBlockState();
        };
        return base.setValue(TentRoofBlock.SIDE, side).setValue(TentRoofBlock.PROFILE, profile);
    }

    private static BlockState bed(BedPart part, Direction facing) {
        return Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.PART, part)
                .setValue(BedBlock.FACING, facing)
                .setValue(BlockStateProperties.OCCUPIED, false);
    }

    private static BlockState chest() {
        return Blocks.CHEST.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
    }

    private static BlockState furnace() {
        return Blocks.FURNACE.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.LIT, false);
    }

    private static BlockState door(DoubleBlockHalf half) {
        return Blocks.IRON_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.SOUTH)
                .setValue(DoorBlock.HALF, half)
                .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
                .setValue(DoorBlock.OPEN, false)
                .setValue(DoorBlock.POWERED, false);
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

    private static BlockState crafting() {
        return Blocks.CRAFTING_TABLE.defaultBlockState();
    }

    // ------------------------------------------------------------------ сборщик раскладки

    private static final class Builder {
        private final Map<BlockPos, Placement> map = new LinkedHashMap<>();

        void put(int dx, int dy, int dz, BlockState state) {
            this.map.put(new BlockPos(dx, dy, dz), new Placement(dx, dy, dz, state));
        }

        /** Воздух для расчистки: не перезаписывает уже поставленную мебель. */
        void air(int dx, int dy, int dz) {
            this.map.putIfAbsent(new BlockPos(dx, dy, dz),
                    new Placement(dx, dy, dz, Blocks.AIR.defaultBlockState()));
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

    private static List<Placement> smallTent(int color) {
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
        b.put(-2, 0, -2, bed(BedPart.HEAD, Direction.NORTH));
        b.put(-2, 0, -1, bed(BedPart.FOOT, Direction.NORTH));
        b.put(-1, 0, -2, furnace());
        b.put(0, 0, -2, crafting());
        b.put(1, 0, -2, chest());
        b.put(-1, 1, 0, hangingLantern());
        // расчистка: интерьер 4x5x2 и дверной проём 2x2
        b.fillAir(-2, 1, 0, 1, -2, 2);
        b.fillAir(-1, 0, 0, 1, 3, 3);
        return b.build();
    }

    // ------------------------------------------------------------------ большая палатка

    private static List<Placement> bigTent(int color) {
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
        // мебель: два спальных места вплотную к западной стене, изголовья к северной;
        // печь, верстак и сундук у северной стены; фонари под потолком
        b.put(-3, 0, -4, bed(BedPart.HEAD, Direction.NORTH));
        b.put(-3, 0, -3, bed(BedPart.FOOT, Direction.NORTH));
        b.put(-3, 0, -2, bed(BedPart.HEAD, Direction.NORTH));
        b.put(-3, 0, -1, bed(BedPart.FOOT, Direction.NORTH));
        b.put(0, 0, -4, furnace());
        b.put(1, 0, -4, crafting());
        b.put(2, 0, -4, chest());
        b.put(-1, 2, -2, hangingLantern());
        b.put(0, 2, 1, hangingLantern());
        // расчистка: интерьер 6x9x3 и дверной проём 2x2
        b.fillAir(-3, 2, 0, 2, -4, 4);
        b.fillAir(-1, 0, 0, 1, 5, 5);
        return b.build();
    }

    // ------------------------------------------------------------------ заглублённый бункер

    private static List<Placement> bunker(int color) {
        Builder b = new Builder();
        BlockState camo = camo(color);
        BlockState sandbag = sandbag(color);
        BlockState window = window(color);
        BlockState reinforcedStone = WBlocks.WREINFORCEDSTONE.get().defaultBlockState();
        BlockState reinforcedIron = WBlocks.WREINFORCEDIRON.get().defaultBlockState();

        // Бункер: x=-3..3, z=-10..-4; пол на 3 блока ниже земли (dy=-4), потолок-крыша dy=0.
        for (int x = -3; x <= 3; x++) {
            for (int z = -10; z <= -4; z++) {
                b.put(x, -4, z, reinforcedStone);
            }
        }
        // Стены бункера: 4 блока высотой (dy=-4..-1), верх на уровне земли.
        for (int y = -4; y <= -1; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -10; z <= -4; z++) {
                    boolean edge = Math.abs(x) == 3 || z == -10 || z == -4;
                    if (!edge) {
                        continue;
                    }
                    if (Math.abs(x) == 3 && (z == -10 || z == -4)) {
                        b.put(x, y, z, reinforcedIron); // углы
                    } else if (z == -4) {
                        if (x == -1 || x == 1) {
                            b.put(x, y, z, reinforcedIron); // стойки дверной рамы
                        } else if (x == 0) {
                            if (y == -3) {
                                b.put(x, y, z, door(DoubleBlockHalf.LOWER));
                            } else if (y == -2) {
                                b.put(x, y, z, door(DoubleBlockHalf.UPPER));
                            } else {
                                b.put(x, y, z, y == -1 ? window : camo); // амбразура над дверью
                            }
                        } else {
                            b.put(x, y, z, camo);
                        }
                    } else {
                        b.put(x, y, z, camo);
                    }
                }
            }
        }
        // Крыша на уровне земли: бронеплиты по краю, камуфляж в центре; сверху бруствер из мешков.
        for (int x = -3; x <= 3; x++) {
            for (int z = -10; z <= -4; z++) {
                boolean edge = Math.abs(x) == 3 || z == -10 || z == -4;
                b.put(x, 0, z, edge ? reinforcedStone : camo);
                if (edge) {
                    b.put(x, 1, z, sandbag);
                }
            }
        }

        // Траншея-лестница с юга: origin (0,0,0) - устье траншеи на уровне земли.
        // z=0: спуск на 1 блок, z=-1: на 2, z=-2..-3: площадка перед дверью на 3 блока ниже земли.
        for (int x = -1; x <= 1; x++) {
            b.put(x, -2, 0, reinforcedStone);
            b.put(x, -3, -1, reinforcedStone);
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -3; z <= -2; z++) {
                b.put(x, -4, z, reinforcedStone);
            }
        }
        // Стенки траншеи из камуфляжа и мешки сверху.
        for (int x : new int[]{-2, 2}) {
            for (int z = -3; z <= 0; z++) {
                for (int y = -4; y <= -1; y++) {
                    b.put(x, y, z, camo);
                }
                b.put(x, 0, z, sandbag);
            }
        }
        // Расчистка траншеи (воздух над ступенями).
        b.fillAir(-1, 1, -1, 0, 0, 0);
        b.fillAir(-1, 1, -2, 0, -1, -1);
        b.fillAir(-1, 1, -3, 0, -3, -2);

        // Мебель внутри: два спальных места вдоль западной стены изголовьями к северной,
        // печь/верстак/сундук у северной стены, фонари под потолком.
        b.put(-2, -3, -9, bed(BedPart.HEAD, Direction.NORTH));
        b.put(-2, -3, -8, bed(BedPart.FOOT, Direction.NORTH));
        b.put(-2, -3, -7, bed(BedPart.HEAD, Direction.NORTH));
        b.put(-2, -3, -6, bed(BedPart.FOOT, Direction.NORTH));
        b.put(0, -3, -9, furnace());
        b.put(1, -3, -9, crafting());
        b.put(2, -3, -9, chest());
        b.put(-1, -1, -7, hangingLantern());
        b.put(1, -1, -7, hangingLantern());
        // Расчистка интерьера 5x5x3.
        b.fillAir(-2, 2, -3, -1, -9, -5);
        return b.build();
    }

    // ------------------------------------------------------------------ общий API

    static List<Placement> build(CampType type, int color) {
        return switch (type) {
            case SMALL_TENT -> smallTent(color);
            case BIG_TENT -> bigTent(color);
            case BUNKER -> bunker(color);
        };
    }

    /** Можно ли свернуть лагерь кликом по этому блоку: мебель и сундук не трогаем. */
    static boolean isFoldableShell(BlockState state) {
        Block b = state.getBlock();
        return !(b instanceof ChestBlock || b instanceof BedBlock || b instanceof FurnaceBlock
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

    /** Наполняет сундук лагеря лутом после завершения разворачивания. */
    static void fillLoot(ServerLevel level, BlockPos origin, CampType type, int color) {
        BlockPos chestPos = switch (type) {
            case SMALL_TENT -> origin.offset(1, 0, -2);
            case BIG_TENT -> origin.offset(2, 0, -4);
            case BUNKER -> origin.offset(2, -3, -9);
        };
        if (!(level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest)) {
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
