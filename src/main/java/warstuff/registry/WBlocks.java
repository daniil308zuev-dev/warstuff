package warstuff.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import warstuff.WarStuff;
import warstuff.block.wBigTent;
import warstuff.block.wBunker;
import warstuff.block.CampHatchBlock;
import warstuff.block.wLightBlock;
import warstuff.block.wMineBlock;
import warstuff.block.wSmallTent;
import warstuff.block.wSupplyCrateBlock;
import warstuff.block.TentRoofBlock;
import warstuff.block.FortificationBlock;
import warstuff.block.FlashlightLightBlock;
import warstuff.block.RadioStationBlock;
import warstuff.block.ArmyLockerBlock;
import warstuff.block.BackpackBlock;
import warstuff.block.BlastDoorBlock;
import warstuff.block.CamoNetCanopyBlock;
import warstuff.block.ComplexGeneratorBlock;
import warstuff.block.ComplexLampBlock;
import warstuff.block.ComplexSafeBlock;
import warstuff.block.ComplexTerminalBlock;
import warstuff.block.FieldCotBlock;
import warstuff.block.FieldFloodlightBlock;
import warstuff.block.FieldTableBlock;
import warstuff.block.FieldTransmitterBlock;
import warstuff.block.GearRackBlock;
import warstuff.block.HazardBarrelBlock;
import warstuff.block.ServerRackBlock;
import warstuff.block.SquadBeaconBlock;
import warstuff.block.TruckPartBlock;
import warstuff.block.WallReconMapBlock;

/**
 * 55 блоков WarStuff 1.7.10 + 9 блоков лагерей (2.2/2.3): ткань стен, скаты крыши,
 * замаскированные люки бункера.
 *
 * <p>Порядок полей повторяет {@code .legacy/registry.csv}. В 1.7.10 свойства задавались
 * {@code Material} и цепочкой сеттеров: {@code setHardness(h)} заодно поднимал
 * взрывоустойчивость до {@code h * 5}, поэтому в 1.21.1 пишем
 * {@code destroyTime(h).explosionResistance(h * 5)} — иначе блоки стали бы уязвимее к взрывам,
 * чем в оригинале.</p>
 */
public final class WBlocks {
    public static final List<DeferredBlock<?>> ALL = new ArrayList<>();

    // Камуфляж: wBlock(Material.ground), hardness 4.
    public static DeferredBlock<Block> FCAMO;
    public static DeferredBlock<Block> DCAMO;
    public static DeferredBlock<Block> SCAMO;

    // Маскировочные сети: wTransparent(Material.leaves), hardness 0.5, звук травы.
    public static DeferredBlock<Block> FCAMONET;
    public static DeferredBlock<Block> DCAMONET;
    public static DeferredBlock<Block> SCAMONET;

    // Разворачиваются только палатки. Старые ящики бункеров нужны для загрузки миров.
    public static DeferredBlock<Block> WFSMALLTENT;
    public static DeferredBlock<Block> WDSMALLTENT;
    public static DeferredBlock<Block> WSSMALLTENT;
    public static DeferredBlock<Block> WFBIGTENT;
    public static DeferredBlock<Block> WDBIGTENT;
    public static DeferredBlock<Block> WSBIGTENT;
    public static DeferredBlock<Block> WFBUNKER;
    public static DeferredBlock<Block> WDBUNKER;
    public static DeferredBlock<Block> WSBUNKER;

    // Блоки новых палаток (2.2): только для построек, без предметов в творческой вкладке.
    public static DeferredBlock<Block> WTENTCANVAS_F;
    public static DeferredBlock<Block> WTENTCANVAS_D;
    public static DeferredBlock<Block> WTENTCANVAS_S;
    public static DeferredBlock<Block> WTENTROOF_F;
    public static DeferredBlock<Block> WTENTROOF_D;
    public static DeferredBlock<Block> WTENTROOF_S;
    public static DeferredBlock<Block> WCAMOHATCH_F;
    public static DeferredBlock<Block> WCAMOHATCH_D;
    public static DeferredBlock<Block> WCAMOHATCH_S;

