package warstuff.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import warstuff.WarStuff;
import warstuff.entity.EntityBomb;
import warstuff.entity.EntityDynamite;
import warstuff.entity.EntityFlashbang;
import warstuff.entity.EntityGrenade;
import warstuff.item.wMedKit;
import warstuff.item.wMolotov;
import warstuff.item.wArmorItem;
import warstuff.item.wGasMaskItem;
import warstuff.item.wMineItem;
import warstuff.item.wKnifeItem;
import warstuff.item.wFlareGunItem;
import warstuff.entity.EntitySmokeGrenade;
import warstuff.entity.ThrowStats;
import warstuff.item.wThrowable;
import warstuff.item.wWaterCanteen;
import warstuff.item.WTooltip;
import warstuff.item.wFood;
import warstuff.item.wHintBlockItem;
import warstuff.item.BunkerLocatorItem;
import warstuff.item.FlashlightItem;
import warstuff.item.ReconMapItem;
import warstuff.item.BackpackItem;
import warstuff.item.KeycardItem;
import warstuff.item.MilitaryPaper;
import warstuff.item.MilitaryPaper.Sheet;
import warstuff.item.FieldRadioItem;
import warstuff.item.BinocularsItem;
import warstuff.item.NightVisionItem;
import warstuff.item.AntidoteItem;
import warstuff.item.CamoNetKitItem;
import warstuff.item.GasAnalyzerItem;
import warstuff.item.GasFilterItem;
import warstuff.item.HazmatArmorItem;

/**
 * 42 предмета и 57 block item'ов WarStuff (плюс новые 2.1-3.1: детектор, противогаз,
 * сигнальная ракета и прочее; счётчики см. в конце init).
 *
 * <p>Порядок регистрации повторяет 1.7.10 ({@code .legacy/registry.csv}), потому что он же
 * задаёт порядок предметов в творческой вкладке. Характеристики — из
 * {@code .legacy/resolved/warstuff/warstuff.java}.</p>
 */
public final class WItems {
    /** Все предметы в порядке 1.7.10 — 95 записей для вкладки (новинки 2.1 у взрывчатки, детектор 2.7 у лагерей). */
    public static final List<DeferredItem<?>> ALL = new ArrayList<>();

    public static DeferredItem<ArmorItem> WF_HELMET;
    public static DeferredItem<ArmorItem> WF_BODY;
    public static DeferredItem<ArmorItem> WF_LEGS;
    public static DeferredItem<ArmorItem> WF_BOOTS;
    public static DeferredItem<ArmorItem> WD_HELMET;
    public static DeferredItem<ArmorItem> WD_BODY;
    public static DeferredItem<ArmorItem> WD_LEGS;
    public static DeferredItem<ArmorItem> WD_BOOTS;
    public static DeferredItem<ArmorItem> WS_HELMET;
    public static DeferredItem<ArmorItem> WS_BODY;
    public static DeferredItem<ArmorItem> WS_LEGS;
    public static DeferredItem<ArmorItem> WS_BOOTS;
    public static DeferredItem<ArmorItem> GAS_MASK;
    public static DeferredItem<NightVisionItem> NIGHT_VISION;
    public static DeferredItem<ArmorItem> HAZMAT_BODY;
    public static DeferredItem<ArmorItem> HAZMAT_LEGS;
    public static DeferredItem<ArmorItem> HAZMAT_BOOTS;
    public static DeferredItem<Item> GAS_FILTER;
    public static DeferredItem<Item> GAS_ANALYZER;
    public static DeferredItem<Item> ANTIDOTE;
    public static DeferredItem<BlockItem> WMINE;
    public static DeferredItem<Item> FLARE_GUN;
    public static DeferredItem<BlockItem> WSUPPLYCRATE;
    /** Старый id 3.0.0: предметы из старых миров теперь работают как ракетница. */
    public static DeferredItem<Item> LEGACY_SIGNAL_FLARE;

    public static DeferredItem<Item> SMALL_MEDKIT;
    public static DeferredItem<Item> BIG_MEDKIT;
    public static DeferredItem<Item> PAINKILLER;
    public static DeferredItem<Item> EMERGENCY_BANDAGE;

    public static DeferredItem<SwordItem> KNIFE;
    public static DeferredItem<SwordItem> KNIFE2;
    public static DeferredItem<SwordItem> KNIFE3;

    public static DeferredItem<Item> BOMB;
    public static DeferredItem<Item> DYNAMITE;
    public static DeferredItem<Item> GRENADE;
    public static DeferredItem<Item> GRENADE_M67;
    public static DeferredItem<Item> GRENADE_M67_GOLD;
    public static DeferredItem<Item> DYNAMITE_BUNDLE;

    public static DeferredItem<Item> HAZARD_TAPE;
    public static DeferredItem<Item> F_CAMO_CLOTH;
    public static DeferredItem<Item> D_CAMO_CLOTH;
    public static DeferredItem<Item> S_CAMO_CLOTH;
    public static DeferredItem<Item> BUNKER_LOCATOR;
    public static DeferredItem<Item> FLASHLIGHT;
    public static DeferredItem<Item> FIELD_RADIO;
    public static DeferredItem<Item> BINOCULARS;
    public static DeferredItem<Item> RECON_MAP;
    public static DeferredItem<Item> LOGBOOK, DOG_TAG, METAL_DETECTOR, ENTRENCHING_TOOL;
    public static DeferredItem<Item> POWER_FUSE, FUEL_CANISTER;
    public static DeferredItem<Item> FIELD_MANUAL;
    public static DeferredItem<BlockItem> FIELD_COT, FIELD_TABLE, ARMY_LOCKER, GEAR_RACK,
            FIELD_FLOODLIGHT, FIELD_TRANSMITTER, WALL_RECON_MAP, SQUAD_BEACON;
    public static DeferredItem<Item> CAMO_NET_SMALL, CAMO_NET_MEDIUM, CAMO_NET_LARGE;
    public static final java.util.Map<KeycardItem.Tier, DeferredItem<KeycardItem>> CARDS =
            new java.util.EnumMap<>(KeycardItem.Tier.class);
    public static final java.util.Map<Sheet, DeferredItem<MilitaryPaper>> PAPERS = new java.util.EnumMap<>(Sheet.class);

    public static DeferredItem<Item> MRE;
    public static DeferredItem<Item> WATER_CANTEEN_FULL;
    public static DeferredItem<Item> WATER_CANTEEN_EMPTY;

    public static DeferredItem<Item> SAND_BAG;
    public static DeferredItem<Item> HEAVY_PLATING;
    public static DeferredItem<Item> RAW_CARBON;
    public static DeferredItem<Item> CARBON_PLATING;

    /** Коктейль Молотова - новинка 2.1, в 1.7.10 его не было. */
    public static DeferredItem<Item> MOLOTOV;

    /** Дымовая граната - новинка 2.1: не взрывается, а выпускает облако дыма. */
    public static DeferredItem<Item> SMOKE_GRENADE;

    /** Флешбанг - новинка 2.1: ослепляет и мутит в радиусе без урона. */
    public static DeferredItem<Item> FLASHBANG;

    private WItems() {
    }