    // Hazard-блоки: Material.cloth, hardness 1.
    public static DeferredBlock<Block> WKEEPCLEAR1;
    public static DeferredBlock<Block> WKEEPCLEAR2;
    public static DeferredBlock<Block> WHAZARDGLASS;

    public static DeferredBlock<Block> WFSANDBAGS;
    public static DeferredBlock<Block> WDSANDBAGS;
    public static DeferredBlock<Block> WSSANDBAGS;

    public static DeferredBlock<Block> WREINFORCEDIRON;
    public static DeferredBlock<Block> WREINFORCEDSTONE;
    public static DeferredBlock<Block> RUSTY_PLATING;
    public static DeferredBlock<warstuff.block.HelicopterPartBlock> HELICOPTER_PART;
    public static DeferredBlock<warstuff.block.HelicopterPartBlock.Engine> HELICOPTER_ENGINE;
    public static DeferredBlock<Block> WCARBONGLASS;
    public static DeferredBlock<Block> WREINFORCEDGLASS;

    public static DeferredBlock<Block> WCARBONBLOCK;
    public static DeferredBlock<Block> WCARBONLIGHTON;
    public static DeferredBlock<Block> WCARBONLIGHTOFF;

    // 16 видов carbon walling.
    public static DeferredBlock<Block> WCARBONWALLING;
    public static DeferredBlock<Block> WCARBONWALLINGWHITE;
    public static DeferredBlock<Block> WCARBONWALLINGORANGE;
    public static DeferredBlock<Block> WCARBONWALLINGMAGNETA;
    public static DeferredBlock<Block> WCARBONWALLINGLIGHTBLUE;
    public static DeferredBlock<Block> WCARBONWALLINGYELLOW;
    public static DeferredBlock<Block> WCARBONWALLINGLIME;
    public static DeferredBlock<Block> WCARBONWALLINGPINK;
    public static DeferredBlock<Block> WCARBONWALLINGGRAY;
    public static DeferredBlock<Block> WCARBONWALLINGLIGHTGRAY;
    public static DeferredBlock<Block> WCARBONWALLINGCYAN;
    public static DeferredBlock<Block> WCARBONWALLINGPURPLE;
    public static DeferredBlock<Block> WCARBONWALLINGBLUE;
    public static DeferredBlock<Block> WCARBONWALLINGBROWN;
    public static DeferredBlock<Block> WCARBONWALLINGGREEN;
    public static DeferredBlock<Block> WCARBONWALLINGRED;

    // Баррикады: wSidedBlock с отдельными текстурами стороны/верха/низа.
    public static DeferredBlock<Block> WBARRICADE;
    public static DeferredBlock<Block> WFBARRICADE;
    public static DeferredBlock<Block> WDBARRICADE;
    public static DeferredBlock<Block> WSBARRICADE;
    public static DeferredBlock<Block> WBARRICADEKC;
    public static DeferredBlock<Block> WFBARRICADEKC;
    public static DeferredBlock<Block> WDBARRICADEKC;
    public static DeferredBlock<Block> WSBARRICADEKC;

    public static DeferredBlock<Block> WFWINDOW;
    public static DeferredBlock<Block> WDWINDOW;
    public static DeferredBlock<Block> WSWINDOW;

    // Мина (2.12): не из 1.7.10, новинка порта.
    public static DeferredBlock<Block> WMINE;
    public static DeferredBlock<wSupplyCrateBlock> WSUPPLYCRATE;
    public static DeferredBlock<RadioStationBlock> RADIO_STATION;
    public static DeferredBlock<warstuff.block.ConvoyCache> CONVOY_CACHE;
    public static DeferredBlock<BackpackBlock> FOREST_PACK, DESERT_PACK, SNOW_PACK;
    public static DeferredBlock<Block> WPARACHUTE;
    public static DeferredBlock<Block> FLASHLIGHT_LIGHT;