    public static void init() {
        // Броня: в 1.7.10 все три сета на одном материале, текстура выбиралась классом предмета.
        WF_HELMET = armor("wfhelmet", WMaterials.FOREST_ARMOR, ArmorItem.Type.HELMET, wArmorItem.FOREST_KEY);
        WF_BODY = armor("wfbody", WMaterials.FOREST_ARMOR, ArmorItem.Type.CHESTPLATE, wArmorItem.FOREST_KEY);
        WF_LEGS = armor("wflegs", WMaterials.FOREST_ARMOR, ArmorItem.Type.LEGGINGS, wArmorItem.FOREST_KEY);
        WF_BOOTS = armor("wfboots", WMaterials.FOREST_ARMOR, ArmorItem.Type.BOOTS, wArmorItem.FOREST_KEY);
        WD_HELMET = armor("wdhelmet", WMaterials.DESERT_ARMOR, ArmorItem.Type.HELMET, wArmorItem.DESERT_KEY);
        WD_BODY = armor("wdbody", WMaterials.DESERT_ARMOR, ArmorItem.Type.CHESTPLATE, wArmorItem.DESERT_KEY);
        WD_LEGS = armor("wdlegs", WMaterials.DESERT_ARMOR, ArmorItem.Type.LEGGINGS, wArmorItem.DESERT_KEY);
        WD_BOOTS = armor("wdboots", WMaterials.DESERT_ARMOR, ArmorItem.Type.BOOTS, wArmorItem.DESERT_KEY);
        WS_HELMET = armor("wshelmet", WMaterials.SNOW_ARMOR, ArmorItem.Type.HELMET, wArmorItem.SNOW_KEY);
        WS_BODY = armor("wsbody", WMaterials.SNOW_ARMOR, ArmorItem.Type.CHESTPLATE, wArmorItem.SNOW_KEY);
        WS_LEGS = armor("wslegs", WMaterials.SNOW_ARMOR, ArmorItem.Type.LEGGINGS, wArmorItem.SNOW_KEY);
        WS_BOOTS = armor("wsboots", WMaterials.SNOW_ARMOR, ArmorItem.Type.BOOTS, wArmorItem.SNOW_KEY);
        GAS_MASK = gasMask("wgasmask");
        NIGHT_VISION = item("wnvg", NightVisionItem::new);
        HAZMAT_BODY = hazmatArmor("hazmat_body", ArmorItem.Type.CHESTPLATE);
        HAZMAT_LEGS = hazmatArmor("hazmat_legs", ArmorItem.Type.LEGGINGS);
        HAZMAT_BOOTS = hazmatArmor("hazmat_boots", ArmorItem.Type.BOOTS);
        GAS_FILTER = item("gas_filter", GasFilterItem::new);
        GAS_ANALYZER = item("gas_analyzer", GasAnalyzerItem::new);
        ANTIDOTE = item("antidote", AntidoteItem::new);

        blockItem(WBlocks.FCAMO);
        blockItem(WBlocks.DCAMO);
        blockItem(WBlocks.SCAMO);
        blockItem(WBlocks.FCAMONET);
        blockItem(WBlocks.DCAMONET);
        blockItem(WBlocks.SCAMONET);
        blockItem(WBlocks.WFSMALLTENT, "tooltip.warstuff.camp_place", "tooltip.warstuff.camp_fold");
        blockItem(WBlocks.WDSMALLTENT, "tooltip.warstuff.camp_place", "tooltip.warstuff.camp_fold");
        blockItem(WBlocks.WSSMALLTENT, "tooltip.warstuff.camp_place", "tooltip.warstuff.camp_fold");
        blockItem(WBlocks.WFBIGTENT, "tooltip.warstuff.camp_place", "tooltip.warstuff.camp_fold");
        blockItem(WBlocks.WDBIGTENT, "tooltip.warstuff.camp_place", "tooltip.warstuff.camp_fold");
        blockItem(WBlocks.WSBIGTENT, "tooltip.warstuff.camp_place", "tooltip.warstuff.camp_fold");
        blockItem(WBlocks.WFBUNKER, "tooltip.warstuff.bunker_hatch", "tooltip.warstuff.bunker_world_only");
        blockItem(WBlocks.WDBUNKER, "tooltip.warstuff.bunker_hatch", "tooltip.warstuff.bunker_world_only");
        blockItem(WBlocks.WSBUNKER, "tooltip.warstuff.bunker_hatch", "tooltip.warstuff.bunker_world_only");
        // В выживании детектор даёт район поиска. Перенос доступен в творческом режиме.
        for (var pack : List.of(WBlocks.FOREST_PACK, WBlocks.DESERT_PACK, WBlocks.SNOW_PACK)) {
            item(pack.getId().getPath(), props -> new BackpackItem(pack.get(), props));
        }
        BUNKER_LOCATOR = item("wbunkerlocator", props -> new BunkerLocatorItem(props.stacksTo(1)));
        FLASHLIGHT = item("wflashlight", props -> new FlashlightItem(props.stacksTo(1)));
        FIELD_RADIO = item("wfieldradio", props -> new FieldRadioItem(props.stacksTo(1)));
        BINOCULARS = item("wbinoculars", props -> new BinocularsItem(props.stacksTo(1)));
        for (var tier : KeycardItem.Tier.values()) {
            CARDS.put(tier, item(tier.id(), props -> new KeycardItem(props, tier)));
        }
        RECON_MAP = item("wreconmap", ReconMapItem::new);
        LOGBOOK = item("convoy_log", p -> new warstuff.item.ConvoyLog(p, true));
        DOG_TAG = item("driver_tag", p -> new warstuff.item.ConvoyLog(p, false));
        METAL_DETECTOR = item("metal_detector", warstuff.item.MetalDetector::new);
        ENTRENCHING_TOOL = item("entrenching_tool", p -> new net.minecraft.world.item.ShovelItem(
                net.minecraft.world.item.Tiers.IRON, p.attributes(net.minecraft.world.item.ShovelItem.createAttributes(
                net.minecraft.world.item.Tiers.IRON, 1.0F, -3.0F))));
        FIELD_MANUAL = item("field_manual", warstuff.item.FieldManual::new);
        POWER_FUSE = item("power_fuse", p -> hintItem(p.stacksTo(16), "tooltip.warstuff.power_fuse"));
        FUEL_CANISTER = item("fuel_canister", p -> hintItem(p.stacksTo(1), "tooltip.warstuff.fuel_canister"));
        FIELD_COT = blockItem(WBlocks.FIELD_COT, "tooltip.warstuff.field_cot");
        FIELD_TABLE = blockItem(WBlocks.FIELD_TABLE, "tooltip.warstuff.field_table");
        ARMY_LOCKER = blockItem(WBlocks.ARMY_LOCKER, "tooltip.warstuff.army_locker");
        GEAR_RACK = blockItem(WBlocks.GEAR_RACK, "tooltip.warstuff.gear_rack");
        FIELD_FLOODLIGHT = blockItem(WBlocks.FIELD_FLOODLIGHT, "tooltip.warstuff.field_floodlight");
        CAMO_NET_SMALL = item("camo_net_small", p -> new CamoNetKitItem(p, 2));
        CAMO_NET_MEDIUM = item("camo_net_medium", p -> new CamoNetKitItem(p, 3));
        CAMO_NET_LARGE = item("camo_net_large", p -> new CamoNetKitItem(p, 5));
        FIELD_TRANSMITTER = blockItem(WBlocks.FIELD_TRANSMITTER, "tooltip.warstuff.field_transmitter");
        WALL_RECON_MAP = blockItem(WBlocks.WALL_RECON_MAP, "tooltip.warstuff.wall_recon_map");
        SQUAD_BEACON = blockItem(WBlocks.SQUAD_BEACON, "tooltip.warstuff.squad_beacon");
        for (Sheet sheet : Sheet.values()) {
            PAPERS.put(sheet, item(sheet.id, props -> new MilitaryPaper(props, sheet)));
        }

        SMALL_MEDKIT = item("wsmallmedkit", props -> new wMedKit(props.stacksTo(1), wMedKit.Treatment.SMALL));
        BIG_MEDKIT = item("wbigmedkit", props -> new wMedKit(props.stacksTo(1), wMedKit.Treatment.BIG));
        PAINKILLER = item("wpainkiller", props -> new wMedKit(props.stacksTo(8), wMedKit.Treatment.PAINKILLER));
        EMERGENCY_BANDAGE = item("wemergencybandage", props -> new wMedKit(props.stacksTo(8), wMedKit.Treatment.BANDAGE));

        KNIFE = item("wknife", props -> knife(props, WMaterials.COMBAT_KNIFE, 6.0F));
        KNIFE2 = item("wknife2", props -> knife(props, WMaterials.TACTICAL_KNIFE, 7.0F));
        KNIFE3 = item("wknife3", props -> knife(props, WMaterials.ARMY_KNIFE, 8.0F));

        // Взрывчатка: ThrowStats(радиус взрыва, фитиль в тиках, урон осколков, радиус осколков).
        // Бомба и динамит - без осколков. Гранаты различаются мощностью и осколками:
        // Mk2 - лёгкая, M67 - базовая, золотая M67 - усиленная с коротким фитилём.
        BOMB = item("wbomb", props -> new wThrowable(props.stacksTo(1),
                new ThrowStats(1.5F, 50, 0.0F, 0.0), EntityBomb::new));
        DYNAMITE = item("wdynamite", props -> new wThrowable(props.stacksTo(1),
                new ThrowStats(2.5F, 50, 0.0F, 0.0), EntityDynamite::new));
        GRENADE = item("wgrenade", props -> new wThrowable(props.stacksTo(1),
                new ThrowStats(3.5F, 50, 5.0F, 5.0), EntityGrenade::new, null,
                WSounds.GRENADE_THROW));
        GRENADE_M67 = item("wgrenadem67", props -> new wThrowable(props.stacksTo(1),
                new ThrowStats(4.0F, 50, 6.0F, 6.0), EntityGrenade::new, null,
                WSounds.GRENADE_THROW));
        GRENADE_M67_GOLD = item("wgrenadem67gold", props -> new wThrowable(props.stacksTo(1),
                new ThrowStats(4.5F, 40, 8.0F, 7.0), EntityGrenade::new, null,
                WSounds.GRENADE_THROW));
        DYNAMITE_BUNDLE = item("wdynamitebundle", props -> new wThrowable(props.stacksTo(1),
                new ThrowStats(10.5F, 50, 0.0F, 0.0), EntityDynamite::new));

        // Новинки 2.1 стоят рядом с остальной взрывчаткой, а не в конце вкладки.
        MOLOTOV = item("wmolotov", props -> new wMolotov(props.stacksTo(16)));
        SMOKE_GRENADE = item("wsmokegrenade",
                props -> new wThrowable(props.stacksTo(16), new ThrowStats(0.0F, 50, 0.0F, 0.0),
                        EntitySmokeGrenade::new, smokeTooltip(), WSounds.GRENADE_THROW));
        FLASHBANG = item("wflashbang", props -> new wThrowable(props.stacksTo(16),
                new ThrowStats(0.0F, 50, 0.0F, 0.0), EntityFlashbang::new, flashbangTooltip(),
                WSounds.FLASHBANG_THROW));

        blockItem(WBlocks.WKEEPCLEAR1);
        blockItem(WBlocks.WKEEPCLEAR2);
        blockItem(WBlocks.WHAZARDGLASS);

        HAZARD_TAPE = item("whazardtape", Item::new);
        F_CAMO_CLOTH = item("wfcamocloth", Item::new);
        D_CAMO_CLOTH = item("wdcamocloth", Item::new);
        S_CAMO_CLOTH = item("wscamocloth", Item::new);

        MRE = item("wmre", props -> new wFood(props.stacksTo(8), 8, 0.6F));
        // В 1.7.10 setContainerItem(wWaterCanteenEmpty) передавал ещё не созданное поле (null),
        // поэтому craftRemainder не задаём: поведение остаётся оригинальным.
        WATER_CANTEEN_FULL = item("wwatercanteenfull", props -> new wWaterCanteen(props.stacksTo(1)));
        WATER_CANTEEN_EMPTY = item("wwatercanteenempty", Item::new);

        blockItem(WBlocks.WFSANDBAGS);
        blockItem(WBlocks.WDSANDBAGS);
        blockItem(WBlocks.WSSANDBAGS);

        SAND_BAG = item("wsandbag", Item::new);

        blockItem(WBlocks.WREINFORCEDIRON);
        blockItem(WBlocks.WREINFORCEDSTONE);
        blockItem(WBlocks.RUSTY_PLATING);

        HEAVY_PLATING = item("wheavyplating", Item::new);

        blockItem(WBlocks.WCARBONGLASS);
        blockItem(WBlocks.WREINFORCEDGLASS);

        RAW_CARBON = item("wrawcarbon", Item::new);

        blockItem(WBlocks.WCARBONBLOCK);
        blockItem(WBlocks.WCARBONLIGHTON, "tooltip.warstuff.toggle");
        blockItem(WBlocks.WCARBONLIGHTOFF, "tooltip.warstuff.toggle");
        blockItem(WBlocks.WCARBONWALLING);
        blockItem(WBlocks.WCARBONWALLINGWHITE);
        blockItem(WBlocks.WCARBONWALLINGORANGE);
        blockItem(WBlocks.WCARBONWALLINGMAGNETA);
        blockItem(WBlocks.WCARBONWALLINGLIGHTBLUE);
        blockItem(WBlocks.WCARBONWALLINGYELLOW);
        blockItem(WBlocks.WCARBONWALLINGLIME);
        blockItem(WBlocks.WCARBONWALLINGPINK);
        blockItem(WBlocks.WCARBONWALLINGGRAY);
        blockItem(WBlocks.WCARBONWALLINGLIGHTGRAY);
        blockItem(WBlocks.WCARBONWALLINGCYAN);
        blockItem(WBlocks.WCARBONWALLINGPURPLE);
        blockItem(WBlocks.WCARBONWALLINGBLUE);
        blockItem(WBlocks.WCARBONWALLINGBROWN);
        blockItem(WBlocks.WCARBONWALLINGGREEN);
        blockItem(WBlocks.WCARBONWALLINGRED);

        CARBON_PLATING = item("wcarbonplating", Item::new);

        blockItem(WBlocks.WBARRICADE);
        blockItem(WBlocks.WFBARRICADE);
        blockItem(WBlocks.WDBARRICADE);
        blockItem(WBlocks.WSBARRICADE);
        blockItem(WBlocks.WBARRICADEKC);
        blockItem(WBlocks.WFBARRICADEKC);
        blockItem(WBlocks.WDBARRICADEKC);
        blockItem(WBlocks.WSBARRICADEKC);

        blockItem(WBlocks.WFWINDOW);
        blockItem(WBlocks.WDWINDOW);
        blockItem(WBlocks.WSWINDOW);
        WMINE = mineItem("wmine");
        FLARE_GUN = item("wflaregun", props -> new wFlareGunItem(props.stacksTo(16)));
        WSUPPLYCRATE = blockItem(WBlocks.WSUPPLYCRATE, "tooltip.warstuff.supply_crate");
        // Совместимость с сохранениями 3.0.0: старый id не попадает во вкладку и теги, но
        // загружается как та же ракетница, чтобы предметы из старых миров не пропадали.
        LEGACY_SIGNAL_FLARE = WarStuff.ITEMS.registerItem("wsignalflare",
                props -> new wFlareGunItem(props.stacksTo(16)));

    }

    private static DeferredItem<ArmorItem> armor(String name, net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial> material,
            ArmorItem.Type type, String bonusKey) {
        DeferredItem<ArmorItem> item = WarStuff.ITEMS.registerItem(name,
                props -> new wArmorItem(material, type,
                        props.durability(type.getDurability(WMaterials.ARMOR_DURABILITY_MULTIPLIER)), bonusKey));
        ALL.add(item);
        return item;
    }

    /** Противогаз (2.11): отдельный шлем, не входящий в комплекты брони. */
    private static DeferredItem<ArmorItem> gasMask(String name) {
        DeferredItem<ArmorItem> item = WarStuff.ITEMS.registerItem(name,
                props -> new wGasMaskItem(WMaterials.GAS_MASK, ArmorItem.Type.HELMET,
                        props.durability(ArmorItem.Type.HELMET.getDurability(WMaterials.ARMOR_DURABILITY_MULTIPLIER))));
        ALL.add(item);
        return item;
    }

    /** Элемент костюма химзащиты (4.1.0): носится вместе с противогазом. */
    private static DeferredItem<ArmorItem> hazmatArmor(String name, ArmorItem.Type type) {
        DeferredItem<ArmorItem> item = WarStuff.ITEMS.registerItem(name,
                props -> new HazmatArmorItem(WMaterials.HAZMAT_ARMOR, type,
                        props.durability(type.getDurability(WMaterials.ARMOR_DURABILITY_MULTIPLIER))));
        ALL.add(item);
        return item;
    }