    // Элементы армейского грузовика M35A2 (3.9.0): только в мире, без предметов и без дропа.
    public static DeferredBlock<TruckPartBlock> TRUCK_WHEEL;
    public static DeferredBlock<TruckPartBlock.Grille> TRUCK_GRILLE;
    public static DeferredBlock<TruckPartBlock.Triple> TRUCK_BUMPER;
    public static DeferredBlock<TruckPartBlock.Triple> TRUCK_HOOD;
    public static DeferredBlock<TruckPartBlock.Panel> TRUCK_BODY;
    public static DeferredBlock<Block> TRUCK_BED;
    public static DeferredBlock<Block> TRUCK_SHELTER;
    public static DeferredBlock<TruckPartBlock> TRUCK_DOOR;
    public static DeferredBlock<TruckPartBlock.Variant> TRUCK_DASH;
    public static DeferredBlock<TruckPartBlock> TRUCK_WINDSHIELD;
    public static DeferredBlock<TruckPartBlock.Triple> TRUCK_ROOF;
    public static DeferredBlock<TruckPartBlock> TRUCK_SLATS;
    public static DeferredBlock<TruckPartBlock.Canopy> TRUCK_CANVAS;
    public static DeferredBlock<TruckPartBlock.Triple> TRUCK_FENDER;
    public static DeferredBlock<TruckPartBlock.Variant> TRUCK_PILLAR;
    public static DeferredBlock<TruckPartBlock.Triple> TRUCK_CHASSIS;
    public static DeferredBlock<TruckPartBlock.Variant> TRUCK_STEP;
    public static DeferredBlock<TruckPartBlock> TRUCK_SEAT;

    // Секретный подземный комплекс (4.0.0): энергетика, гермодвери, терминалы и сейфы.
    public static DeferredBlock<ComplexGeneratorBlock> COMPLEX_GENERATOR;
    public static DeferredBlock<ComplexLampBlock> COMPLEX_LAMP;
    public static DeferredBlock<BlastDoorBlock> BLAST_DOOR;
    public static DeferredBlock<ComplexTerminalBlock> COMPLEX_TERMINAL;
    public static DeferredBlock<ServerRackBlock> COMPLEX_RACK;
    public static DeferredBlock<ComplexSafeBlock> COMPLEX_SAFE;

    // Зона заражения (4.1.0): повреждённая химическая бочка с облаком токсичного газа.
    public static DeferredBlock<HazardBarrelBlock> HAZARD_BARREL;

    // Полевая база (4.2.0): обустройство штаба и настенная разведкарта.
    public static DeferredBlock<FieldCotBlock> FIELD_COT;
    public static DeferredBlock<FieldTableBlock> FIELD_TABLE;
    public static DeferredBlock<ArmyLockerBlock> ARMY_LOCKER;
    public static DeferredBlock<GearRackBlock> GEAR_RACK;
    public static DeferredBlock<FieldFloodlightBlock> FIELD_FLOODLIGHT;
    public static DeferredBlock<CamoNetCanopyBlock> CAMO_NET_CANOPY;
    public static DeferredBlock<FieldTransmitterBlock> FIELD_TRANSMITTER;
    public static DeferredBlock<WallReconMapBlock> WALL_RECON_MAP;

    // Совместная разведка (4.3.0): переносной радиомаячок отряда.
    public static DeferredBlock<SquadBeaconBlock> SQUAD_BEACON;

    private WBlocks() {
    }