    private static DeferredItem<BlockItem> blockItem(DeferredBlock<?> block) {
        String name = block.unwrapKey().orElseThrow().location().getPath();
        DeferredItem<BlockItem> item = WarStuff.ITEMS.registerSimpleBlockItem(name, block::get);
        ALL.add(item);
        return item;
    }

    /** BlockItem с подсказками в тултипе (палатки, бункеры, светильник). */
    private static DeferredItem<BlockItem> blockItem(DeferredBlock<?> block, String... tooltipKeys) {
        String name = block.unwrapKey().orElseThrow().location().getPath();
        DeferredItem<BlockItem> item = WarStuff.ITEMS.registerItem(name,
                props -> new wHintBlockItem(block.get(), props, tooltipKeys));
        ALL.add(item);
        return item;
    }

    /** Мина (2.12): block item с тултипом характеристик. */
    private static DeferredItem<BlockItem> mineItem(String name) {
        DeferredItem<BlockItem> item = WarStuff.ITEMS.registerItem(name,
                props -> new wMineItem(WBlocks.WMINE.get(), props));
        ALL.add(item);
        return item;
    }

    /** Строки о зоне задымления для дымовой гранаты. */
    private static wThrowable.TooltipAppender smokeTooltip() {
        return tooltip -> {
            tooltip.add(WTooltip.stat("tooltip.warstuff.smoke_radius", WTooltip.num(EntitySmokeGrenade.RADIUS)));
            tooltip.add(WTooltip.stat("tooltip.warstuff.smoke_time", WTooltip.num(EntitySmokeGrenade.SMOKE_TICKS / 20.0)));
            tooltip.add(WTooltip.stat("tooltip.warstuff.smoke_effect"));
        };
    }

    /** Строки флешбанга: радиус вспышки, длительность слепоты и тошноты, без урона. */
    private static wThrowable.TooltipAppender flashbangTooltip() {
        return tooltip -> {
            tooltip.add(WTooltip.stat("tooltip.warstuff.flash_radius", WTooltip.num(EntityFlashbang.RADIUS)));
            tooltip.add(WTooltip.stat("tooltip.warstuff.blind_time", WTooltip.num(EntityFlashbang.BLIND_TICKS / 20.0)));
            tooltip.add(WTooltip.stat("tooltip.warstuff.nausea_time", WTooltip.num(EntityFlashbang.NAUSEA_TICKS / 20.0)));
            tooltip.add(WTooltip.stat("tooltip.warstuff.stun_time", WTooltip.num(EntityFlashbang.STUN_TICKS / 20.0)));
            tooltip.add(WTooltip.stat("tooltip.warstuff.freeze_time", WTooltip.num(EntityFlashbang.MOB_FREEZE_TICKS / 20.0)));
            tooltip.add(WTooltip.stat("tooltip.warstuff.no_damage"));
        };
    }

    private static <I extends Item> DeferredItem<I> item(String name, Function<Item.Properties, ? extends I> factory) {
        DeferredItem<I> item = WarStuff.ITEMS.registerItem(name, factory);
        ALL.add(item);
        return item;
    }

    private static Item hintItem(Item.Properties props, String tooltipKey) {
        return new Item(props) {
            @Override
            public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                    List<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
                tooltip.add(WTooltip.hint(tooltipKey));
            }
        };
    }

    /**
     * Нож. В 1.7.10 он бил на 7/8/9 без задержки, в современном бою это вчетверо сильнее меча.
     * Теперь быстрый, но лёгкий удар; сильная сторона ножа - бросок.
     */
    private static SwordItem knife(Item.Properties props, net.minecraft.world.item.Tier tier, float throwDamage) {
        ItemAttributeModifiers modifiers = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,
                                2.0 + tier.getAttackDamageBonus(), AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,
                                WMaterials.KNIFE_ATTACK_SPEED - 4.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
        return new wKnifeItem(tier, props.stacksTo(1)
                .durability(tier.getUses())
                .attributes(modifiers), throwDamage);
    }
}