    public static void init() {
        FCAMO = ground("fcamo", 4.0F);
        DCAMO = ground("dcamo", 4.0F);
        SCAMO = ground("scamo", 4.0F);

        FCAMONET = net("fcamonet");
        DCAMONET = net("dcamonet");
        SCAMONET = net("scamonet");

        WFSMALLTENT = tent("wfsmalltent", 0, wSmallTent::new);
        WDSMALLTENT = tent("wdsmalltent", 1, wSmallTent::new);
        WSSMALLTENT = tent("wssmalltent", 2, wSmallTent::new);
        WFBIGTENT = tent("wfbigtent", 0, wBigTent::new);
        WDBIGTENT = tent("wdbigtent", 1, wBigTent::new);
        WSBIGTENT = tent("wsbigtent", 2, wBigTent::new);
        WFBUNKER = tent("wfbunker", 0, wBunker::new);
        WDBUNKER = tent("wdbunker", 1, wBunker::new);
        WSBUNKER = tent("wsbunker", 2, wBunker::new);

        WTENTCANVAS_F = canvas("wtentcanvas_f");
        WTENTCANVAS_D = canvas("wtentcanvas_d");
        WTENTCANVAS_S = canvas("wtentcanvas_s");
        WTENTROOF_F = roof("wtentroof_f");
        WTENTROOF_D = roof("wtentroof_d");
        WTENTROOF_S = roof("wtentroof_s");
        WCAMOHATCH_F = hatch("wcamohatch_f");
        WCAMOHATCH_D = hatch("wcamohatch_d");
        WCAMOHATCH_S = hatch("wcamohatch_s");

        WKEEPCLEAR1 = cloth("wkeepclear1");
        WKEEPCLEAR2 = cloth("wkeepclear2");
        WHAZARDGLASS = glass("whazardglass", 1.5F);

        WFSANDBAGS = sand("wfsandbags");
        WDSANDBAGS = sand("wdsandbags");
        WSSANDBAGS = sand("wssandbags");

        WREINFORCEDIRON = ground("wreinforcediron", 20.0F);
        WREINFORCEDSTONE = ground("wreinforcedstone", 15.0F);
        RUSTY_PLATING = ground("rusty_plating", 8.0F);
        HELICOPTER_PART = add(WarStuff.BLOCKS.registerBlock("helicopter_part",
                warstuff.block.HelicopterPartBlock::new, truckMetal().noOcclusion()));
        HELICOPTER_ENGINE = add(WarStuff.BLOCKS.registerBlock("helicopter_engine",
                warstuff.block.HelicopterPartBlock.Engine::new, truckMetal().noOcclusion()));
        WCARBONGLASS = glass("wcarbonglass", 18.0F);
        WREINFORCEDGLASS = glass("wreinforcedglass", 15.0F);

        WCARBONBLOCK = ground("wcarbonblock", 20.0F);
        WCARBONLIGHTON = add(WarStuff.BLOCKS.registerBlock("wcarbonlighton",
                props -> new wLightBlock(props, () -> WCARBONLIGHTOFF.get()),
                groundProps(20.0F).lightLevel(state -> 15)));
        WCARBONLIGHTOFF = add(WarStuff.BLOCKS.registerBlock("wcarbonlightoff",
                props -> new wLightBlock(props, () -> WCARBONLIGHTON.get()),
                groundProps(20.0F)));

        WCARBONWALLING = ground("wcarbonwalling", 20.0F);
        WCARBONWALLINGWHITE = ground("wcarbonwallingwhite", 20.0F);
        WCARBONWALLINGORANGE = ground("wcarbonwallingorange", 20.0F);
        WCARBONWALLINGMAGNETA = ground("wcarbonwallingmagneta", 20.0F);
        WCARBONWALLINGLIGHTBLUE = ground("wcarbonwallinglightblue", 20.0F);
        WCARBONWALLINGYELLOW = ground("wcarbonwallingyellow", 20.0F);
        WCARBONWALLINGLIME = ground("wcarbonwallinglime", 20.0F);
        WCARBONWALLINGPINK = ground("wcarbonwallingpink", 20.0F);
        WCARBONWALLINGGRAY = ground("wcarbonwallinggray", 20.0F);
        WCARBONWALLINGLIGHTGRAY = ground("wcarbonwallinglightgray", 20.0F);
        WCARBONWALLINGCYAN = ground("wcarbonwallingcyan", 20.0F);
        WCARBONWALLINGPURPLE = ground("wcarbonwallingpurple", 20.0F);
        WCARBONWALLINGBLUE = ground("wcarbonwallingblue", 20.0F);
        WCARBONWALLINGBROWN = ground("wcarbonwallingbrown", 20.0F);
        WCARBONWALLINGGREEN = ground("wcarbonwallinggreen", 20.0F);
        WCARBONWALLINGRED = ground("wcarbonwallingred", 20.0F);

        WBARRICADE = barricade("wbarricade");
        WFBARRICADE = barricade("wfbarricade");
        WDBARRICADE = barricade("wdbarricade");
        WSBARRICADE = barricade("wsbarricade");
        WBARRICADEKC = barricade("wbarricadekc");
        WFBARRICADEKC = barricade("wfbarricadekc");
        WDBARRICADEKC = barricade("wdbarricadekc");
        WSBARRICADEKC = barricade("wsbarricadekc");

        WFWINDOW = glass("wfwindow", 1.5F);
        WDWINDOW = glass("wdwindow", 1.5F);
        WSWINDOW = glass("wswindow", 1.5F);

        WMINE = add(WarStuff.BLOCKS.registerBlock("wmine", wMineBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .sound(SoundType.METAL)
                        .destroyTime(0.5F)
                        .explosionResistance(0.5F)
                        .noCollission()
                        .noOcclusion()));
        // Военный ящик снабжения (3.1): контейнер, который сбрасывают с неба на парашюте.
        WSUPPLYCRATE = add(WarStuff.BLOCKS.registerBlock("wsupplycrate", wSupplyCrateBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.WOOD)
                        .sound(SoundType.WOOD)
                        .destroyTime(2.0F)
                        .explosionResistance(12.0F)));
        // Купол парашюта (3.1): скрытый блок без предмета, рендерится только в связке с
        // падающим ящиком через SupplyDropRenderer.
        WPARACHUTE = add(WarStuff.BLOCKS.registerSimpleBlock("wparachute", BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOL)
                .sound(SoundType.WOOL)
                .noCollission()
                .noOcclusion()
                .noLootTable()));
        FLASHLIGHT_LIGHT = add(WarStuff.BLOCKS.registerBlock("wflashlight_light", FlashlightLightBlock::new,
                BlockBehaviour.Properties.of().noCollission().noOcclusion().replaceable().instabreak()
                        .lightLevel(state -> state.getValue(FlashlightLightBlock.EMISSION)).noLootTable()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
        FOREST_PACK = backpack("forest_backpack");
        DESERT_PACK = backpack("desert_backpack");
        SNOW_PACK = backpack("snow_backpack");
        CONVOY_CACHE = add(WarStuff.BLOCKS.registerBlock("convoy_cache", warstuff.block.ConvoyCache::new,
                BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK)
                        .strength(2.5F).noLootTable().noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        RADIO_STATION = add(WarStuff.BLOCKS.registerBlock("radio_station", RadioStationBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(4F, 12F).noLootTable().noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                        .lightLevel(state -> state.getValue(RadioStationBlock.STAGE) == 2 ? 8 : 0)));

        TRUCK_WHEEL = add(WarStuff.BLOCKS.registerBlock("truck_wheel",
                props -> new TruckPartBlock(props, Block.box(0, 0, 1, 16, 16, 16)),
                truckMetal().mapColor(MapColor.COLOR_BLACK).sound(SoundType.DEEPSLATE).noOcclusion()));
        TRUCK_GRILLE = add(WarStuff.BLOCKS.registerBlock("truck_grille",
                props -> new TruckPartBlock.Grille(props, Block.box(0, 0, 0, 16, 16, 16)),
                truckMetal().noOcclusion()));
        TRUCK_BUMPER = add(WarStuff.BLOCKS.registerBlock("truck_bumper",
                props -> new TruckPartBlock.Triple(props, Block.box(0, 6, 8, 16, 15, 16)),
                truckMetal().mapColor(MapColor.COLOR_GRAY).noOcclusion()));
        TRUCK_HOOD = add(WarStuff.BLOCKS.registerBlock("truck_hood",
                props -> new TruckPartBlock.Triple(props, Block.box(0, 0, 0, 16, 11, 16)),
                truckMetal().noOcclusion()));
        TRUCK_BODY = add(WarStuff.BLOCKS.registerBlock("truck_body", TruckPartBlock.Panel::new, truckMetal()));
        TRUCK_BED = add(WarStuff.BLOCKS.registerSimpleBlock("truck_bed",
                truckMetal().mapColor(MapColor.WOOD).sound(SoundType.WOOD)));
        TRUCK_SHELTER = add(WarStuff.BLOCKS.registerSimpleBlock("truck_shelter",
                truckMetal().mapColor(MapColor.COLOR_CYAN)));
        TRUCK_DOOR = add(WarStuff.BLOCKS.registerBlock("truck_door",
                props -> new TruckPartBlock(props, Block.box(0, 0, 0, 16, 16, 5)),
                truckMetal().noOcclusion()));
        TRUCK_DASH = add(WarStuff.BLOCKS.registerBlock("truck_dash",
                props -> new TruckPartBlock.Variant(props, Block.box(0, 0, 0, 16, 14, 16)),
                truckMetal().noOcclusion()));
        TRUCK_WINDSHIELD = add(WarStuff.BLOCKS.registerBlock("truck_windshield",
                props -> new TruckPartBlock(props, Block.box(0, 0, 5, 16, 16, 11)),
                BlockBehaviour.Properties.of().mapColor(MapColor.NONE).sound(SoundType.GLASS)
                        .strength(1.5F, 6.0F).noLootTable().noOcclusion()
                        .isViewBlocking((s, g, p) -> false).isSuffocating((s, g, p) -> false)));
        TRUCK_ROOF = add(WarStuff.BLOCKS.registerBlock("truck_roof",
                props -> new TruckPartBlock.Triple(props, Block.box(0, 0, 0, 16, 6, 16)),
                truckMetal().noOcclusion()));
        TRUCK_SLATS = add(WarStuff.BLOCKS.registerBlock("truck_slats",
                props -> new TruckPartBlock(props, Block.box(0, 0, 0, 16, 16, 5.5)),
                truckMetal().sound(SoundType.WOOD).noOcclusion()));
        TRUCK_CANVAS = add(WarStuff.BLOCKS.registerBlock("truck_canvas",
                props -> new TruckPartBlock.Canopy(props, Block.box(0, 0, 0, 16, 12, 16)),
                BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).sound(SoundType.WOOL)
                        .strength(1.0F, 5.0F).noLootTable().noOcclusion()));
        TRUCK_FENDER = add(WarStuff.BLOCKS.registerBlock("truck_fender",
                props -> new TruckPartBlock.Triple(props, Block.box(0, 0, 0, 16, 12, 16)),
                truckMetal().noOcclusion()));
        TRUCK_PILLAR = add(WarStuff.BLOCKS.registerBlock("truck_pillar",
                props -> new TruckPartBlock.Variant(props, Block.box(0, 0, 0, 16, 16, 16)),
                truckMetal().noOcclusion()));
        TRUCK_CHASSIS = add(WarStuff.BLOCKS.registerBlock("truck_chassis",
                props -> new TruckPartBlock.Triple(props, Block.box(0, 4, 0, 16, 16, 16)),
                truckMetal().mapColor(MapColor.COLOR_GRAY).noOcclusion()));
        TRUCK_STEP = add(WarStuff.BLOCKS.registerBlock("truck_step",
                props -> new TruckPartBlock.Variant(props, net.minecraft.world.phys.shapes.Shapes.or(
                        Block.box(0, 0, 0, 16, 8, 16), Block.box(0, 8, 0, 16, 16, 8))),
                truckMetal().mapColor(MapColor.COLOR_GRAY).noOcclusion()));
        TRUCK_SEAT = add(WarStuff.BLOCKS.registerBlock("truck_seat",
                props -> new TruckPartBlock(props, net.minecraft.world.phys.shapes.Shapes.or(
                        Block.box(1, 0, 1, 15, 7, 15), Block.box(1, 7, 11, 15, 16, 15))),
                BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).sound(SoundType.WOOL)
                        .strength(1.0F, 5.0F).noLootTable().noOcclusion()));

        COMPLEX_GENERATOR = add(WarStuff.BLOCKS.registerBlock("complex_generator", ComplexGeneratorBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(6.0F, 30.0F).noLootTable().noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                        .lightLevel(state -> {
                            int stage = state.getValue(ComplexGeneratorBlock.STAGE);
                            return stage == 3 ? 10 : stage == 2 ? 4 : 0;
                        })));
        COMPLEX_LAMP = add(WarStuff.BLOCKS.registerBlock("complex_lamp", ComplexLampBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(2.5F, 12.0F).noLootTable().noOcclusion()
                        .lightLevel(state -> state.getValue(ComplexLampBlock.ALARM) ? 9
                                : state.getValue(ComplexLampBlock.LIT) ? 14 : 0)));
        BLAST_DOOR = add(WarStuff.BLOCKS.registerBlock("blast_door", BlastDoorBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(10.0F, 60.0F).noLootTable().noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                        .lightLevel(state -> state.getValue(BlastDoorBlock.POWERED) ? 5 : 0)));
        COMPLEX_TERMINAL = add(WarStuff.BLOCKS.registerBlock("complex_terminal", ComplexTerminalBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(4.0F, 20.0F).noLootTable().noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                        .lightLevel(state -> state.getValue(ComplexTerminalBlock.POWERED) ? 7 : 0)));
        COMPLEX_RACK = add(WarStuff.BLOCKS.registerBlock("complex_rack", ServerRackBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(4.0F, 20.0F).noLootTable().noOcclusion()
                        .lightLevel(state -> state.getValue(ServerRackBlock.POWERED) ? 4 : 0)));
        COMPLEX_SAFE = add(WarStuff.BLOCKS.registerBlock("complex_safe", ComplexSafeBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(8.0F, 50.0F).noLootTable().noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        HAZARD_BARREL = add(WarStuff.BLOCKS.registerBlock("hazard_barrel", HazardBarrelBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).sound(SoundType.METAL)
                        .strength(3.0F, 15.0F).noLootTable().noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                        .lightLevel(state -> state.getValue(HazardBarrelBlock.LEAKING) ? 3 : 0)));

        FIELD_COT = add(WarStuff.BLOCKS.registerBlock("field_cot", FieldCotBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).sound(SoundType.WOOL)
                        .strength(1.0F, 4.0F).noOcclusion()));
        FIELD_TABLE = add(WarStuff.BLOCKS.registerBlock("field_table", FieldTableBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(2.0F, 6.0F).noOcclusion()));
        ARMY_LOCKER = add(WarStuff.BLOCKS.registerBlock("army_locker", ArmyLockerBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(3.5F, 15.0F).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        GEAR_RACK = add(WarStuff.BLOCKS.registerBlock("gear_rack", GearRackBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(2.5F, 10.0F).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        FIELD_FLOODLIGHT = add(WarStuff.BLOCKS.registerBlock("field_floodlight", FieldFloodlightBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(1.5F, 6.0F).noOcclusion()
                        .lightLevel(state -> state.getValue(FieldFloodlightBlock.LIT) ? 15 : 0)));
        CAMO_NET_CANOPY = add(WarStuff.BLOCKS.registerBlock("camo_net_canopy", CamoNetCanopyBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).sound(SoundType.GRASS)
                        .strength(0.4F, 2.0F).noOcclusion().noLootTable()
                        .isViewBlocking((s, g, p) -> false).isSuffocating((s, g, p) -> false)));
        FIELD_TRANSMITTER = add(WarStuff.BLOCKS.registerBlock("field_transmitter", FieldTransmitterBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(2.5F, 10.0F).noOcclusion()
                        .lightLevel(state -> state.getValue(FieldTransmitterBlock.ACTIVE) ? 6 : 0)));
        WALL_RECON_MAP = add(WarStuff.BLOCKS.registerBlock("wall_recon_map", WallReconMapBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD)
                        .strength(1.5F, 6.0F).noOcclusion()
                        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
        SQUAD_BEACON = add(WarStuff.BLOCKS.registerBlock("squad_beacon", SquadBeaconBlock::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                        .strength(1.5F, 6.0F).noOcclusion()
                        .lightLevel(state -> state.getValue(SquadBeaconBlock.ACTIVE) ? 9 : 0)));
    }

    private static DeferredBlock<Block> ground(String name, float hardness) {
        return add(WarStuff.BLOCKS.registerSimpleBlock(name, groundProps(hardness)));
    }

    private static DeferredBlock<Block> sand(String name) {
        return add(WarStuff.BLOCKS.registerBlock(name, props -> new FortificationBlock(props, true),
                BlockBehaviour.Properties.of()
                .mapColor(MapColor.SAND)
                .sound(SoundType.SAND)
                .destroyTime(5.0F)
                .explosionResistance(25.0F)));
    }

    private static DeferredBlock<Block> barricade(String name) {
        return add(WarStuff.BLOCKS.registerBlock(name, props -> new FortificationBlock(props, false),
                groundProps(3.0F)));
    }

    private static DeferredBlock<Block> cloth(String name) {
        return add(WarStuff.BLOCKS.registerSimpleBlock(name, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOL)
                .sound(SoundType.WOOL)
                .destroyTime(1.0F)
                .explosionResistance(5.0F)));
    }

    /** Ткань палатки: полный блок, только для построек (без предмета и без дропа). */
    private static DeferredBlock<Block> canvas(String name) {
        return add(WarStuff.BLOCKS.registerSimpleBlock(name, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOL)
                .sound(SoundType.WOOL)
                .destroyTime(1.0F)
                .explosionResistance(5.0F)
                .noLootTable()));
    }

    /** Скат палатки: ступенчатый клин из ткани, только для построек. */
    private static DeferredBlock<Block> roof(String name) {
        return add(WarStuff.BLOCKS.registerBlock(name, TentRoofBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOL)
                .sound(SoundType.WOOL)
                .destroyTime(1.0F)
                .explosionResistance(5.0F)
                .noOcclusion()
                .noLootTable()));
    }

    /** Замаскированный люк бункера: камуфляжная крышка с открыванием, только для построек. */
    private static DeferredBlock<Block> hatch(String name) {
        return add(WarStuff.BLOCKS.registerBlock(name, CampHatchBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .sound(SoundType.WOOD)
                .destroyTime(2.0F)
                .explosionResistance(10.0F)
                .noOcclusion()
                .noLootTable()));
    }

    private static DeferredBlock<Block> glass(String name, float hardness) {
        return add(WarStuff.BLOCKS.registerSimpleBlock(name, BlockBehaviour.Properties.of()
                .mapColor(MapColor.NONE)
                .sound(SoundType.GLASS)
                .destroyTime(hardness)
                .explosionResistance(hardness * 5.0F)
                .noOcclusion()));
    }

    /** Маскировочная сеть: в 1.7.10 Material.leaves + isOpaqueCube=false + звук травы. */
    private static DeferredBlock<Block> net(String name) {
        return add(WarStuff.BLOCKS.registerSimpleBlock(name, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .sound(SoundType.GRASS)
                .destroyTime(0.5F)
                .explosionResistance(2.5F)
                .noOcclusion()));
    }

    private static <B extends Block> DeferredBlock<B> tent(String name, int camo, TentFactory<B> factory) {
        return add(WarStuff.BLOCKS.registerBlock(name, props -> factory.create(props, camo), groundProps(1.0F)));
    }

    private static BlockBehaviour.Properties groundProps(float hardness) {
        // Material.ground в 1.7.10 имел цвет карты dirt (не stone).
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .sound(SoundType.GRAVEL)
                .destroyTime(hardness)
                .explosionResistance(hardness * 5.0F);
    }

    private static BlockBehaviour.Properties truckMetal() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GREEN)
                .sound(SoundType.METAL)
                .strength(3.5F, 10.0F)
                .noLootTable();
    }

    private static DeferredBlock<BackpackBlock> backpack(String name) {
        return add(WarStuff.BLOCKS.registerBlock(name, BackpackBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOL).sound(SoundType.WOOL).strength(.65F).noOcclusion().noLootTable()
                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    }

    private static <B extends Block> DeferredBlock<B> add(DeferredBlock<B> block) {
        ALL.add(block);
        return block;
    }

    @FunctionalInterface
    public interface TentFactory<B extends Block> {
        B create(BlockBehaviour.Properties props, int camo);
    }

    @SuppressWarnings("unused")
    private static <B extends Block> DeferredBlock<B> register(String name, Function<BlockBehaviour.Properties, B> factory) {
        return add(WarStuff.BLOCKS.registerBlock(name, factory::apply, groundProps(1.0F)));
    }
}
