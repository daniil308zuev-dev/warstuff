package warstuff;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.ItemUsedOnLocationTrigger;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import warstuff.entity.EntityGrenade;
import warstuff.entity.EntityBomb;
import warstuff.entity.EntityDynamite;
import warstuff.entity.EntityFlashbang;
import warstuff.entity.EntityMolotov;
import warstuff.entity.EntitySmokeGrenade;
import warstuff.entity.EntityThrownKnife;
import warstuff.entity.EntitySignalFlare;
import warstuff.entity.EntitySupplyDrop;
import warstuff.entity.EntityPlaneShadow;
import warstuff.entity.ThrowStats;
import warstuff.item.wThrowable;
import warstuff.item.wGasMaskItem;
import warstuff.item.AntidoteItem;
import warstuff.item.CamoNetKitItem;
import warstuff.item.GasAnalyzerItem;
import warstuff.item.GasFilterItem;
import warstuff.item.HazmatArmorItem;
import warstuff.item.NightVisionItem;
import warstuff.item.ReconNotes;
import warstuff.item.ReconIntel;
import warstuff.item.MilitaryPaper.Sheet;
import warstuff.network.AssemblePayload;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import warstuff.item.wMineItem;
import warstuff.item.wKnifeItem;
import warstuff.item.wFlareGunItem;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.block.ArmyLockerBlock;
import warstuff.block.ArmyLockerBlockEntity;
import warstuff.block.BackpackMenu;
import warstuff.block.BlastDoorBlock;
import warstuff.block.CamoNetCanopyBlock;
import warstuff.block.ComplexGeneratorBlock;
import warstuff.block.ComplexGeneratorBlockEntity;
import warstuff.block.ComplexLampBlock;
import warstuff.block.ComplexSafeBlock;
import warstuff.block.ComplexSafeBlockEntity;
import warstuff.block.ComplexTerminalBlock;
import warstuff.block.ComplexTerminalBlockEntity;
import warstuff.block.FieldCotBlock;
import warstuff.block.FieldFloodlightBlock;
import warstuff.block.FieldFloodlightBlockEntity;
import warstuff.block.FieldTableBlock;
import warstuff.block.FieldTransmitterBlock;
import warstuff.block.FieldTransmitterBlockEntity;
import warstuff.block.GearRackBlock;
import warstuff.block.GearRackBlockEntity;
import warstuff.block.HazardBarrelBlock;
import warstuff.block.HazardBarrelBlockEntity;
import warstuff.block.ServerRackBlock;
import warstuff.block.SquadBeaconBlock;
import warstuff.block.SquadBeaconBlockEntity;
import warstuff.block.WallReconMapBlock;
import warstuff.block.WallReconMapBlockEntity;
import warstuff.coop.SquadRadioState;
import warstuff.item.wMedKit;
import warstuff.item.KeycardItem.Tier;
import warstuff.block.wSupplyCrateBlock;
import warstuff.block.wSupplyCrateBlock.Style;
import warstuff.airdrop.AirdropLoot;
import warstuff.airdrop.RuinsLoot;
import warstuff.worldgen.CampsiteGround;
import warstuff.worldgen.FieldMedicalPostFeature;
import warstuff.worldgen.SupplyPostFeature;
import warstuff.worldgen.HelicopterWreckFeature;
import warstuff.worldgen.CheckpointFeature;
import warstuff.worldgen.MilitaryBaseFeature;
import warstuff.worldgen.RadioTowerFeature;
import warstuff.worldgen.UndergroundComplexFeature;
import warstuff.advancement.WEventTrigger;
import warstuff.armor.WArmorSets;
import warstuff.block.CampDeployer;
import warstuff.block.CampHatchBlock;
import warstuff.block.CampStructures;
import warstuff.block.CampType;
import warstuff.block.FlashlightLightBlock;
import warstuff.item.FlashlightItem;
import warstuff.item.FieldRadioItem;
import warstuff.item.BinocularsItem;
import warstuff.block.wMineBlock;
import warstuff.registry.WBlocks;
import warstuff.registry.WCreativeTab;
import warstuff.registry.WEffects;
import warstuff.registry.WFeatures;
import warstuff.registry.WItems;
import warstuff.registry.WEntities;
import warstuff.registry.WTriggers;
import warstuff.worldgen.BunkerLocator;

/**
 * Приёмочная сверка мода против 1.7.10 — в живом сервере, без игрока и без ручных команд.
 *
 * <p>Включается только с {@code -Dwarstuff.audit=true} (Gradle: {@code ./gradlew runServer -PwarstuffAudit})
 * и сама останавливает сервер. Мир при этом переиспользуется между прогонами, поэтому каждый
 * тест сначала очищает свою область, а тестовые чанки принудительно загружены; сами тесты
 * запускаются на пятом тике — до первого тика сущности в мире ещё не живут.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class AuditHook {
    private static final int START_TICK = 5;
    private static final int SMOKE_TICKS = 80;
    private static final int TEST_Y = 150;
    private static final List<String> ADVANCEMENT_IDS = List.of(
            "convoy_read", "convoy_found", "convoy_tags",
            "complex_power", "complex_terminal", "complex_safe",
            "hazard_detect", "hazard_suited", "hazard_antidote",
            "field_base_hq", "field_base_rack", "field_base_map",
            "coop_signal", "coop_beacon", "coop_medic",
            "root", "armor_first", "armor_forest", "armor_desert", "armor_snow", "armor_all", "gas_mask",
            "knife_first", "knives_all", "knife_kill", "knife_throw", "knife_throw_kill",
            "medkit_any", "medkit_big", "medkit_bandage", "mre", "canteen",
            "camp_first", "camp_big", "camp_fold", "camp_loot", "bunker_found", "bunker_loot",
            "abandoned_camp",
            "explosive_first", "molotov", "smoke", "flashbang", "pyrotechnician", "explosives_all",
            "survived_blast", "mine_placed", "mine_defused", "mine_triggered",
            "signal_flare", "airdrop",
            "fortify", "camouflage", "light", "engineer", "carbon",
            "recon_read", "recon_archive", "recon_map", "recon_intercept", "recon_first", "recon_all");
    private static final List<String> ADVANCEMENT_EVENTS = List.of(
            "convoy_read", "convoy_found", "convoy_tag:driver", "convoy_tag:commander",
            "convoy_tag:signal", "convoy_tag:scout",
            "complex_power", "complex_terminal", "complex_safe",
            "hazard_detect", "hazard_suited", "hazard_antidote",
            "field_base_hq", "field_base_rack", "field_base_map",
            "coop_signal", "coop_beacon", "coop_medic",
            "recon_read", "recon_read:worder", "recon_read:wsignallog", "recon_read:wpatrolroute",
            "recon_read:wflightlog", "recon_read:wclassified", "recon_assembled", "recon_intercept",
            "recon_visit", "recon_visit:camp", "recon_visit:bunker", "recon_visit:medical",
            "recon_visit:supply", "recon_visit:wreck", "recon_visit:checkpoint", "recon_visit:base",
            "recon_visit:tower", "recon_visit:complex",
            "camp_built", "camp_built:big_tent", "camp_folded", "camp_looted",
            "bunker_found", "bunker_looted",
            "medkit_used", "medkit_used:wbigmedkit", "medkit_used:wemergencybandage",
            "ate_mre", "drank_canteen",
            "explosive", "explosive:bomb", "explosive:dynamite", "explosive:grenade",
            "molotov", "smoke_grenade", "flashbang", "survived_blast",
            "mine_defused", "mine_triggered", "knife_kill", "knife_thrown", "knife_thrown_kill",
            "signal_flare", "airdrop_opened", "ruins_looted", "light_toggled");
    private static final List<String> FIRED_EVENTS = List.of(
            "convoy_read", "convoy_found", "convoy_tag:driver", "convoy_tag:commander",
            "convoy_tag:signal", "convoy_tag:scout",
            "complex_power", "complex_terminal", "complex_safe",
            "hazard_detect", "hazard_suited", "hazard_antidote",
            "field_base_hq", "field_base_rack", "field_base_map",
            "coop_signal", "coop_beacon", "coop_medic",
            "recon_read", "recon_read:worder", "recon_assembled",
            "camp_built", "camp_built:small_tent", "camp_built:big_tent",
            "camp_folded", "camp_looted", "bunker_found", "bunker_looted",
            "medkit_used", "medkit_used:wsmallmedkit", "medkit_used:wbigmedkit",
            "medkit_used:wemergencybandage", "ate_mre", "drank_canteen",
            "explosive", "explosive:bomb", "explosive:dynamite", "explosive:grenade",
            "molotov", "smoke_grenade", "flashbang", "survived_blast",
            "mine_defused", "mine_triggered", "knife_kill", "knife_thrown", "knife_thrown_kill",
            "signal_flare", "airdrop_opened", "ruins_looted", "light_toggled");

    private static ServerLevel level;
    private static BlockPos grenadeCrater;
    private static int ticks;
    /** 0 — тесты ещё не запускались, 1 — ждём взрывов, 2 — отчёт выдан. */
    private static int phase;

    private AuditHook() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!Boolean.getBoolean("warstuff.audit")) {
            return;
        }

        MinecraftServer server = event.getServer();
        level = server.overworld();

        BuiltInRegistries.BLOCK.keySet().stream()
                .filter(id -> id.getNamespace().equals(WarStuff.MOD_ID))
                .map(ResourceLocation::getPath)
                .sorted()
                .forEach(path -> System.out.println("WARSTUFF-AUDIT block " + path));

        BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> id.getNamespace().equals(WarStuff.MOD_ID))
                .map(ResourceLocation::getPath)
                .sorted()
                .forEach(path -> System.out.println("WARSTUFF-AUDIT item " + path));

        long recipes = server.getRecipeManager().getRecipeIds()
                .filter(id -> id.getNamespace().equals(WarStuff.MOD_ID))
                .count();
        System.out.println("WARSTUFF-AUDIT recipes " + recipes);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!Boolean.getBoolean("warstuff.audit")) {
            return;
        }

        ticks++;

        if (phase == 0 && ticks == START_TICK) {
            phase = 1;
            runWorldTests();
            System.out.println("WARSTUFF-AUDIT done");
            event.getServer().halt(false);
        }
    }

    private static void runWorldTests() {
        checkCamps();
        checkCampWorldgen();

        checkLight();
        checkMedkit();
        checkCanteen();
        checkArmor();
        checkArmorSets();
        checkGasMask();
        checkMines();
        checkThrownKnives();
        checkAirdrop();
        checkAbandonedCamp();
        checkFieldMedicalPost();
        checkSupplyPost();
        checkHelicopterWreck();
        checkCheckpoint();
        checkMilitaryBase();
        checkRadioTower();
        checkUndergroundComplex();
        checkFlashlight();
        checkBinoculars();
        checkNightVision();
        smokeReconNotes();
        checkReconIntel();
        checkAssembly();
        checkCaseStyles();
        checkBackpacks();
        checkFortificationShapes();
        prepareExplosions();
        checkMolotov();
        checkSmokeGrenade();
        checkTooltips();
        checkGrenadeTiers();
        checkDeploySounds();
        checkFlashbang();
        checkBlockDamageSwitch();
        checkConvoy();
        checkFieldBase();
        checkCoopRecon();
        checkAdvancements();
    }

    /**
     * Достижения: проверяем загруженное дерево (состав, родители, иконки, триггеры,
     * известные события) и что игровые хуки реально дослали все события до триггеров.
     * Заодно добиваем события, которые не покрыты прежними проверками: MRE, бомба,
     * динамит, нож и "пережить свой взрыв".
     */
    private static void checkAdvancements() {
        FakePlayer player = fakePlayer();
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        // MRE.
        WItems.MRE.get().finishUsingItem(new ItemStack(WItems.MRE.get()), level, player);

        // Бомба: подрываем рядом с игроком, заодно проверяем "пережить свой взрыв".
        BlockPos bombPad = platform(nearSpawn(-60, 40));
        player.setPos(bombPad.getX() + 2.0, TEST_Y + 1, bombPad.getZ() + 0.5);
        player.setHealth(20.0F);
        EntityBomb bomb = new EntityBomb(level, player, new ThrowStats(1.5F, 50, 0.0F, 0.0));
        bomb.setPos(bombPad.getX() + 0.5, TEST_Y + 1, bombPad.getZ() + 0.5);
        level.addFreshEntity(bomb);
        for (int i = 0; i < 55; i++) {
            if (!bomb.isRemoved()) {
                bomb.tick();
            }
        }
        boolean survived = player.isAlive() && WTriggers.fired("survived_blast") > 0;

        // Динамит: площадка в стороне, игрок далеко.
        player.setPos(level.getSharedSpawnPos().getX() + 0.5, TEST_Y, level.getSharedSpawnPos().getZ() + 0.5);
        BlockPos dynPad = platform(nearSpawn(-60, 30));
        EntityDynamite dynamite = new EntityDynamite(level, player, new ThrowStats(2.5F, 50, 0.0F, 0.0));
        dynamite.setPos(dynPad.getX() + 0.5, TEST_Y + 1, dynPad.getZ() + 0.5);
        level.addFreshEntity(dynamite);
        for (int i = 0; i < 55; i++) {
            if (!dynamite.isRemoved()) {
                dynamite.tick();
            }
        }

        // Нож: убиваем зомби ударом игрока с ножом в руке.
        BlockPos mobPos = nearSpawn(-70, 50);
        forceChunks(mobPos.offset(-2, 0, -2), mobPos.offset(2, 0, 2));
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie != null) {
            zombie.setPos(mobPos.getX() + 0.5, TEST_Y, mobPos.getZ() + 0.5);
            level.addFreshEntity(zombie);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WItems.KNIFE.get()));
            zombie.hurt(level.damageSources().playerAttack(player), 1000.0F);
            zombie.discard();
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setPos(level.getSharedSpawnPos().getX() + 0.5, TEST_Y, level.getSharedSpawnPos().getZ() + 0.5);

        // ---- загруженное дерево достижений ----
        Collection<AdvancementHolder> all = level.getServer().getAdvancements().getAllAdvancements();
        Map<ResourceLocation, AdvancementHolder> byId = new HashMap<>();
        List<AdvancementHolder> ours = new ArrayList<>();
        for (AdvancementHolder holder : all) {
            byId.put(holder.id(), holder);
            if (holder.id().getNamespace().equals(WarStuff.MOD_ID)
                    && !holder.id().getPath().startsWith("recipes/")) {
                ours.add(holder);
            }
        }
        boolean countOk = ours.size() == ADVANCEMENT_IDS.size();
        boolean idsOk = true;
        boolean parentsOk = true;
        boolean iconsOk = true;
        boolean triggersOk = true;
        Set<String> dataEvents = new HashSet<>();
        for (AdvancementHolder holder : ours) {
            String path = holder.id().getPath();
            if (!ADVANCEMENT_IDS.contains(path)) {
                idsOk = false;
            }
            Advancement advancement = holder.value();
            if (advancement.parent().isPresent()) {
                AdvancementHolder parent = byId.get(advancement.parent().get());
                if (parent == null || !parent.id().getNamespace().equals(WarStuff.MOD_ID)
                        || !ADVANCEMENT_IDS.contains(parent.id().getPath())) {
                    parentsOk = false;
                }
            } else if (!path.equals("root")) {
                parentsOk = false;
            }
            Optional<DisplayInfo> display = advancement.display();
            if (display.isEmpty() || display.get().getIcon().isEmpty()) {
                iconsOk = false;
            } else if (path.equals("root") && display.get().getBackground().isEmpty()) {
                iconsOk = false;
            }
            for (Criterion<?> criterion : advancement.criteria().values()) {
                CriterionTrigger<?> trigger = criterion.trigger();
                if (trigger instanceof WEventTrigger) {
                    WEventTrigger.TriggerInstance instance =
                            (WEventTrigger.TriggerInstance) criterion.triggerInstance();
                    dataEvents.add(instance.event() + instance.detail().map(d -> ":" + d).orElse(""));
                } else if (!(trigger instanceof InventoryChangeTrigger)
                        && !(trigger instanceof ItemUsedOnLocationTrigger)) {
                    triggersOk = false;
                }
            }
        }
        boolean dataEventsOk = dataEvents.equals(new HashSet<>(ADVANCEMENT_EVENTS));
        List<String> missing = new ArrayList<>();
        for (String key : FIRED_EVENTS) {
            if (WTriggers.fired(key) <= 0) {
                missing.add(key);
            }
        }
        boolean eventsOk = missing.isEmpty();
        boolean advOk = countOk && idsOk && parentsOk && iconsOk && triggersOk && dataEventsOk;
        System.out.println("WARSTUFF-AUDIT smoke advancements " + advOk
                + " (count=" + ours.size() + ", ids=" + idsOk + ", parents=" + parentsOk
                + ", icons=" + iconsOk + ", triggers=" + triggersOk + ", events=" + dataEventsOk + ")");
        System.out.println("WARSTUFF-AUDIT smoke achievement_events " + (eventsOk && survived)
                + " (fired=" + (FIRED_EVENTS.size() - missing.size()) + "/" + FIRED_EVENTS.size()
                + ", survived=" + survived + ", missing=" + missing + ")");
    }

    /**
     * Бонусы комплектов брони (2.10): полный лесной комплект даёт +10% скорости и
     * маскировку (множитель видимости 0.6 для мобов), пустынный - не загорается и ускоряет
     * на песке, снежный - не замерзает и ускоряет на снегу; неполный комплект ничего не даёт.
     */
    private static void checkArmorSets() {
        FakePlayer player = fakePlayer();
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.clearFire();
        player.setTicksFrozen(0);
        player.removeAllEffects();
        player.setPos(level.getSharedSpawnPos().getX() + 0.5, TEST_Y, level.getSharedSpawnPos().getZ() + 0.5);

        // Без брони бонуса нет.
        equipArmor(player, null);
        WArmorSets.apply(player);
        double emptySpeed = speedModifier(player);

        // Лесной комплект: скорость +10%, маскировка от мобов.
        equipArmor(player, "forest");
        WArmorSets.apply(player);
        double forestSpeed = speedModifier(player);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        LivingEvent.LivingVisibilityEvent mobLook = new LivingEvent.LivingVisibilityEvent(player, zombie, 1.0);
        NeoForge.EVENT_BUS.post(mobLook);
        LivingEvent.LivingVisibilityEvent playerLook =
                new LivingEvent.LivingVisibilityEvent(player, fakePlayer(), 1.0);
        NeoForge.EVENT_BUS.post(playerLook);
        boolean fullSet = WArmorSets.wornBy(player) == WArmorSets.SetType.FOREST;
        boolean forestCamo = Math.abs(mobLook.getVisibilityModifier() - 0.6) < 1.0E-6
                && Math.abs(playerLook.getVisibilityModifier() - 1.0) < 1.0E-6;

        // Неполный комплект (сняли ботинки) - бонус пропадает, модификатор снимается.
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        WArmorSets.apply(player);
        double partialSpeed = speedModifier(player);

        // Пустынный комплект: не горит, +10% на песке, без песка скорости нет.
        equipArmor(player, "desert");
        BlockPos under = player.blockPosition().below();
        BlockState old = level.getBlockState(under);
        level.setBlock(under, Blocks.SAND.defaultBlockState(), Block.UPDATE_ALL); // sandbox
        player.setRemainingFireTicks(100);
        player.addEffect(new MobEffectInstance(WEffects.BURNING, 200, 0));
        WArmorSets.apply(player);
        double desertSpeed = speedModifier(player);
        boolean desertFire = player.getRemainingFireTicks() == 0 && !player.hasEffect(WEffects.BURNING);
        level.setBlock(under, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        WArmorSets.apply(player);
        double desertStoneSpeed = speedModifier(player);

        // Снежный комплект: не замерзает, +10% на снегу.
        equipArmor(player, "snow");
        level.setBlock(under, Blocks.SNOW_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        player.setTicksFrozen(150);
        WArmorSets.apply(player);
        double snowSpeed = speedModifier(player);
        boolean snowFreeze = player.getTicksFrozen() == 0;

        // Возвращаем площадку и игрока в исходное состояние.
        level.setBlock(under, old, Block.UPDATE_ALL);
        equipArmor(player, null);
        WArmorSets.apply(player);
        player.clearFire();
        player.setTicksFrozen(0);
        player.removeAllEffects();
        if (zombie != null) {
            zombie.discard();
        }

        boolean speedOk = Math.abs(emptySpeed) < 1.0E-6 && Math.abs(forestSpeed - 0.10) < 1.0E-6
                && Math.abs(partialSpeed) < 1.0E-6 && Math.abs(desertSpeed - 0.10) < 1.0E-6
                && Math.abs(desertStoneSpeed) < 1.0E-6 && Math.abs(snowSpeed - 0.10) < 1.0E-6;
        boolean tooltips = hasAll(tooltipKeys(new ItemStack(WItems.WF_HELMET.get())), "tooltip.warstuff.set_forest")
                && hasAll(tooltipKeys(new ItemStack(WItems.WD_BODY.get())), "tooltip.warstuff.set_desert")
                && hasAll(tooltipKeys(new ItemStack(WItems.WS_BOOTS.get())), "tooltip.warstuff.set_snow");
        boolean ok = fullSet && forestCamo && speedOk && desertFire && snowFreeze && tooltips;
        System.out.println("WARSTUFF-AUDIT smoke armor_sets " + ok
                + " (fullSet=" + fullSet + ", camo=" + forestCamo + ", speed=" + speedOk
                + ", desertFire=" + desertFire + ", snowFreeze=" + snowFreeze
                + ", tooltips=" + tooltips + ")");
    }

    /** Надеть комплект ("forest"/"desert"/"snow") или снять броню (null). */
    private static void equipArmor(Player player, String set) {
        ItemStack head = ItemStack.EMPTY;
        ItemStack chest = ItemStack.EMPTY;
        ItemStack legs = ItemStack.EMPTY;
        ItemStack feet = ItemStack.EMPTY;
        if ("forest".equals(set)) {
            head = new ItemStack(WItems.WF_HELMET.get());
            chest = new ItemStack(WItems.WF_BODY.get());
            legs = new ItemStack(WItems.WF_LEGS.get());
            feet = new ItemStack(WItems.WF_BOOTS.get());
        } else if ("desert".equals(set)) {
            head = new ItemStack(WItems.WD_HELMET.get());
            chest = new ItemStack(WItems.WD_BODY.get());
            legs = new ItemStack(WItems.WD_LEGS.get());
            feet = new ItemStack(WItems.WD_BOOTS.get());
        } else if ("snow".equals(set)) {
            head = new ItemStack(WItems.WS_HELMET.get());
            chest = new ItemStack(WItems.WS_BODY.get());
            legs = new ItemStack(WItems.WS_LEGS.get());
            feet = new ItemStack(WItems.WS_BOOTS.get());
        }
        player.setItemSlot(EquipmentSlot.HEAD, head);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setItemSlot(EquipmentSlot.FEET, feet);
    }

    private static double speedModifier(Player player) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return -1.0;
        }
        var modifier = speed.getModifier(WArmorSets.SPEED_MODIFIER_ID);
        return modifier == null ? 0.0 : modifier.amount();
    }

    /**
     * Противогаз (2.11): шлем на 2 брони, ломает комплект брони, защищает от дыма
     * (нет слепоты и «В дыму») и ослабляет флешбанг (нет слепоты, тошнота и оглушение
     * втрое короче; экранная засветка слабее - её проверяет клиент).
     */
    private static void checkGasMask() {
        ItemStack maskStack = new ItemStack(WItems.GAS_MASK.get());
        boolean itemOk = maskStack.getItem() instanceof ArmorItem armor && armor.getDefense() == 2
                && maskStack.getMaxDamage() == ArmorItem.Type.HELMET.getDurability(10);
        boolean tooltipOk = hasAll(tooltipKeys(maskStack),
                wGasMaskItem.SMOKE_KEY, wGasMaskItem.FLASH_KEY, wGasMaskItem.SLOT_KEY);

        // Противогаз ломает комплект брони: лесной шлем заменён, бонус скорости снят.
        FakePlayer player = fakePlayer();
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(WItems.GAS_MASK.get()));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(WItems.WF_BODY.get()));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(WItems.WF_LEGS.get()));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(WItems.WF_BOOTS.get()));
        WArmorSets.apply(player);
        boolean breaksSet = WArmorSets.wornBy(player) == WArmorSets.SetType.NONE
                && Math.abs(speedModifier(player)) < 1.0E-6 && wGasMaskItem.isWornBy(player);
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);

        // Дым: свидетель в противогазе не получает слепоту и «В дыму», обычный - получает.
        level.getEntitiesOfClass(EntitySmokeGrenade.class, wideArea()).forEach(Entity::discard);
        BlockPos smokePos = platform(nearSpawn(6, 4));
        EntitySmokeGrenade smoke = new EntitySmokeGrenade(level, fakePlayer(),
                ((wThrowable) WItems.SMOKE_GRENADE.get()).stats());
        smoke.setPos(smokePos.getX() + 0.5, smokePos.getY() + 1.0, smokePos.getZ() + 0.5);
        level.addFreshEntity(smoke);
        ArmorStand masked = new ArmorStand(EntityType.ARMOR_STAND, level);
        masked.setPos(smokePos.getX() + 1.5, smokePos.getY() + 1.0, smokePos.getZ() + 0.5);
        masked.setItemSlot(EquipmentSlot.HEAD, new ItemStack(WItems.GAS_MASK.get()));
        level.addFreshEntity(masked);
        ArmorStand exposed = new ArmorStand(EntityType.ARMOR_STAND, level);
        exposed.setPos(smokePos.getX() + 2.5, smokePos.getY() + 1.0, smokePos.getZ() + 0.5);
        level.addFreshEntity(exposed);
        for (int i = 0; i < 60; i++) {
            smoke.tick();
        }
        for (int i = 0; i < 20; i++) {
            smoke.tick();
        }
        boolean smokeOk = !masked.hasEffect(MobEffects.BLINDNESS) && !masked.hasEffect(WEffects.SMOKED)
                && exposed.hasEffect(MobEffects.BLINDNESS) && exposed.hasEffect(WEffects.SMOKED);
        smoke.discard();
        masked.discard();
        exposed.discard();

        // Флешбанг: в противогазе нет слепоты, тошнота и оглушение заметно короче.
        level.getEntitiesOfClass(EntityFlashbang.class, wideArea()).forEach(Entity::discard);
        BlockPos flashPos = platform(nearSpawn(6, -4));
        EntityFlashbang flash = new EntityFlashbang(level, fakePlayer(),
                ((wThrowable) WItems.FLASHBANG.get()).stats());
        flash.setPos(flashPos.getX() + 0.5, flashPos.getY() + 1.0, flashPos.getZ() + 0.5);
        flash.setDeltaMovement(0.0, 0.0, 0.0);
        level.addFreshEntity(flash);
        ArmorStand maskedFlash = new ArmorStand(EntityType.ARMOR_STAND, level);
        maskedFlash.setPos(flashPos.getX() + 2.0, flashPos.getY() + 1.0, flashPos.getZ() + 0.5);
        maskedFlash.setItemSlot(EquipmentSlot.HEAD, new ItemStack(WItems.GAS_MASK.get()));
        level.addFreshEntity(maskedFlash);
        ArmorStand normalFlash = new ArmorStand(EntityType.ARMOR_STAND, level);
        normalFlash.setPos(flashPos.getX() + 2.0, flashPos.getY() + 1.0, flashPos.getZ() + 1.5);
        level.addFreshEntity(normalFlash);
        for (int i = 0; i < 60; i++) {
            if (!flash.isRemoved()) {
                flash.tick();
            }
        }
        var maskedNausea = maskedFlash.getEffect(MobEffects.CONFUSION);
        var maskedStun = maskedFlash.getEffect(WEffects.FLASHED);
        var normalNausea = normalFlash.getEffect(MobEffects.CONFUSION);
        boolean flashOk = !maskedFlash.hasEffect(MobEffects.BLINDNESS)
                && normalFlash.hasEffect(MobEffects.BLINDNESS)
                && maskedNausea != null && maskedStun != null && normalNausea != null
                && maskedNausea.getDuration() * 2 < normalNausea.getDuration()
                && maskedStun.getDuration() < 80;
        maskedFlash.discard();
        normalFlash.discard();
        flash.discard();

        boolean ok = itemOk && tooltipOk && breaksSet && smokeOk && flashOk;
        System.out.println("WARSTUFF-AUDIT smoke gas_mask " + ok
                + " (item=" + itemOk + ", tooltip=" + tooltipOk + ", breaksSet=" + breaksSet
                + ", smoke=" + smokeOk + ", flash=" + flashOk + ")");
    }

    /**
     * Мина (2.12): ставится невзведённой, взводится по тику, взрывается от наступившего
     * игрока (событие mine_triggered), обезвреживается ножом (mine_defused, предмет
     * возвращается), без ножа не снимается, от чужого взрыва работает цепная реакция, а
     * при разрушении блоком выпадает сама мина.
     */
    private static void checkMines() {
        FakePlayer player = fakePlayer();
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        // Взвод: поставленная мина невзведена, через тик взводится.
        BlockPos armPos = platform(nearSpawn(-72, 10)).above();
        level.setBlock(armPos, WBlocks.WMINE.get().defaultBlockState(), Block.UPDATE_ALL);
        boolean unarmedAtStart = !level.getBlockState(armPos).getValue(wMineBlock.ARMED);
        BlockState unarmedState = level.getBlockState(armPos);
        ((wMineBlock) WBlocks.WMINE.get()).tick(unarmedState, level, armPos, level.random);
        boolean armedAfterTick = level.getBlockState(armPos).getValue(wMineBlock.ARMED);

        // Обезвреживание: палкой не снимается, ножом - снимается и возвращает мину.
        ItemStack knife = new ItemStack(WItems.KNIFE.get());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(armPos), Direction.UP, armPos, false);
        level.getBlockState(armPos).useItemOn(new ItemStack(Items.STICK), level, player,
                InteractionHand.MAIN_HAND, hit);
        boolean stickNoDefuse = level.getBlockState(armPos).is(WBlocks.WMINE.get());
        level.getBlockState(armPos).useItemOn(knife, level, player, InteractionHand.MAIN_HAND, hit);
        boolean defused = level.getBlockState(armPos).isAir();
        boolean gotMine = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(WItems.WMINE.get())) {
                gotMine = true;
            }
        }
        boolean defuseEvent = WTriggers.fired("mine_defused") > 0;

        // Выпадение при разрушении блоком.
        BlockPos dropPos = nearSpawn(-72, 14).above();
        level.setBlock(dropPos, WBlocks.WMINE.get().defaultBlockState(), Block.UPDATE_ALL);
        boolean drops = Block.getDrops(level.getBlockState(dropPos), level, dropPos, null).stream()
                .anyMatch(stack -> stack.is(WItems.WMINE.get()));

        // Подрыв игроком: мина взведена, игрок далеко; после trigger мина исчезла, кратер на месте.
        BlockPos boomPos = platform(nearSpawn(-78, 10)).above();
        level.setBlock(boomPos, WBlocks.WMINE.get().defaultBlockState()
                .setValue(wMineBlock.ARMED, true), Block.UPDATE_ALL);
        BlockState boomState = level.getBlockState(boomPos);
        ((wMineBlock) WBlocks.WMINE.get()).trigger(level, boomPos, boomState, player);
        boolean boomGone = level.getBlockState(boomPos).isAir();
        boolean boomCrater = !level.getBlockState(boomPos.below()).is(Blocks.STONE);
        boolean triggerEvent = WTriggers.fired("mine_triggered") > 0;

        // Цепная реакция: вторая мина в радиусе взрыва тоже срабатывает.
        BlockPos chainA = platform(nearSpawn(-84, 10)).above();
        BlockPos chainB = chainA.offset(2, 0, 0);
        level.setBlock(chainA, WBlocks.WMINE.get().defaultBlockState()
                .setValue(wMineBlock.ARMED, true), Block.UPDATE_ALL);
        level.setBlock(chainB, WBlocks.WMINE.get().defaultBlockState()
                .setValue(wMineBlock.ARMED, true), Block.UPDATE_ALL);
        ((wMineBlock) WBlocks.WMINE.get()).trigger(level, chainA, level.getBlockState(chainA), null);
        boolean chainAOk = level.getBlockState(chainA).isAir(); boolean chainBOk = level.getBlockState(chainB).isAir(); boolean chainOk = chainAOk && chainBOk;

        // Убираем за собой невзведённую мину с площадки выпадения.
        if (level.getBlockState(dropPos).is(WBlocks.WMINE.get())) {
            level.removeBlock(dropPos, false);
        }

        boolean tooltips = hasAll(tooltipKeys(new ItemStack(WItems.WMINE.get())),
                "tooltip.warstuff.blast_radius", wMineItem.ARM_KEY, wMineItem.CHAIN_KEY, wMineItem.DEFUSE_KEY);
        boolean ok = unarmedAtStart && armedAfterTick && stickNoDefuse && defused && gotMine && defuseEvent
                && drops && boomGone && boomCrater && triggerEvent && chainOk && tooltips;
        System.out.println("WARSTUFF-AUDIT smoke mine " + ok
                + " (arm=" + (unarmedAtStart && armedAfterTick)
                + ", defuse=" + (stickNoDefuse && defused && gotMine)
                + ", drops=" + drops + ", boom=" + (boomGone && boomCrater && triggerEvent)
                + ", chain=" + chainOk + ", tooltips=" + tooltips + ")");
    }

    /**
     * Метательные ножи (2.13): ПКМ бросает нож (стак уменьшается, снаряд летит, событие
     * knife_thrown), брошенный нож ранит и убивает моба (knife_thrown_kill) и оставляет
     * предмет-нож, который подбирается в инвентарь; при попадании в блок нож остаётся
     * в нём до разрушения или истечения таймера. Проверяются тултипы и урон броска у всех трёх ножей.
     */
    private static void checkThrownKnives() {
        level.getEntitiesOfClass(EntityThrownKnife.class, wideArea()).forEach(Entity::discard);
        level.getEntitiesOfClass(ItemEntity.class, wideArea()).forEach(item -> {
            if (item.getItem().is(WItems.KNIFE.get()) || item.getItem().is(WItems.KNIFE2.get())
                    || item.getItem().is(WItems.KNIFE3.get())) {
                item.discard();
            }
        });

        boolean tooltips = hasAll(tooltipKeys(new ItemStack(WItems.KNIFE.get())),
                wKnifeItem.THROW_DAMAGE_KEY, wKnifeItem.THROW_HINT_KEY);
        boolean damageValues = Math.abs(((wKnifeItem) WItems.KNIFE.get()).throwDamage() - 6.0F) < 1.0E-6
                && Math.abs(((wKnifeItem) WItems.KNIFE2.get()).throwDamage() - 7.0F) < 1.0E-6
                && Math.abs(((wKnifeItem) WItems.KNIFE3.get()).throwDamage() - 8.0F) < 1.0E-6;

        // Бросок через ПКМ: стак уменьшается, снаряд появляется, событие knife_thrown сработало.
        FakePlayer player = fakePlayer();
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WItems.KNIFE.get(), 2));
        player.setPos(level.getSharedSpawnPos().getX() + 0.5, TEST_Y, level.getSharedSpawnPos().getZ() + 0.5);
        ((wKnifeItem) WItems.KNIFE.get()).use(level, player, InteractionHand.MAIN_HAND);
        boolean winding = player.isUsingItem() && level.getEntitiesOfClass(EntityThrownKnife.class, wideArea()).isEmpty();
        player.releaseUsingItem();
        boolean thrown = winding && WTriggers.fired("knife_thrown") > 0;
        boolean shrunk = player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1;
        int spawned = level.getEntitiesOfClass(EntityThrownKnife.class, wideArea()).size();
        level.getEntitiesOfClass(EntityThrownKnife.class, wideArea()).forEach(Entity::discard);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        // Попадание в моба: зомби с 4 HP, нож 3-го уровня (8 урона) убивает, нож падает и подбирается.
        BlockPos mobPad = platform(nearSpawn(2, 2));
        boolean killed = false;
        boolean dropped = false;
        boolean pickup = false;
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie != null) {
            zombie.setPos(mobPad.getX() + 2.5, TEST_Y + 1, mobPad.getZ() + 0.5);
            zombie.setHealth(4.0F);
            level.addFreshEntity(zombie);
            EntityThrownKnife knife = new EntityThrownKnife(level, player,
                    new ItemStack(WItems.KNIFE3.get()), ((wKnifeItem) WItems.KNIFE3.get()).throwDamage());
            knife.setPos(mobPad.getX() + 0.5, TEST_Y + 2.0, mobPad.getZ() + 0.5);
            knife.setDeltaMovement(0.6, 0.0, 0.0);
            level.addFreshEntity(knife);
            for (int i = 0; i < 20 && !knife.isRemoved(); i++) {
                knife.tick();
            }
            killed = zombie.isDeadOrDying() && WTriggers.fired("knife_thrown_kill") > 0;
            AABB dropArea = new AABB(zombie.getX() - 3, zombie.getY() - 3, zombie.getZ() - 3,
                    zombie.getX() + 3, zombie.getY() + 3, zombie.getZ() + 3);
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, dropArea)) {
                if (item.getItem().is(WItems.KNIFE3.get())) {
                    dropped = true;
                    item.setPickUpDelay(0);
                    player.getInventory().clearContent();
                    item.playerTouch(player);
                    pickup = item.isRemoved() && player.getInventory().contains(new ItemStack(WItems.KNIFE3.get()));
                }
            }
            zombie.discard();
        }
        player.getInventory().clearContent();

        // Попадание в блок, сохранение и возвращение ровно одного ножа.
        BlockPos wallPad = platform(nearSpawn(2, 8));
        EntityThrownKnife intoBlock = new EntityThrownKnife(level, player,
                new ItemStack(WItems.KNIFE.get()), 6.0F);
        intoBlock.setPos(wallPad.getX() + 0.5, TEST_Y + 2.0, wallPad.getZ() + 0.5);
        intoBlock.setDeltaMovement(0.0, -0.6, 0.0);
        level.addFreshEntity(intoBlock);
        for (int i = 0; i < 20 && !intoBlock.isRemoved(); i++) {
            intoBlock.tick();
        }
        AABB wallArea = new AABB(wallPad.getX() - 2, wallPad.getY(), wallPad.getZ() - 2,
                wallPad.getX() + 3, wallPad.getY() + 4, wallPad.getZ() + 3);
        boolean embedded = intoBlock.isEmbedded() && !intoBlock.isRemoved();
        var savedKnife = intoBlock.saveWithoutId(new CompoundTag());
        intoBlock.discard();
        var restored = new EntityThrownKnife(WEntities.THROWN_KNIFE.get(), level);
        restored.load(savedKnife);
        embedded &= restored.isEmbedded();
        level.addFreshEntity(restored);
        for (int i = 0; i < 205 && !restored.isRemoved(); i++) restored.tick();
        boolean blockDrop = embedded && restored.isRemoved()
                && level.getEntitiesOfClass(ItemEntity.class, wallArea).stream()
                        .filter(item -> item.getItem().is(WItems.KNIFE.get()))
                        .mapToInt(item -> item.getItem().getCount()).sum() == 1;

        // Убираем выпавшие ножи, чтобы не копились между прогонами аудита.
        level.getEntitiesOfClass(ItemEntity.class, wideArea()).forEach(item -> {
            if (item.getItem().is(WItems.KNIFE.get()) || item.getItem().is(WItems.KNIFE2.get())
                    || item.getItem().is(WItems.KNIFE3.get())) {
                item.discard();
            }
        });

        boolean ok = tooltips && damageValues && thrown && shrunk && spawned == 1
                && killed && dropped && pickup && blockDrop;
        System.out.println("WARSTUFF-AUDIT smoke thrown_knife " + ok
                + " (throw=" + (thrown && shrunk && spawned == 1) + ", damage=" + damageValues
                + ", kill=" + killed + ", drop=" + dropped + ", pickup=" + pickup
                + ", block=" + blockDrop + ", tooltips=" + tooltips + ")");
    }

    /**
     * Ракетница и сброс припасов (3.1): выстрел из ракетницы (событие signal_flare), ракета
     * взлетает, на зените ставит временный свет, в небе появляется тень самолёта, а на
     * высоте 105 блоков - военный ящик с парашютом; ящик садится в блок wsupplycrate с лутом
     * и меткой airdrop, открытие даёт airdrop_opened, свет после ракеты убирается.
     */
    private static void checkAirdrop() {
        level.getEntitiesOfClass(EntitySignalFlare.class, wideArea()).forEach(Entity::discard);
        level.getEntitiesOfClass(EntitySupplyDrop.class, wideArea()).forEach(Entity::discard);
        level.getEntitiesOfClass(EntityPlaneShadow.class, wideArea()).forEach(Entity::discard);

        boolean tooltips = hasAll(tooltipKeys(new ItemStack(WItems.FLARE_GUN.get())),
                wFlareGunItem.INFO_KEY, wFlareGunItem.USE_KEY)
                && hasAll(tooltipKeys(new ItemStack(WItems.WSUPPLYCRATE.get())), "tooltip.warstuff.supply_crate");

        int planeBefore = EntityPlaneShadow.spawnCount();
        int burstsBefore = EntitySignalFlare.burstCount();
        FakePlayer player = fakePlayer();
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WItems.FLARE_GUN.get(), 2));
        player.setPos(level.getSharedSpawnPos().getX() + 0.5, TEST_Y,
                level.getSharedSpawnPos().getZ() + 0.5);
        double launchY = player.getEyeY() + 0.2;
        ((wFlareGunItem) WItems.FLARE_GUN.get()).use(level, player, InteractionHand.MAIN_HAND);
        boolean launched = WTriggers.fired("signal_flare") > 0
                && player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1;
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        // Взлёт и взрыв (3.3): ракета поднимается на 120 блоков, взрывается красным залпом
        // и ещё 70 тиков осыпается угольками. Свет ставится на зените и должен погаснуть.
        double expectedApex = Math.min(level.getMaxBuildHeight() - 12.0,
                launchY + EntitySignalFlare.RISE_HEIGHT);
        boolean sawFlare = false;
        boolean sawLight = false;
        BlockPos lightAt = null;
        double maxFlareY = launchY;
        int flareTicks = 0;
        int burstTick = -1;
        boolean dropTiming = true;
        boolean dropSave = false;
        boolean overhead = false;
        for (int i = 0; i < EntitySignalFlare.RISE_TICKS + EntitySignalFlare.LINGER_TICKS + 25; i++) {
            List<EntitySignalFlare> flares = level.getEntitiesOfClass(EntitySignalFlare.class, wideArea());
            if (flares.isEmpty()) {
                break;
            }
            for (EntitySignalFlare flare : flares) {
                sawFlare = true;
                flare.tick();
                flareTicks++;
                if (flare.isBurst() && burstTick < 0) {
                    burstTick = flareTicks;
                    // В новом мире сохраняем ожидающий сброс, в старом не повторяем уже сделанный.
                    CompoundTag saved = flare.saveWithoutId(new CompoundTag());
                    EntitySignalFlare copy = new EntitySignalFlare(level, player);
                    copy.load(saved);
                    dropSave = copy.saveWithoutId(new CompoundTag()).getBoolean("DropPending");
                    saved.remove("DropPending");
                    copy.load(saved);
                    dropSave &= !copy.saveWithoutId(new CompoundTag()).getBoolean("DropPending");
                }
                int sinceBurst = burstTick < 0 ? -1 : flareTicks - burstTick;
                if (sinceBurst > 0) {
                    for (EntityPlaneShadow shadow : level.getEntitiesOfClass(EntityPlaneShadow.class, wideArea())) {
                        shadow.tick();
                        if (sinceBurst == 58) {
                            overhead = Math.abs(shadow.getX() - flare.getX()) < EntityPlaneShadow.SPEED / 2;
                            dropSave &= !flare.saveWithoutId(new CompoundTag()).getBoolean("DropPending");
                        }
                    }
                }
                int expectedDrops = sinceBurst >= 58 ? 1 : 0;
                dropTiming &= level.getEntitiesOfClass(EntitySupplyDrop.class, wideArea()).size() == expectedDrops;
                maxFlareY = Math.max(maxFlareY, flare.getY());
                BlockPos at = flare.blockPosition();
                if (!sawLight && level.getBlockState(at).is(Blocks.LIGHT)) {
                    sawLight = true;
                    lightAt = at;
                }
            }
        }
        boolean flareHigh = maxFlareY >= expectedApex - 2.0;
        boolean burst = EntitySignalFlare.burstCount() > burstsBefore;
        double burstY = EntitySignalFlare.lastBurstY();
        boolean burstHigh = burst && burstY >= expectedApex - 2.0;
        boolean burstLong = flareTicks >= EntitySignalFlare.RISE_TICKS + EntitySignalFlare.LINGER_TICKS;
        boolean flareGone = level.getEntitiesOfClass(EntitySignalFlare.class, wideArea()).isEmpty();
        boolean lightCleared = lightAt == null || !level.getBlockState(lightAt).is(Blocks.LIGHT);
        boolean plane = EntityPlaneShadow.spawnCount() > planeBefore;
        EntityPlaneShadow planeEntity = null;
        for (EntityPlaneShadow candidate : level.getEntitiesOfClass(EntityPlaneShadow.class, wideArea())) {
            planeEntity = candidate;
        }
        boolean planeHigh = plane && planeEntity != null && planeEntity.getY() >= burstY + 20.0;

        EntitySupplyDrop drop = null;
        for (EntitySupplyDrop candidate : level.getEntitiesOfClass(EntitySupplyDrop.class, wideArea())) {
            drop = candidate;
        }
        boolean dropSpawned = drop != null;
        BlockPos target = drop != null ? drop.targetPos() : null;
        double expectedDropY = target != null
                ? Math.min(level.getMaxBuildHeight() - 8.0, target.getY() + EntitySupplyDrop.DROP_HEIGHT) : 0.0;
        boolean high = dropSpawned && target != null && Math.abs(drop.getY() - expectedDropY) < 0.6;
        boolean firmGround = target != null && level.getBlockState(target.below()).isSolid();
        int landTicks = 0;
        double midY = 0.0;
        if (drop != null) {
            for (int i = 0; i < 600 && !drop.isRemoved(); i++) {
                drop.tick();
                landTicks++;
                if (i == 20) {
                    midY = drop.getY();
                }
            }
        }
        boolean dropLanded = drop != null && drop.isRemoved();
        boolean slowDescent = drop != null && target != null && landTicks >= 180 && landTicks <= 400
                && midY > target.getY() + 40.0;

        boolean cratePlaced = false;
        boolean lootOk = false;
        boolean noFlare = true;
        if (target != null && level.getBlockEntity(target) instanceof wSupplyCrateBlockEntity crate) {
            BlockState crateState = level.getBlockState(target);
            cratePlaced = crateState.is(WBlocks.WSUPPLYCRATE.get())
                    && crateState.getValue(wSupplyCrateBlock.STYLE) == wSupplyCrateBlock.Style.AIRDROP
                    && !crateState.getValue(wSupplyCrateBlock.OPEN);
            int filled = 0;
            for (int i = 0; i < crate.getContainerSize(); i++) {
                ItemStack stack = crate.getItem(i);
                if (!stack.isEmpty()) {
                    filled++;
                    if (stack.is(WItems.FLARE_GUN.get()) || stack.is(WItems.LEGACY_SIGNAL_FLARE.get())) {
                        noFlare = false;
                    }
                }
            }
            lootOk = filled >= 7 && filled <= 8 && AirdropLoot.isAirdrop(crate);
        }
        boolean opened = false;
        if (target != null && cratePlaced) {
            clickBlock(target);
            opened = WTriggers.fired("airdrop_opened") > 0;
            if (level.getBlockEntity(target) instanceof wSupplyCrateBlockEntity crate) {
                crate.clearContent();
            }
            level.removeBlock(target, false);
        }
        // Убираем возможные остатки ящика/предметов/самолёта.
        level.getEntitiesOfClass(EntitySignalFlare.class, wideArea()).forEach(Entity::discard);
        level.getEntitiesOfClass(EntitySupplyDrop.class, wideArea()).forEach(Entity::discard);
        level.getEntitiesOfClass(EntityPlaneShadow.class, wideArea()).forEach(Entity::discard);

        boolean dryLanding = checkAirdropShore();
        boolean redBurst = burstHigh && burstLong;
        boolean ok = tooltips && launched && sawFlare && flareHigh && redBurst && flareGone
                && sawLight && lightCleared && planeHigh && high && firmGround && dropSpawned
                && dropTiming && overhead && dropSave
                && dropLanded && slowDescent && cratePlaced && lootOk && noFlare && opened && dryLanding;
        System.out.println("WARSTUFF-AUDIT smoke airdrop " + ok
                + " (launch=" + launched + ", flareHigh=" + (sawFlare && flareHigh)
                + ", redBurst=" + (burst && redBurst) + ", linger=" + burstLong
                + ", light=" + (sawLight && lightCleared) + ", planeHigh=" + planeHigh
                + ", high=" + (high && firmGround) + ", drop=" + (dropSpawned && dropLanded && cratePlaced)
                + ", dropTiming=" + (dropTiming && overhead) + ", dropSave=" + dropSave
                + ", parachute=" + slowDescent + ", loot=" + lootOk + ", noflare=" + noFlare
                + ", opened=" + opened + ", dryLanding=" + dryLanding + ", tooltips=" + tooltips + ")");
    }

    private static boolean checkAirdropShore() {
        BlockPos pool = nearSpawn(36, 48).atY(level.getMaxBuildHeight() - 24);
        forceChunks(pool.offset(-5, 0, -5), pool.offset(5, 0, 5));
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                BlockPos pos = pool.offset(x, 0, z);
                level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                // От любой случайной цели до сухой полосы не больше одного блока.
                level.setBlock(pos, x % 3 == 0 ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
            }
        }
        boolean selectedDry = true;
        for (int i = 0; i < 24; i++) {
            EntitySupplyDrop drop = EntitySupplyDrop.spawn(level, pool.getX() + .5, pool.getZ() + .5);
            BlockPos target = drop.targetPos();
            selectedDry &= target.getY() == pool.getY() && level.getFluidState(target).isEmpty();
            drop.discard();
        }

        // Ранее сухая площадка может быть залита, пока ящик ещё в воздухе.
        EntitySupplyDrop drop = EntitySupplyDrop.spawn(level, pool.getX() + .5, pool.getZ() + .5);
        BlockPos target = drop.targetPos();
        level.setBlock(target, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        drop.setPos(target.getX() + .5, target.getY(), target.getZ() + .5);
        drop.tick();
        var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(target).inflate(1));
        boolean waterUntouched = drop.isRemoved() && level.getBlockState(target).is(Blocks.WATER)
                && dropped.size() >= 7 && dropped.size() <= 8;
        dropped.forEach(Entity::discard);
        clearBox(pool, -5, 5, -1, 0, -5, 5);
        System.out.println("WARSTUFF-AUDIT airdrop shore selectedDry=" + selectedDry + ", waterUntouched=" + waterUntouched);
        return selectedDry && waterUntouched;
    }

    /** Проверка реального генератора, прохода в палатку, кофра и события ruins_looted. */
    private static void checkAbandonedCamp() {
        ResourceLocation featureId = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "abandoned_camp");
        boolean featureReg = BuiltInRegistries.FEATURE.containsKey(featureId)
                && level.getServer().registryAccess().registry(Registries.CONFIGURED_FEATURE)
                        .map(registry -> registry.containsKey(featureId)).orElse(false)
                && level.getServer().registryAccess().registry(Registries.PLACED_FEATURE)
                        .map(registry -> registry.containsKey(featureId)).orElse(false);

        BlockPos gen = landFixture(120, 10);
        forceChunks(gen.offset(-6, 0, -6), gen.offset(6, 0, 6));
        clearBox(gen, -4, 4, 0, 5, -4, 4);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlock(gen.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        var feature = WFeatures.ABANDONED_CAMP.get();
        var context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(370), gen, NoneFeatureConfiguration.INSTANCE);
        BlockPos chestPos = gen.offset(-3, 0, -2);
        BlockPos flag = gen.offset(-4, 3, 1);
        BlockPos edge = gen.offset(-4, -1, -4);
        level.setBlock(edge, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(edge.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean blocked = !feature.place(context) && level.isEmptyBlock(edge) && level.isEmptyBlock(chestPos);
        level.setBlock(edge.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(edge, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        blocked &= !feature.place(context) && level.getBlockState(edge).is(Blocks.WATER);
        level.setBlock(edge, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (BlockPos obstacle : new BlockPos[]{gen.offset(-3, 2, -2), gen.offset(-1, 1, 0), flag, flag.above()}) {
            level.setBlock(obstacle, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            blocked &= !feature.place(context) && level.isEmptyBlock(edge) && level.getBlockState(obstacle).is(Blocks.STONE)
                    && level.isEmptyBlock(chestPos) && level.getBlockState(chestPos.below()).is(Blocks.GRASS_BLOCK);
            level.removeBlock(obstacle, false);
        }
        BlockPos water = gen.offset(-2, 0, 1);
        level.setBlock(water, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean wet = !feature.place(context) && level.getBlockState(water).is(Blocks.WATER)
                && level.isEmptyBlock(chestPos) && level.getBlockState(chestPos.below()).is(Blocks.GRASS_BLOCK);
        level.setBlock(water, Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(gen.offset(-1, 0, 0), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos branch = gen.offset(-1, 1, 4);
        level.setBlock(branch, Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        blocked &= !feature.place(context) && level.getBlockState(branch).is(Blocks.SPRUCE_LOG)
                && level.isEmptyBlock(chestPos);
        level.setBlock(branch, Blocks.SPRUCE_LEAVES.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos pathEnd = gen.offset(-1, 0, 5);
        BlockPos tree = gen.offset(-2, 0, 5);
        level.setBlock(pathEnd.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(pathEnd.above(), Blocks.SPRUCE_LEAVES.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(tree.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(tree, Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean placed = feature.place(context) && level.getBlockState(edge).is(Blocks.COARSE_DIRT);
        float temperature = level.getBiome(gen).value().getBaseTemperature();
        boolean hot = temperature >= 1.0F;
        boolean cold = temperature <= 0.15F;
        int canvas = countBlock(gen, -4, 4, 0, 2, -4, 4, (
                hot ? WBlocks.WTENTCANVAS_D : cold ? WBlocks.WTENTCANVAS_S : WBlocks.WTENTCANVAS_F).get());
        int roof = countBlock(gen, -4, 4, 0, 2, -4, 4, (
                hot ? WBlocks.WTENTROOF_D : cold ? WBlocks.WTENTROOF_S : WBlocks.WTENTROOF_F).get());
        int barricade = countBlock(gen, -4, 4, 0, 1, -4, 4, (
                hot ? WBlocks.WDBARRICADE : cold ? WBlocks.WSBARRICADE : WBlocks.WFBARRICADE).get());
        int barricadeKc = countBlock(gen, -4, 4, 0, 1, -4, 4, (
                hot ? WBlocks.WDBARRICADEKC : cold ? WBlocks.WSBARRICADEKC : WBlocks.WFBARRICADEKC).get());
        int sandbags = countBlock(gen, -4, 4, 0, 1, -4, 4, (
                hot ? WBlocks.WDSANDBAGS : cold ? WBlocks.WSSANDBAGS : WBlocks.WFSANDBAGS).get());
        int nets = countBlock(gen, -4, 4, 0, 2, -4, 4, (
                hot ? WBlocks.DCAMONET : cold ? WBlocks.SCAMONET : WBlocks.FCAMONET).get());
        int cobwebs = countBlock(gen, -4, 4, 0, 2, -4, 4, Blocks.COBWEB);
        BlockState fire = level.getBlockState(gen.offset(2, 0, 2));
        boolean campfire = fire.is(Blocks.CAMPFIRE) && !fire.getValue(CampfireBlock.LIT);
        boolean aisle = BlockPos.betweenClosedStream(gen.offset(-2, 0, -2), gen.offset(-1, 1, 4))
                .allMatch(level::isEmptyBlock) && level.isEmptyBlock(chestPos.above())
                && level.isEmptyBlock(pathEnd.above())
                && (level.getBlockState(pathEnd.below()).is(Blocks.DIRT_PATH)
                        || level.getBlockState(pathEnd.below()).is(Blocks.PACKED_MUD))
                && level.getBlockState(tree.below()).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(tree).is(Blocks.SPRUCE_LOG);
        boolean flagMast = level.getBlockState(flag).is(Blocks.GREEN_BANNER)
                && level.getBlockState(flag.below()).is(Blocks.SPRUCE_FENCE)
                && level.getBlockState(flag).canSurvive(level, flag)
                && level.getBlockEntity(flag) instanceof BannerBlockEntity banner
                && !banner.getPatterns().layers().isEmpty();
        boolean layout = canvas >= 16 && roof == 27 && barricade >= 2 && barricadeKc == 1
                && sandbags == 3 && nets == 8 && cobwebs == 4 && campfire && flagMast && aisle
                && countBlock(gen, -2, -1, -1, -1, 1, 4, Blocks.DIRT_PATH) == 4
                && level.getBlockState(gen.offset(0, 0, -3)).is(Blocks.CARTOGRAPHY_TABLE);
        boolean chest = caseAt(chestPos, Direction.EAST, Style.CAMP);
        boolean tagged = false;
        int filled = 0;
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chestBe) {
            tagged = RuinsLoot.isRuins(chestBe);
            for (int i = 0; i < chestBe.getContainerSize(); i++) {
                if (!chestBe.getItem(i).isEmpty()) {
                    filled++;
                }
            }
        }
        // RuinsLoot: четыре обязательные стопки, до трёх случайных и одна или две из пула.
        boolean loot = tagged && filled >= 5 && filled <= 9 && chestContents(chestPos).containsKey(WItems.PAPERS.get(Sheet.ORDER).get());
        clickBlock(chestPos);
        boolean opened = WTriggers.fired("ruins_looted") > 0;
        level.removeBlock(chestPos, false);

        boolean foundFlare = false;
        for (int seed = 0; seed < 24; seed++) {
            ChestBlockEntity sample = new ChestBlockEntity(chestPos, Blocks.CHEST.defaultBlockState());
            RuinsLoot.fill(sample, RandomSource.create(seed), seed % 3);
            for (int slot = 0; slot < sample.getContainerSize(); slot++) {
                foundFlare |= sample.getItem(slot).is(WItems.FLARE_GUN.get());
            }
        }
        boolean noFlareRecipe = level.getServer().getRecipeManager().getRecipes().stream().noneMatch(holder -> {
            ItemStack result = holder.value().getResultItem(level.registryAccess());
            return result.is(WItems.FLARE_GUN.get()) || result.is(WItems.LEGACY_SIGNAL_FLARE.get());
        });
        boolean ok = featureReg && blocked && wet && placed && layout && chest && loot && opened && foundFlare && noFlareRecipe;
        System.out.println("WARSTUFF-AUDIT smoke camp_ruins " + ok
                + " (feature=" + featureReg + ", blocked=" + blocked + ", wet=" + wet + ", placed=" + placed
                + ", flag=" + flagMast + ", aisle=" + aisle + ", layout=" + layout + " (canvas=" + canvas
                + ", roof=" + roof + ", barricade=" + barricade + "/" + barricadeKc
                + ", sandbags=" + sandbags + ", nets=" + nets + ", cobwebs=" + cobwebs
                + ", campfire=" + campfire + "), chest=" + chest + ", filled=" + filled + ", loot=" + loot
                + ", opened=" + opened + ", flareLoot=" + foundFlare + ", noFlareRecipe=" + noFlareRecipe + ")");
    }

    /** FakePlayer normally refuses every menu. Keep real server slots and skip only the network window. */
    private static final class ConvoyVisitor extends FakePlayer {
        ConvoyVisitor(String name, BlockPos target) {
            super(AuditHook.level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name));
            setPos(target.getX()+.5, target.getY()+1, target.getZ()+.5);
        }

        @Override
        public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider,
                java.util.function.Consumer<net.minecraft.network.RegistryFriendlyByteBuf> extra) {
            var menu = provider.createMenu(1, getInventory(), this);
            if (menu == null) return java.util.OptionalInt.empty();
            containerMenu = menu;
            return java.util.OptionalInt.of(1);
        }
    }

    private static boolean checkVisits(BlockPos target, warstuff.block.ConvoyCacheEntity box) {
        var a = new ConvoyVisitor("ScoutA", target);
        var b = new ConvoyVisitor("ScoutB", target);
        var c = new ConvoyVisitor("ScoutC", target);
        var hit = new net.minecraft.world.phys.BlockHitResult(target.getCenter(), Direction.UP, target, false);
        var diary = box.route().paper(true);
        a.setItemInHand(InteractionHand.MAIN_HAND, diary);
        diary.use(level, a, InteractionHand.MAIN_HAND);
        var map = new ItemStack(WItems.RECON_MAP.get());
        a.setItemInHand(InteractionHand.OFF_HAND, map);
        warstuff.item.ConvoyLog.transfer(a, map);
        diary.use(level, a, InteractionHand.MAIN_HAND);
        // Hand-off: Player B receives and reads Player A's diary before arriving at the cache.
        b.setItemInHand(InteractionHand.MAIN_HAND, diary.copy());
        var mapB = new ItemStack(WItems.RECON_MAP.get());
        b.setItemInHand(InteractionHand.OFF_HAND, mapB);
        b.getMainHandItem().use(level, b, InteractionHand.MAIN_HAND);
        String key = Long.toString(box.route().wheel().asLong());
        var hints = warstuff.item.ConvoyLog.routes(map);
        var hintsB = warstuff.item.ConvoyLog.routes(mapB);
        boolean ok = hints.size() == 1 && hints.contains(key) && !hints.getCompound(key).contains("Found")
                && hintsB.size() == 1 && hintsB.contains(key) && !hintsB.getCompound(key).contains("Found")
                && ReconIntel.progress(map) == 0;
        ok &= box.getBlockState().useWithoutItem(level, a, hit) == net.minecraft.world.InteractionResult.FAIL;
        ok &= !box.getBlockState().getValue(warstuff.block.ConvoyCache.OPEN);
        for (int i = 1; i <= 1 + box.route().serial() % 2; i++)
            level.setBlock(target.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        ok &= box.getBlockState().useWithoutItem(level, a, hit).consumesAction();
        ok &= box.getBlockState().useWithoutItem(level, b, hit).consumesAction();
        if (!(a.containerMenu instanceof net.minecraft.world.inventory.ChestMenu)
                || !(b.containerMenu instanceof net.minecraft.world.inventory.ChestMenu)) return false;
        var tag = a.containerMenu.getSlot(13).remove(1);
        ok &= tag.is(WItems.DOG_TAG.get()) && b.containerMenu.getSlot(13).remove(1).isEmpty();
        // Late arrival: Player C inspects an already opened & looted cache — marks Found with no duplicate loot.
        ok &= box.getBlockState().useWithoutItem(level, c, hit).consumesAction();
        ok &= c.containerMenu instanceof net.minecraft.world.inventory.ChestMenu
                && c.containerMenu.getSlot(13).getItem().isEmpty();
        var later = new ItemStack(WItems.RECON_MAP.get());
        warstuff.item.ConvoyLog.transfer(b, later);
        var mapC = new ItemStack(WItems.RECON_MAP.get());
        warstuff.item.ConvoyLog.transfer(c, mapC);
        for (var m : List.of(map, mapB, later, mapC)) {
            var t = warstuff.item.ConvoyLog.routes(m).getCompound(key);
            ok &= t.contains("Found") && t.getLong("Found") == target.asLong() && ReconIntel.progress(m) == 0;
        }
        a.containerMenu.removed(a);
        b.containerMenu.removed(b);
        c.containerMenu.removed(c);
        return ok;
    }

    private static void checkConvoy() {
        var baseOrigin = landFixture(230, -150);
        forceChunks(baseOrigin.offset(-26, 0, -26), baseOrigin.offset(26, 0, 26));
        boolean blocked = true, loot = true, scan = true, saved = true, broken = true;
        int placed = 0;
        boolean visits = false;
        boolean roles = true;
        var collector = new ConvoyVisitor("Collector", baseOrigin);
        int index = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            var role = warstuff.item.ConvoyLog.Role.values()[index];
            var origin = baseOrigin.offset(index++, 0, 0);
            collector.setPos(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5);
            clearBox(origin, -22, 22, 0, 10, -22, 22);
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-22, -4, -22), origin.offset(22, -1, 22))) {
                level.setBlock(p, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            var hole = origin.relative(dir, 7);
            level.setBlock(hole, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            blocked &= !warstuff.worldgen.ConvoyTruckFeature.attempt(level, origin, dir, role)
                    && level.isEmptyBlock(origin) && level.getBlockState(hole).is(Blocks.WATER);
            level.setBlock(hole, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (!warstuff.worldgen.ConvoyTruckFeature.attempt(level, origin, dir, role)) continue;
            var locker = origin.relative(dir, -1).relative(dir.getCounterClockWise(), -1).above(2);
            if (!(level.getBlockEntity(locker) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel)) continue;
            int serial = warstuff.worldgen.ConvoyRoute.serial(level.getSeed(), origin.getX(), origin.getZ());
            var target = origin.relative(dir, 12 + serial % 9).below(2 + serial % 2);
            if (!(level.getBlockEntity(target) instanceof warstuff.block.ConvoyCacheEntity box) || box.route() == null) continue;
            placed++;
            loot &= ItemStack.matches(barrel.getItem(11), box.route().paper(true))
                    && barrel.getItem(13).is(WItems.METAL_DETECTOR.get()) && barrel.getItem(15).is(WItems.ENTRENCHING_TOOL.get())
                    && ItemStack.matches(box.getItem(13), box.route().paper(false)) && box.route().right() == dir;
            int[] radii = {13, 12, 6, 2, 0};
            for (int i = 0; i < radii.length; i++) {
                scan &= warstuff.item.MetalDetector.scan(level, target.relative(dir, -radii[i]).atY(origin.getY())) == i;
            }
            var badge = box.getItem(13);
            collector.setItemInHand(InteractionHand.MAIN_HAND, badge.copy());
            collector.getMainHandItem().use(level, collector, InteractionHand.MAIN_HAND);
            roles &= box.route().role() == role && switch (role) {
                case DRIVER -> box.getItem(16).is(WItems.WATER_CANTEEN_FULL.get())
                        && level.getBlockState(origin).is(WBlocks.TRUCK_WHEEL.get());
                case COMMANDER -> box.getItem(16).is(Items.IRON_INGOT)
                        && level.getBlockState(origin).is(WBlocks.TRUCK_WHEEL.get())
                        && level.getBlockState(origin.relative(dir, -7)).is(WBlocks.TRUCK_WHEEL.get());
                case SIGNAL -> {
                    boolean nearRelay = warstuff.item.ConvoyLog.relay(collector, barrel.getItem(11));
                    collector.setPos(origin.getX() + 90.5, origin.getY() + 1, origin.getZ() + 0.5);
                    boolean farBlocked = !warstuff.item.ConvoyLog.relay(collector, barrel.getItem(11));
                    collector.setPos(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5);
                    yield box.getItem(16).is(Items.COPPER_INGOT) && box.getItem(15).is(Items.REDSTONE)
                            && barrel.getItem(22).is(WItems.FIELD_RADIO.get())
                            && level.getBlockState(origin).is(WBlocks.TRUCK_WHEEL.get())
                            && nearRelay && farBlocked;
                }
                case SCOUT -> box.getItem(16).is(Items.SPYGLASS)
                        && barrel.getItem(22).is(WItems.BINOCULARS.get())
                        && level.getBlockState(origin.above()).is(Blocks.YELLOW_TERRACOTTA);
            };
            var staleReader = new ConvoyVisitor("StaleReader", origin);
            var staleMap = new ItemStack(WItems.RECON_MAP.get());
            staleReader.setItemInHand(InteractionHand.MAIN_HAND, barrel.getItem(11).copy());
            staleReader.setItemInHand(InteractionHand.OFF_HAND, staleMap);
            if (placed == 1) visits = checkVisits(target, box);
            else {
                // Record unfound sector on staleMap before breaking the cache to verify cleanup after destruction.
                staleReader.getMainHandItem().use(level, staleReader, InteractionHand.MAIN_HAND);
                box.removeItemNoUpdate(13);
            }
            var nbt = box.saveWithoutMetadata(level.registryAccess());
            var copy = new warstuff.block.ConvoyCacheEntity(target, box.getBlockState());
            copy.loadWithComponents(nbt, level.registryAccess());
            copy.stock(box.route());
            saved &= copy.route().equals(box.route()) && copy.getItem(13).isEmpty() && copy.getItem(10).is(WItems.MRE.get());
            level.setBlockAndUpdate(target, box.getBlockState().setValue(warstuff.block.ConvoyCache.OPEN, true));
            scan &= warstuff.item.MetalDetector.scan(level, target) == 0 && box.getItem(13).isEmpty();
            level.destroyBlock(target, true);
            warstuff.item.ConvoyLog.transfer(staleReader, staleMap);
            broken &= warstuff.worldgen.ConvoyHistory.get(level).destroyed(origin.asLong())
                    && warstuff.item.MetalDetector.scan(level, target) == 0
                    && (placed == 1 || warstuff.item.ConvoyLog.routes(staleMap).isEmpty())
                    && (role != warstuff.item.ConvoyLog.Role.SIGNAL || !warstuff.item.ConvoyLog.relay(collector, barrel.getItem(11)));
        }
        System.out.println("WARSTUFF-AUDIT smoke convoy_visitors " + visits);
        System.out.println("WARSTUFF-AUDIT smoke convoy_roles " + (roles && placed == 4));
        System.out.println("WARSTUFF-AUDIT smoke convoy " + (placed == 4 && blocked && loot && scan && saved && broken)
                + " (placed=" + placed + ",blocked=" + blocked + ",loot=" + loot + ",scan=" + scan
                + ",saved=" + saved + ",broken=" + broken + ")");
    }

    private static void checkFieldMedicalPost() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "field_medical_post");
        var registries = level.registryAccess();
        boolean registered = BuiltInRegistries.FEATURE.containsKey(id)
                && registries.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(id)
                && registries.registryOrThrow(Registries.PLACED_FEATURE).containsKey(id);
        BlockPos origin = landFixture(156, 28);
        forceChunks(origin.offset(-5, 0, -5), origin.offset(5, 0, 5));
        clearBox(origin, -4, 4, 0, 3, -3, 3);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, -1, -3), origin.offset(4, -1, 3))) {
            level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var feature = WFeatures.FIELD_MEDICAL_POST.get();
        var context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(350), origin, NoneFeatureConfiguration.INSTANCE);
        BlockPos obstruction = origin.offset(-2, 3, 0);
        BlockPos chestPos = origin;
        BlockPos dip = origin.offset(4, -1, 3);
        level.setBlock(dip, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(dip.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(obstruction, Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean blocked = !feature.place(context)
                && level.isEmptyBlock(dip)
                && level.getBlockState(obstruction).is(Blocks.RED_WOOL)
                && level.getBlockState(chestPos).isAir()
                && level.getBlockState(origin.offset(-3, -1, 0)).is(Blocks.GRASS_BLOCK);
        level.setBlock(obstruction, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos trail = origin.offset(-1, 0, 3);
        level.setBlock(trail, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean wet = !feature.place(context) && level.getBlockState(trail).is(Blocks.WATER)
                && level.isEmptyBlock(chestPos) && level.getBlockState(origin.below()).is(Blocks.GRASS_BLOCK);
        level.setBlock(trail, Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(-1, 0, -1), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean placed = feature.place(context) && !level.isEmptyBlock(dip);
        boolean layout = checkMedicalLayout(origin);
        boolean loot = false;
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest
                && caseAt(chestPos, Direction.SOUTH, Style.MEDICAL)
                && FieldMedicalPostFeature.LOOT.equals(chest.getLootTable())) {
            chest.unpackLootTable(null);
            Set<Item> items = new HashSet<>();
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                ItemStack stack = chest.getItem(slot);
                if (!stack.isEmpty()) {
                    items.add(stack.getItem());
                }
            }
            loot = items.size() == 4 && items.contains(WItems.SMALL_MEDKIT.get())
                    && items.contains(WItems.EMERGENCY_BANDAGE.get()) && items.contains(WItems.WATER_CANTEEN_FULL.get())
                    && (items.contains(WItems.BIG_MEDKIT.get()) || items.contains(WItems.PAINKILLER.get())
                    || items.contains(WItems.MRE.get()));
        }
        System.out.println("WARSTUFF-AUDIT smoke field_medical_post " + (registered && blocked && wet && placed && layout && loot)
                + " (feature=" + registered + ", blocked=" + blocked + ", wet=" + wet + ", placed=" + placed
                + ", layout=" + layout + ", loot=" + loot + ")");
    }

    private static boolean checkMedicalLayout(BlockPos origin) {
        boolean beds = countBlock(origin, -4, 4, 0, 3, -3, 3, Blocks.WHITE_BED) == 4
                && isMedicalBed(origin, -2) && isMedicalBed(origin, 0)
                && BlockPos.betweenClosedStream(origin.offset(-3, 0, -1), origin.offset(-2, 0, -1))
                .allMatch(pos -> level.getBlockState(pos).is(Blocks.WHITE_WOOL)
                        && level.getBlockState(pos.above()).is(Blocks.BIRCH_TRAPDOOR)
                        && level.getBlockState(pos.above()).getValue(TrapDoorBlock.OPEN));
        boolean paths = BlockPos.betweenClosedStream(origin.offset(-1, 0, -2), origin.offset(-1, 1, 3))
                .allMatch(level::isEmptyBlock)
                && BlockPos.betweenClosedStream(origin.offset(-2, 0, 1), origin.offset(0, 1, 3))
                .allMatch(level::isEmptyBlock) && level.isEmptyBlock(origin.above());
        BlockPos bannerPos = origin.offset(1, 2, 3);
        boolean banner = level.getBlockState(bannerPos).is(Blocks.WHITE_WALL_BANNER)
                && level.getBlockState(bannerPos).canSurvive(level, bannerPos)
                && level.getBlockEntity(bannerPos) instanceof BannerBlockEntity be
                && be.getPatterns().layers().size() == 2
                && be.getPatterns().layers().stream().allMatch(layer -> layer.color() == DyeColor.RED);
        BlockPos lampPos = origin.offset(0, 2, -1);
        BlockState lamp = level.getBlockState(lampPos);
        boolean dressing = lamp.is(Blocks.LANTERN) && lamp.getValue(LanternBlock.HANGING)
                && lamp.canSurvive(level, lampPos) && level.getBlockState(lampPos.below()).is(Blocks.WHITE_CARPET)
                && level.getBlockState(origin.offset(0, 1, -2)).is(Blocks.FLOWER_POT);
        boolean stretcher = countBlock(origin, 3, 3, 1, 1, -1, 0, Blocks.WHITE_CARPET) == 2
                && countBlock(origin, 3, 3, 0, 0, -1, 0, Blocks.SPRUCE_STAIRS) == 2
                && isStretcherHandle(origin.offset(3, 0, -2), Direction.SOUTH)
                && isStretcherHandle(origin.offset(3, 0, 1), Direction.NORTH);
        return beds && paths && banner && dressing && stretcher;
    }

    private static boolean isStretcherHandle(BlockPos pos, Direction facing) {
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.OAK_FENCE_GATE) && state.getValue(FenceGateBlock.OPEN)
                && state.getValue(FenceGateBlock.FACING) == facing
                && level.isEmptyBlock(pos.east());
    }

    private static boolean isMedicalBed(BlockPos origin, int z) {
        BlockState head = level.getBlockState(origin.offset(-3, 0, z));
        BlockState foot = level.getBlockState(origin.offset(-2, 0, z));
        return head.is(Blocks.WHITE_BED) && head.getValue(BedBlock.PART) == BedPart.HEAD
                && foot.is(Blocks.WHITE_BED) && foot.getValue(BedBlock.PART) == BedPart.FOOT
                && head.getValue(BedBlock.FACING) == Direction.WEST && foot.getValue(BedBlock.FACING) == Direction.WEST;
    }

    private static void checkSupplyPost() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "supply_post");
        var registries = level.registryAccess();
        boolean registered = BuiltInRegistries.FEATURE.containsKey(id)
                && registries.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(id)
                && registries.registryOrThrow(Registries.PLACED_FEATURE).containsKey(id);
        BlockPos origin = landFixture(175, 28);
        forceChunks(origin.offset(-5, 0, -5), origin.offset(5, 0, 5));
        clearBox(origin, -4, 4, 0, 3, -3, 3);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, -1, -3), origin.offset(4, -1, 3))) {
            level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var feature = WFeatures.SUPPLY_POST.get();
        var context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(351), origin, NoneFeatureConfiguration.INSTANCE);
        BlockPos chestPos = origin.offset(2, 1, -2);
        BlockPos obstruction = origin.offset(-2, 3, 1);
        level.setBlock(obstruction, Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean blocked = !feature.place(context) && level.getBlockState(obstruction).is(Blocks.RED_WOOL)
                && level.isEmptyBlock(chestPos) && level.getBlockState(origin.below()).is(Blocks.GRASS_BLOCK);
        level.setBlock(obstruction, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean wet = !feature.place(context) && level.getBlockState(origin).is(Blocks.WATER)
                && level.getBlockState(chestPos).isAir() && level.getBlockState(origin.below()).is(Blocks.GRASS_BLOCK);
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos grass = origin.offset(1, 0, 2);
        level.setBlock(grass, Blocks.TALL_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(grass.above(), Blocks.TALL_GRASS.defaultBlockState()
                .setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        boolean placed = feature.place(context);
        boolean layout = checkSupplyLayout(origin, chestPos);
        boolean loot = false;
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest
                && caseAt(chestPos, Direction.SOUTH, Style.CARGO)
                && SupplyPostFeature.LOOT.equals(chest.getLootTable())) {
            chest.unpackLootTable(null);
            Map<Item, Integer> counts = new HashMap<>();
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                ItemStack stack = chest.getItem(slot);
                if (!stack.isEmpty()) {
                    counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
            }
            int stone = counts.getOrDefault(WBlocks.WREINFORCEDSTONE.get().asItem(), 0);
            int iron = counts.getOrDefault(Items.IRON_INGOT, 0);
            int mre = counts.getOrDefault(WItems.MRE.get(), 0);
            loot = counts.size() == 8 && counts.getOrDefault(WItems.CARDS.get(Tier.GREEN).get(), 0) == 1
                    && counts.getOrDefault(WItems.PAPERS.get(Sheet.TOPO).get(), 0) == 1
                    && counts.getOrDefault(WItems.PAPERS.get(Sheet.LOG).get(), 0) == 1
                    && counts.getOrDefault(WItems.BUNKER_LOCATOR.get(), 0) == 1 && stone >= 4 && stone <= 8 && iron >= 2 && iron <= 4 && mre >= 1 && mre <= 2
                    && (counts.containsKey(Items.COAL) || counts.containsKey(WBlocks.WREINFORCEDGLASS.get().asItem())
                    || counts.containsKey(WBlocks.WCARBONLIGHTON.get().asItem()));
        }
        System.out.println("WARSTUFF-AUDIT smoke supply_post " + (registered && blocked && wet && placed && layout && loot)
                + " (feature=" + registered + ", blocked=" + blocked + ", wet=" + wet + ", placed=" + placed
                + ", layout=" + layout + ", loot=" + loot + ")");
    }

    private static boolean checkSupplyLayout(BlockPos origin, BlockPos chestPos) {
        boolean aisle = BlockPos.betweenClosedStream(origin.offset(0, 0, -1), origin.offset(1, 1, 3))
                .allMatch(level::isEmptyBlock)
                && BlockPos.betweenClosedStream(origin.offset(2, 0, -1), origin.offset(2, 1, 0))
                .allMatch(level::isEmptyBlock);
        boolean gates = level.getBlockState(origin.offset(-2, 0, 3)).is(WBlocks.WKEEPCLEAR1.get())
                && level.getBlockState(origin.offset(2, 0, 3)).is(WBlocks.WKEEPCLEAR2.get());
        boolean tracks = level.getBlockState(origin.offset(-1, -1, 1)).is(Blocks.DIRT_PATH)
                && level.getBlockState(origin.offset(1, -1, 1)).is(Blocks.DIRT_PATH)
                && countBlock(origin, -1, 1, -1, -1, 2, 3, Blocks.MUD) == 4
                && countBlock(origin, 0, 0, -1, -1, 2, 3, Blocks.PACKED_MUD) == 2;
        BlockPos pulleyPos = origin.offset(-2, 2, 1);
        BlockState pulley = level.getBlockState(pulleyPos);
        boolean hoist = countBlock(origin, -4, -3, 3, 3, 1, 1, Blocks.STRIPPED_SPRUCE_LOG) == 2
                && countBlock(origin, -4, -4, 1, 2, 1, 1, Blocks.STRIPPED_SPRUCE_LOG) == 2
                && level.getBlockState(pulleyPos.above()).is(WBlocks.WKEEPCLEAR1.get())
                && pulley.is(Blocks.GRINDSTONE) && pulley.getValue(GrindstoneBlock.FACE) == AttachFace.CEILING
                && pulley.canSurvive(level, pulleyPos) && level.getBlockState(pulleyPos.below()).is(Blocks.CHAIN)
                && countBlock(origin, -3, -2, 0, 0, 0, 1, Blocks.OAK_TRAPDOOR) == 3;
        BlockPos lampPos = origin.offset(3, 1, 0);
        BlockState lamp = level.getBlockState(lampPos);
        boolean dock = lamp.is(Blocks.LANTERN) && lamp.getValue(LanternBlock.HANGING)
                && lamp.canSurvive(level, lampPos) && level.isEmptyBlock(chestPos.above())
                && level.getBlockState(chestPos.below()).isFaceSturdy(level, chestPos.below(), Direction.UP)
                && countBlock(origin, -4, 4, 0, 3, -3, 3, WBlocks.WSUPPLYCRATE.get()) == 1;
        return aisle && gates && tracks && hoist && dock;
    }

    private static void checkHelicopterWreck() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "helicopter_wreck");
        var registries = level.registryAccess();
        boolean registered = BuiltInRegistries.FEATURE.containsKey(id)
                && registries.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(id)
                && registries.registryOrThrow(Registries.PLACED_FEATURE).containsKey(id);
        BlockPos origin = landFixture(214, 57);
        forceChunks(origin.offset(-12, 0, -12), origin.offset(12, 0, 12));
        var rotations = java.util.EnumSet.noneOf(Rotation.class);
        boolean ok = registered;
        for (long seed : new long[]{784, 2832, 4880, 6928}) {
            Rotation rotation = Rotation.getRandom(RandomSource.create(seed));
            rotations.add(rotation);
            ok &= checkWreckRotation(origin, seed, rotation);
        }
        System.out.println("WARSTUFF-AUDIT smoke helicopter_wreck "
                + (ok && rotations.size() == Rotation.values().length)
                + " (feature=" + registered + ", rotations=" + rotations.size() + ")");
    }

    private static boolean checkWreckRotation(BlockPos origin, long seed, Rotation rotation) {
        clearBox(origin, -12, 12, -1, 7, -12, 12);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-12, -2, -12), origin.offset(12, -1, 12))) {
            level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // Под кормой и перед трапом земля на блок ниже. Наконечник лопасти лежит на бугре.
        for (int x = 3; x <= 5; x++) {
            level.setBlock(origin.offset(new BlockPos(x, -1, 1).rotate(rotation)),
                    Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockPos panel = origin.offset(new BlockPos(2, -1, 11).rotate(rotation));
        BlockPos tip = origin.offset(new BlockPos(6, 0, 7).rotate(rotation));
        BlockPos wetBank = origin.offset(new BlockPos(0, 0, -7).rotate(rotation));
        level.setBlock(panel, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(tip, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(wetBank, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        var feature = WFeatures.HELICOPTER_WRECK.get();
        var context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        BlockPos chestPos = origin.offset(new BlockPos(-1, 2, 2).rotate(rotation));
        BlockPos approach = origin.offset(new BlockPos(2, 2, 1).rotate(rotation));
        BlockPos hub = origin.offset(new BlockPos(0, 6, -1).rotate(rotation));
        level.setBlock(approach, Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos rut = origin.offset(new BlockPos(1, -1, 7).rotate(rotation));
        boolean blocked = !feature.place(context) && level.getBlockState(approach).is(Blocks.RED_WOOL)
                && level.getBlockState(rut).is(Blocks.GRASS_BLOCK) && level.getBlockState(panel).isAir()
                && level.getBlockState(chestPos).isAir() && level.getBlockState(hub).isAir();
        level.setBlock(approach, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(origin, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        boolean wet = !feature.place(context) && level.getBlockState(origin).is(Blocks.WATER)
                && level.getBlockState(chestPos).isAir();
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        // После первого запроса меняем высоту одной опоры за пределами объёма корпуса.
        // Устаревшая карта высот пропустит этот перепад и поставит вертолёт.
        BlockPos raised = origin.offset(new BlockPos(-2, 7, -3).rotate(rotation));
        level.setBlock(raised, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        boolean updatedHeight = !feature.place(context) && level.getBlockState(chestPos).isAir()
                && level.getBlockState(raised).is(Blocks.STONE);
        level.setBlock(raised, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        boolean placed = feature.place(context);
        BlockState chestState = level.getBlockState(chestPos);
        boolean debris = level.getBlockState(rut).is(Blocks.TUFF_SLAB)
                && level.getBlockState(origin.offset(new BlockPos(3, -1, 12).rotate(rotation))).is(Blocks.GRAVEL)
                && level.getBlockState(origin.offset(new BlockPos(0, -1, -6).rotate(rotation)))
                        .is(Blocks.COBBLED_DEEPSLATE_SLAB)
                && level.getBlockState(wetBank).is(Blocks.WATER)
                && level.getBlockState(wetBank.below()).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(tip.above()).is(WBlocks.HELICOPTER_PART.get())
                && level.getBlockState(panel).is(WBlocks.HELICOPTER_PART.get())
                && level.getBlockState(panel.below()).isFaceSturdy(level, panel.below(), Direction.UP);
        boolean steps = true;
        for (int z = 0; z <= 1; z++) {
            for (int x = 2; x <= 3 + z; x++) {
                BlockPos pos = origin.offset(new BlockPos(x, 3 - x, z).rotate(rotation));
                BlockState step = level.getBlockState(pos);
                steps &= step.is(Blocks.POLISHED_DEEPSLATE_STAIRS)
                        && step.getValue(StairBlock.FACING) == rotation.rotate(Direction.WEST)
                        && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                        && level.getBlockState(pos.above()).isAir() && level.getBlockState(pos.above(2)).isAir();
            }
        }
        boolean layout = level.getBlockState(hub).is(WBlocks.HELICOPTER_PART.get())
                && level.getBlockState(hub).getValue(warstuff.block.HelicopterPartBlock.FACING)
                        == rotation.rotate(Direction.NORTH)
                && level.getBlockState(origin.offset(new BlockPos(-7, 5, -1).rotate(rotation)))
                        .is(WBlocks.HELICOPTER_PART.get())
                && level.getBlockState(origin.offset(new BlockPos(2, 0, 10).rotate(rotation)))
                        .is(WBlocks.HELICOPTER_PART.get())
                && level.getBlockState(origin.offset(new BlockPos(0, 3, 8).rotate(rotation)))
                        .is(WBlocks.HELICOPTER_PART.get())
                && level.getBlockState(origin.offset(new BlockPos(0, 5, 1).rotate(rotation)))
                        .is(WBlocks.HELICOPTER_ENGINE.get())
                && level.getBlockState(chestPos.above()).isAir()
                && level.getBlockState(approach).isAir() && level.getBlockState(approach.above()).isAir()
                && chestState.is(WBlocks.WSUPPLYCRATE.get())
                && chestState.getValue(wSupplyCrateBlock.STYLE) == wSupplyCrateBlock.Style.RESCUE
                && chestState.getValue(wSupplyCrateBlock.FACING) == rotation.rotate(Direction.EAST)
                && level.getBlockState(origin.offset(new BlockPos(0, 2, 1).rotate(rotation))).isAir();

        boolean loot = false;
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest && !AirdropLoot.isAirdrop(chest)
                && HelicopterWreckFeature.LOOT.equals(chest.getLootTable())) {
            chest.unpackLootTable(null);
            Map<Item, Integer> counts = chestContents(chestPos);
            int copper = counts.getOrDefault(Items.COPPER_INGOT, 0);
            int bandages = counts.getOrDefault(WItems.EMERGENCY_BANDAGE.get(), 0);
            loot = counts.size() == 6 && counts.getOrDefault(WItems.PAPERS.get(Sheet.INTEL).get(), 0) == 1
                    && counts.getOrDefault(WItems.PAPERS.get(Sheet.FLIGHT).get(), 0) == 1
                    && counts.getOrDefault(WItems.BINOCULARS.get(), 0) == 1
                    && copper >= 3 && copper <= 6 && bandages >= 1 && bandages <= 2
                    && (counts.containsKey(Items.COMPASS) || counts.containsKey(WItems.SMALL_MEDKIT.get()));
        }
        boolean ok = blocked && wet && updatedHeight && placed && layout && steps && debris && loot;
        if (!ok) {
            System.out.println("WARSTUFF-AUDIT wreck " + rotation + " blocked=" + blocked + ", wet=" + wet
                    + ", updatedHeight=" + updatedHeight + ", placed=" + placed + ", layout=" + layout
                    + ", steps=" + steps + ", debris=" + debris + ", loot=" + loot);
        }
        return ok;
    }

    private static void checkCheckpoint() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "checkpoint");
        var registries = level.registryAccess();
        boolean registered = BuiltInRegistries.FEATURE.containsKey(id)
                && registries.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(id)
                && registries.registryOrThrow(Registries.PLACED_FEATURE).containsKey(id);
        BlockPos origin = landFixture(255, 57);
        forceChunks(origin.offset(-8, 0, -8), origin.offset(8, 0, 8));
        // Эти сиды дают четыре разных поворота в 1.21.1. Каждый проходит тот же тест на склоне.
        var rotations = java.util.EnumSet.noneOf(Rotation.class);
        boolean ok = registered;
        for (long seed : new long[]{784, 2832, 4880, 6928}) {
            Rotation rotation = Rotation.getRandom(RandomSource.create(seed));
            rotations.add(rotation);
            ok &= checkCheckpointRotation(origin, seed, rotation);
        }
        System.out.println("WARSTUFF-AUDIT smoke checkpoint " + (ok && rotations.size() == Rotation.values().length)
                + " (feature=" + registered + ", rotations=" + rotations.size() + ")");
    }

    private static boolean checkCheckpointRotation(BlockPos origin, long seed, Rotation rotation) {
        clearBox(origin, -7, 7, 0, 8, -7, 7);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-7, -1, -7), origin.offset(7, -1, 7))) {
            level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var feature = WFeatures.CHECKPOINT.get();
        BlockPos chestOffset = new BlockPos(4, 1, -1).rotate(rotation);
        BlockPos doorway = origin.offset(new BlockPos(2, 1, 1).rotate(rotation));
        BlockPos chestPos = origin.offset(chestOffset);
        level.setBlock(doorway, Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        var context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        boolean blocked = !feature.place(context) && level.getBlockState(doorway).is(Blocks.RED_WOOL)
                && level.getBlockState(chestPos).isAir() && level.getBlockState(origin.below()).is(Blocks.GRASS_BLOCK);
        level.setBlock(doorway, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

        level.setBlock(origin, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        boolean wet = !feature.place(context) && level.getBlockState(origin).is(Blocks.WATER)
                && level.getBlockState(chestPos).isAir();
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

        // Локальная ступень высотой два блока. Проезд должен получить сплошную опору.
        BlockPos hill = origin.offset(new BlockPos(-4, 0, -3).rotate(rotation));
        level.setBlock(hill, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(hill.above(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        boolean placed = feature.place(context);
        BlockPos base = origin.above(2);
        chestPos = base.offset(chestOffset);
        doorway = base.offset(new BlockPos(2, 0, 1).rotate(rotation));
        BlockPos lane = base.offset(new BlockPos(1, -1, 0).rotate(rotation));
        boolean layout = level.getBlockState(lane).is(Blocks.GRAY_CONCRETE)
                && level.getBlockState(lane.below()).is(Blocks.COARSE_DIRT)
                && level.getBlockState(lane.above()).isAir() && level.getBlockState(lane.above(2)).isAir()
                && level.getBlockState(base.offset(new BlockPos(-2, 1, 0).rotate(rotation)))
                        .is(Blocks.RED_NETHER_BRICK_SLAB)
                && checkpointRoadClear(base, rotation)
                && checkpointDetails(base, rotation)
                && level.getBlockState(doorway).isAir() && level.getBlockState(doorway.above()).isAir()
                && caseAt(chestPos, rotation.rotate(Direction.SOUTH), Style.CHECKPOINT)
                && level.getBlockState(chestPos.above()).isAir()
                && level.getBlockState(base.offset(new BlockPos(4, 5, -1).rotate(rotation))).is(Blocks.LIGHTNING_ROD);

        boolean loot = false;
        if (level.getBlockEntity(chestPos) instanceof wSupplyCrateBlockEntity chest
                && CheckpointFeature.LOOT.equals(chest.getLootTable())) {
            chest.unpackLootTable(null);
            Map<Item, Integer> counts = chestContents(chestPos);
            int smoke = counts.getOrDefault(WItems.SMOKE_GRENADE.get(), 0);
            int mre = counts.getOrDefault(WItems.MRE.get(), 0);
            loot = counts.size() == 7 && counts.getOrDefault(WItems.CARDS.get(Tier.GREEN).get(), 0) == 1
                    && counts.getOrDefault(WItems.PAPERS.get(Sheet.TOPO).get(), 0) == 1
                    && counts.getOrDefault(WItems.PAPERS.get(Sheet.ROUTE).get(), 0) == 1 && smoke >= 1 && smoke <= 2 && mre >= 1 && mre <= 2
                    && counts.getOrDefault(WItems.FLASHBANG.get(), 0) == 1
                    && (counts.containsKey(WItems.KNIFE2.get()) || counts.containsKey(WItems.GRENADE.get())
                    || counts.containsKey(WItems.SMALL_MEDKIT.get()));
            chest.clearContent();
        }
        boolean ok = blocked && wet && placed && layout && loot;
        System.out.println("WARSTUFF-AUDIT checkpoint " + rotation + " (blocked=" + blocked + ", wet=" + wet
                + ", placed=" + placed + ", layout=" + layout + ", loot=" + loot + ")");
        return ok;
    }

    private static boolean checkpointRoadClear(BlockPos base, Rotation rotation) {
        // От въезда до выезда, от пролома через дверь до караульного стола.
        for (int z = -5; z <= 5; z++) {
            BlockPos lane = base.offset(new BlockPos(1, 0, z).rotate(rotation));
            if (!level.isEmptyBlock(lane) || !level.isEmptyBlock(lane.above())
                    || !level.getBlockState(lane.below()).isFaceSturdy(level, lane.below(), Direction.UP)) {
                return false;
            }
        }
        for (int x = -4; x <= 3; x++) {
            BlockPos path = base.offset(new BlockPos(x, 0, 1).rotate(rotation));
            if (!level.isEmptyBlock(path) || !level.isEmptyBlock(path.above())) {
                return false;
            }
        }
        for (int sign : new int[]{-1, 1}) {
            Direction inward = rotation.rotate(sign < 0 ? Direction.SOUTH : Direction.NORTH);
            for (int step = 1; step <= 2; step++) {
                BlockPos pos = base.offset(new BlockPos(1, -step, sign * (5 + step)).rotate(rotation));
                BlockState stair = level.getBlockState(pos);
                if (!stair.is(Blocks.ANDESITE_STAIRS) || stair.getValue(StairBlock.FACING) != inward
                        || !level.isEmptyBlock(pos.above()) || !level.isEmptyBlock(pos.above(2))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean checkpointDetails(BlockPos base, Rotation rotation) {
        BlockPos sign = base.offset(new BlockPos(2, 2, 3).rotate(rotation));
        BlockState panel = level.getBlockState(sign);
        BlockPos lamp = base.offset(new BlockPos(4, 2, 1).rotate(rotation));
        BlockState light = level.getBlockState(lamp);
        BlockPos tip = base.offset(new BlockPos(0, 1, 0).rotate(rotation));
        BlockPos arm = base.offset(new BlockPos(-1, 1, 0).rotate(rotation));
        BlockState joint = level.getBlockState(arm);
        return panel.is(Blocks.RED_WALL_BANNER) && panel.canSurvive(level, sign)
                && panel.getValue(WallBannerBlock.FACING) == rotation.rotate(Direction.SOUTH)
                && level.getBlockEntity(sign) instanceof BannerBlockEntity banner
                && banner.getPatterns().layers().size() == 4
                && light.is(Blocks.LANTERN) && light.getValue(LanternBlock.HANGING) && light.canSurvive(level, lamp)
                && level.getBlockState(tip).is(Blocks.RED_NETHER_BRICK_SLAB)
                && joint.is(Blocks.QUARTZ_STAIRS) && joint.getValue(StairBlock.HALF) == Half.TOP
                && joint.getValue(StairBlock.FACING) == rotation.rotate(Direction.EAST)
                && level.getBlockState(base.offset(new BlockPos(0, -1, 2).rotate(rotation))).is(Blocks.SMOOTH_STONE)
                && level.getBlockState(base.offset(new BlockPos(-1, -1, 4).rotate(rotation))).is(Blocks.SMOOTH_BASALT)
                && level.getBlockState(base.offset(new BlockPos(1, -1, 4).rotate(rotation))).is(Blocks.SMOOTH_BASALT)
                && countBlock(base, -5, 5, 0, 3, -5, 5, WBlocks.WSUPPLYCRATE.get()) == 1;
    }

    private static void checkMilitaryBase() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "military_base");
        var registries = level.registryAccess();
        boolean registered = BuiltInRegistries.FEATURE.containsKey(id)
                && registries.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(id)
                && registries.registryOrThrow(Registries.PLACED_FEATURE).containsKey(id);
        BlockPos origin = landFixture(300, 67);
        forceChunks(origin.offset(-14, 0, -14), origin.offset(14, 0, 14));
        var rotations = java.util.EnumSet.noneOf(Rotation.class);
        boolean ok = registered;
        for (long seed : new long[]{784, 2832, 4880, 6928}) {
            Rotation rotation = Rotation.getRandom(RandomSource.create(seed));
            rotations.add(rotation);
            ok &= checkBaseRotation(origin, seed, rotation);
        }
        System.out.println("WARSTUFF-AUDIT smoke military_base " + (ok && rotations.size() == Rotation.values().length)
                + " (feature=" + registered + ", rotations=" + rotations.size() + ")");
    }

    private static boolean checkBaseRotation(BlockPos origin, long seed, Rotation rotation) {
        clearBox(origin, -13, 13, 0, 9, -13, 13);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-13, -1, -13), origin.offset(13, -1, 13))) {
            level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var feature = WFeatures.MILITARY_BASE.get();
        var generator = level.getChunkSource().getGenerator();
        var context = new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        BlockPos towerRoof = origin.offset(new BlockPos(8, 7, 7).rotate(rotation));
        BlockPos headquarters = origin.offset(new BlockPos(1, 1, -7).rotate(rotation));
        BlockPos gate = origin.offset(new BlockPos(0, 0, 10).rotate(rotation));
        level.setBlock(towerRoof, Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean blocked = !feature.place(context) && level.getBlockState(towerRoof).is(Blocks.RED_WOOL)
                && level.getBlockState(headquarters).isAir() && level.getBlockState(gate.below()).is(Blocks.GRASS_BLOCK);
        level.setBlock(towerRoof, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(gate, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        context = new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        boolean wet = !feature.place(context) && level.getBlockState(gate).is(Blocks.WATER)
                && level.getBlockState(headquarters).isAir() && level.getBlockState(gate.below()).is(Blocks.GRASS_BLOCK);
        level.setBlock(gate, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

        // Три полосы въезда с разными уклонами. Слева подъём на блок, в центре спуск на два.
        for (int y = 0; y < 3; y++) {
            level.setBlock(origin.offset(new BlockPos(-1, y, 13).rotate(rotation)),
                    Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockPos hill = origin.offset(new BlockPos(0, 0, 3).rotate(rotation));
        for (int y = 0; y <= 3; y++) {
            level.setBlock(hill.above(y), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        context = new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE);
        boolean placed = feature.place(context);
        BlockPos base = origin.above(2);
        BlockPos ladder = base.offset(new BlockPos(8, 4, 6).rotate(rotation));
        BlockPos cartography = base.offset(new BlockPos(-1, 0, -8).rotate(rotation));
        BlockPos head = base.offset(new BlockPos(-8, 0, -3).rotate(rotation));
        BlockPos foot = base.offset(new BlockPos(-7, 0, -3).rotate(rotation));
        boolean layout = level.getBlockState(head).is(Blocks.GREEN_BED) && level.getBlockState(foot).is(Blocks.GREEN_BED)
                && level.getBlockState(base.offset(new BlockPos(0, 0, -5).rotate(rotation))).isAir()
                && level.getBlockState(base.offset(new BlockPos(3, 1, -3).rotate(rotation))).isAir()
                && level.getBlockState(gate.above(2)).isAir() && level.getBlockState(gate.above()).is(Blocks.POLISHED_ANDESITE)
                && level.getBlockState(base.offset(new BlockPos(1, -1, 7).rotate(rotation))).is(Blocks.TUFF_BRICKS)
                && level.getBlockState(cartography).is(Blocks.CARTOGRAPHY_TABLE)
                && level.getBlockState(ladder).is(Blocks.LADDER) && level.getBlockState(ladder.above()).isAir()
                && level.getBlockState(ladder.relative(rotation.rotate(Direction.NORTH))).is(Blocks.STRIPPED_SPRUCE_LOG)
                && level.getBlockState(hill.above()).is(Blocks.STONE_BRICKS) && level.getBlockState(hill.above(2)).isAir();

        boolean access = true;
        for (int x = -1; x <= 1; x++) {
            for (int z = -4; z <= 10; z++) {
                BlockPos lane = base.offset(new BlockPos(x, 0, z).rotate(rotation));
                access &= level.getBlockState(lane).isAir() && level.getBlockState(lane.above()).isAir();
            }
            for (int step = 1; step <= (x == -1 ? 1 : 2); step++) {
                BlockPos pos = base.offset(new BlockPos(x, x == -1 ? 0 : -step, 10 + step).rotate(rotation));
                BlockState stair = level.getBlockState(pos);
                access &= stair.is(Blocks.ANDESITE_STAIRS)
                        && stair.getValue(StairBlock.FACING) == rotation.rotate(x == -1 ? Direction.SOUTH : Direction.NORTH)
                        && level.getBlockState(pos.above()).isAir() && level.getBlockState(pos.above(2)).isAir();
            }
        }
        for (int z = -4; z <= 1; z++) {
            BlockPos aisle = base.offset(new BlockPos(-6, 0, z).rotate(rotation));
            access &= level.getBlockState(aisle).isAir() && level.getBlockState(aisle.above()).isAir();
        }
        for (int x = 3; x <= 7; x++) {
            BlockPos aisle = base.offset(new BlockPos(x, 0, -3).rotate(rotation));
            access &= level.getBlockState(aisle).isAir() && level.getBlockState(aisle.above()).isAir();
        }
        boolean details = level.getBlockState(base.offset(new BlockPos(-6, 3, 0).rotate(rotation)))
                        .is(Blocks.STRIPPED_SPRUCE_LOG)
                && level.getBlockState(base.offset(new BlockPos(-5, 1, -6).rotate(rotation))).is(Blocks.SPRUCE_TRAPDOOR)
                && level.getBlockState(base.offset(new BlockPos(5, 1, -6).rotate(rotation))).is(Blocks.IRON_BARS)
                && level.getBlockState(base.offset(new BlockPos(6, 2, -6).rotate(rotation))).is(Blocks.CHAIN)
                && level.getBlockState(base.offset(new BlockPos(-1, 1, -8).rotate(rotation))).is(Blocks.REPEATER)
                && countBlock(base, -11, 11, 0, 7, -10, 10, WBlocks.WSUPPLYCRATE.get()) == 3
                && countBlock(base, -11, 11, 0, 7, -10, 10, Blocks.BARREL) == 0;

        Map<Item, Integer> barracks = baseChestLoot(base.offset(new BlockPos(-6, 0, -5).rotate(rotation)),
                rotation.rotate(Direction.SOUTH), Style.BARRACKS, MilitaryBaseFeature.BARRACKS_LOOT);
        int rations = barracks.getOrDefault(WItems.MRE.get(), 0);
        int bandages = barracks.getOrDefault(WItems.EMERGENCY_BANDAGE.get(), 0);
        boolean barracksLoot = barracks.size() == 5 && barracks.getOrDefault(WItems.CARDS.get(Tier.YELLOW).get(), 0) == 1
                && rations >= 2 && rations <= 4 && bandages >= 2 && bandages <= 3
                && barracks.getOrDefault(WItems.WATER_CANTEEN_FULL.get(), 0) == 1
                && (barracks.containsKey(WItems.PAINKILLER.get()) || barracks.containsKey(WItems.SMALL_MEDKIT.get()));
        Map<Item, Integer> armory = baseChestLoot(base.offset(new BlockPos(8, 1, -5).rotate(rotation)),
                rotation.rotate(Direction.WEST), Style.ARMORY, MilitaryBaseFeature.ARMORY_LOOT);
        boolean armoryLoot = armory.size() == 5 && armory.getOrDefault(WItems.CARDS.get(Tier.RED).get(), 0) == 1
                && List.of(WItems.GRENADE_M67.get(), WItems.SMOKE_GRENADE.get(), WItems.FLASHBANG.get()).stream()
                        .allMatch(item -> armory.getOrDefault(item, 0) >= 1 && armory.get(item) <= 2)
                && (armory.containsKey(WItems.KNIFE3.get()) || armory.containsKey(WItems.GRENADE.get())
                        || armory.containsKey(WItems.WMINE.get()));
        BlockPos casePos = headquarters.above(2);
        Map<Item, Integer> command = Map.of();
        if (level.getBlockEntity(casePos) instanceof wSupplyCrateBlockEntity crate && !AirdropLoot.isAirdrop(crate)
                && MilitaryBaseFeature.COMMAND_LOOT.equals(crate.getLootTable())
                && crate.getBlockState().getValue(wSupplyCrateBlock.STYLE) == wSupplyCrateBlock.Style.COMMAND
                && crate.getBlockState().getValue(wSupplyCrateBlock.FACING) == rotation.rotate(Direction.WEST)
                && level.getBlockState(casePos.above()).isAir() && level.getBlockState(casePos.below()).is(Blocks.SPRUCE_STAIRS)
                && level.getBlockState(casePos.relative(rotation.rotate(Direction.WEST))).isAir()) {
            crate.unpackLootTable(null);
            command = chestContents(casePos);
        }
        boolean commandLoot = command.size() == 5 && command.getOrDefault(Items.COMPASS, 0) == 1
                && !command.containsKey(WItems.RECON_MAP.get()) && command.getOrDefault(WItems.PAPERS.get(Sheet.PLAN).get(), 0) == 1
                && command.getOrDefault(WItems.PAPERS.get(Sheet.REPORT).get(), 0) == 1 && command.getOrDefault(WItems.BINOCULARS.get(), 0) == 1
                && (command.containsKey(WItems.BIG_MEDKIT.get()) || command.containsKey(WItems.GAS_MASK.get()));
        boolean ok = blocked && wet && placed && layout && access && details && barracksLoot && armoryLoot && commandLoot;
        if (!ok) {
            System.out.println("WARSTUFF-AUDIT base " + rotation + " blocked=" + blocked + ", wet=" + wet
                    + ", placed=" + placed + ", layout=" + layout + ", access=" + access + ", details=" + details
                    + ", barracks=" + barracksLoot + ", armory=" + armoryLoot + ", command=" + commandLoot);
        }
        return ok;
    }

    private static void checkRadioTower() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "radio_tower");
        var registries = level.registryAccess();
        boolean registered = BuiltInRegistries.FEATURE.containsKey(id)
                && registries.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(id)
                && registries.registryOrThrow(Registries.PLACED_FEATURE).containsKey(id);
        BlockPos origin = landFixture(340, 67);
        forceChunks(origin.offset(-8, 0, -8), origin.offset(8, 0, 8));
        var rotations = java.util.EnumSet.noneOf(Rotation.class);
        boolean ok = registered;
        for (long seed : new long[]{784, 2832, 4880, 6928}) {
            Rotation rotation = Rotation.getRandom(RandomSource.create(seed));
            rotations.add(rotation);
            ok &= checkTowerRotation(origin, seed, rotation);
        }
        System.out.println("WARSTUFF-AUDIT smoke radio_tower " + (ok && rotations.size() == Rotation.values().length)
                + " (feature=" + registered + ", rotations=" + rotations.size() + ")");
    }

    private static boolean checkTowerRotation(BlockPos origin, long seed, Rotation rotation) {
        clearBox(origin, -7, 7, 0, 23, -7, 7);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-7, -1, -7), origin.offset(7, -1, 7))) {
            level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var feature = WFeatures.RADIO_TOWER.get();
        var generator = level.getChunkSource().getGenerator();
        BlockPos tip = origin.offset(new BlockPos(-4, 19, 0).rotate(rotation));
        BlockPos doorway = origin.offset(new BlockPos(2, 0, 2).rotate(rotation));
        BlockPos access = origin.offset(new BlockPos(2, 0, 4).rotate(rotation));

        level.setBlock(tip, Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean blocked = !feature.place(new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE))
                && level.getBlockState(tip).is(Blocks.RED_WOOL)
                && level.getBlockState(doorway.below()).is(Blocks.GRASS_BLOCK);
        level.setBlock(tip, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(access, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean wet = !feature.place(new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE))
                && level.getBlockState(access).is(Blocks.WATER)
                && level.getBlockState(doorway.below()).is(Blocks.GRASS_BLOCK);
        level.setBlock(access, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

        BlockPos approach = origin.offset(new BlockPos(2, 0, 5).rotate(rotation));
        level.setBlock(access, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(access.above(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(approach, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean downhill = rotation == Rotation.NONE || rotation == Rotation.CLOCKWISE_90;
        if (downhill) {
            level.setBlock(approach.above(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(approach.above(2), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        boolean placed = feature.place(new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE));
        BlockPos base = origin.above(2);
        BlockPos ladder = base.offset(new BlockPos(-4, 0, 1).rotate(rotation));
        Direction facing = rotation.rotate(Direction.SOUTH);
        boolean climbable = true;
        for (int y = 0; y <= 14; y++) {
            BlockPos rung = ladder.above(y);
            BlockState state = level.getBlockState(rung);
            climbable &= state.is(Blocks.LADDER) && state.getValue(LadderBlock.FACING) == facing
                    && level.getBlockState(rung.relative(facing.getOpposite())).isFaceSturdy(
                            level, rung.relative(facing.getOpposite()), facing);
        }
        BlockPos platform = ladder.above(14).relative(facing);
        boolean layout = level.getBlockState(tip.above(2)).is(Blocks.LIGHTNING_ROD)
                && level.getBlockState(platform).is(Blocks.WAXED_WEATHERED_COPPER_GRATE)
                && level.getBlockState(platform.above()).isAir() && level.getBlockState(platform.above(2)).isAir()
                && level.getBlockState(doorway.above(2)).isAir() && level.getBlockState(doorway.above(3)).isAir();
        boolean cable = level.getBlockState(base.offset(new BlockPos(-4, 5, -1).rotate(rotation)))
                .is(WBlocks.WREINFORCEDIRON.get())
                && level.getBlockState(base.offset(new BlockPos(4, 5, -1).rotate(rotation)))
                        .is(Blocks.WAXED_EXPOSED_CUT_COPPER);
        for (int x = -3; x <= 3; x++) {
            BlockState link = level.getBlockState(base.offset(new BlockPos(x, 5, -1).rotate(rotation)));
            cable &= link.is(Blocks.CHAIN)
                    && link.getValue(RotatedPillarBlock.AXIS) == rotation.rotate(Direction.EAST).getAxis();
        }
        var station = level.getBlockState(base.offset(new BlockPos(4, 1, 0).rotate(rotation)));
        boolean rack = station.is(WBlocks.RADIO_STATION.get())
                && station.getValue(warstuff.block.RadioStationBlock.FACING) == rotation.rotate(Direction.WEST)
                && station.getValue(warstuff.block.RadioStationBlock.STAGE) == 0
                && level.getBlockState(base.offset(new BlockPos(4, 2, -1).rotate(rotation))).is(Blocks.CHAIN);
        boolean passage = true;
        for (int z = -1; z <= 4; z++) {
            for (int y = 0; y <= 1; y++) {
                BlockPos p = base.offset(new BlockPos(2, y, z).rotate(rotation));
                passage &= level.getBlockState(p).isAir();
            }
        }
        BlockState step = level.getBlockState(downhill ? approach.above(2) : access.above());
        passage &= step.is(Blocks.ANDESITE_STAIRS)
                && step.getValue(StairBlock.FACING) == (downhill ? facing : facing.getOpposite());
        Map<Item, Integer> contents = baseChestLoot(base.offset(new BlockPos(2, 1, -2).rotate(rotation)),
                facing, Style.SIGNALS, RadioTowerFeature.LOOT);
        int copper = contents.getOrDefault(Items.COPPER_INGOT, 0);
        int redstone = contents.getOrDefault(Items.REDSTONE, 0);
        boolean loot = contents.size() == 5 && contents.getOrDefault(WItems.FIELD_RADIO.get(), 0) == 1
                && contents.getOrDefault(Items.COMPASS, 0) == 1
                && copper >= 3 && copper <= 6 && redstone >= 2 && redstone <= 4
                && contents.getOrDefault(Items.CLOCK, 0) + contents.getOrDefault(Items.LIGHTNING_ROD, 0) == 1;
        boolean repair = rack && checkStation(base.offset(new BlockPos(4, 1, 0).rotate(rotation)));
        boolean ok = blocked && wet && placed && climbable && layout && cable && rack && passage && loot && repair;
        if (!ok) {
            System.out.println("WARSTUFF-AUDIT tower " + rotation + " blocked=" + blocked + ", wet=" + wet
                    + ", placed=" + placed + ", climbable=" + climbable + ", layout=" + layout + ", cable=" + cable
                    + ", rack=" + rack + ", passage=" + passage + ", loot=" + loot + ", repair=" + repair);
        }
        return ok;
    }
    private static boolean checkStation(BlockPos pos) {
        var stage = warstuff.block.RadioStationBlock.STAGE;
        var player = fakePlayer();
        var main = player.getMainHandItem();
        var off = player.getOffhandItem();
        boolean creative = player.getAbilities().instabuild;
        try {
            player.getAbilities().instabuild = false;
            var copper = new ItemStack(Items.COPPER_INGOT, 1);
            var dust = new ItemStack(Items.REDSTONE, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, dust);
            player.setItemInHand(InteractionHand.OFF_HAND, copper);
            rightClick(pos, player);
            boolean ok = level.getBlockState(pos).getValue(stage) == 0 && copper.getCount() == 1 && dust.getCount() == 2;
            copper.grow(2);
            rightClick(pos, player);
            ok &= level.getBlockState(pos).getValue(stage) == 1 && copper.getCount() == 1 && dust.getCount() == 2;
            rightClick(pos, player);
            rightClick(pos, player);
            ok &= level.getBlockState(pos).getValue(stage) == 2 && dust.getCount() == 1;
            ItemStack map = new ItemStack(WItems.RECON_MAP.get());
            var signal = new ReconIntel.Lead(ReconNotes.Kind.BASE, 160, 288);
            ok &= ReconIntel.intercept(map, pos, signal) && !ReconIntel.intercept(map, pos.east(), signal)
                    && !ReconIntel.received(map, pos.east()) && ReconIntel.received(map.copy(), pos)
                    && !ReconIntel.intercept(map, pos, new ReconIntel.Lead(ReconNotes.Kind.CAMP, 96, 32))
                    && ReconIntel.read(map).equals(List.of(signal)) && ReconIntel.progress(map) == 0;
            return ok;
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, main);
            player.setItemInHand(InteractionHand.OFF_HAND, off);
            player.getAbilities().instabuild = creative;
        }
    }

    private static void checkUndergroundComplex() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "underground_complex");
        var registries = level.registryAccess();
        boolean registered = BuiltInRegistries.FEATURE.containsKey(id)
                && registries.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(id)
                && registries.registryOrThrow(Registries.PLACED_FEATURE).containsKey(id);
        // Проверка приёмника требует реального входа. Все четыре варианта люка
        // должны быть на суше, а тестовая площадка — выше местного рельефа.
        BlockPos origin = complexFixture();
        forceChunks(origin.offset(-15, 0, -15), origin.offset(15, 0, 15));
        var rotations = java.util.EnumSet.noneOf(Rotation.class);
        boolean ok = registered;
        for (long seed : new long[]{784, 2832, 4880, 6928}) {
            Rotation rotation = Rotation.getRandom(RandomSource.create(seed));
            ok &= checkComplexRotation(origin, seed, rotation, rotations.isEmpty());
            rotations.add(rotation);
        }
        System.out.println("WARSTUFF-AUDIT smoke underground_complex " + (ok && rotations.size() == Rotation.values().length)
                + " (feature=" + registered + ", rotations=" + rotations.size() + ")");
    }

    private static BlockPos complexFixture() {
        BlockPos spawn = level.getSharedSpawnPos();
        for (int step = 0; step <= 512; step += 16) {
            BlockPos pos = new BlockPos(spawn.getX() + 387, TEST_Y, spawn.getZ() + 67 + step);
            boolean land = true;
            for (var side : Direction.Plane.HORIZONTAL) {
                BlockPos entrance = pos.relative(side, 12);
                if (!CampsiteGround.isLandBiome(level, entrance)
                        || level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,
                                entrance.getX(), entrance.getZ()) > TEST_Y) {
                    land = false;
                    break;
                }
            }
            if (land) return nearSpawn(387, 67 + step);
        }
        throw new IllegalStateException("No land for the four underground complex entrances");
    }

    private static boolean checkComplexRotation(BlockPos origin, long seed, Rotation rotation, boolean testRadio) {
        clearBox(origin, -14, 14, 0, 4, -14, 14);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-14, -26, -14), origin.offset(14, -1, 14))) {
            level.setBlock(pos, (pos.getY() == origin.getY() - 1 ? Blocks.GRASS_BLOCK : Blocks.STONE)
                    .defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        Direction facing = rotation.rotate(Direction.SOUTH);
        var feature = WFeatures.UNDERGROUND_COMPLEX.get();
        var generator = level.getChunkSource().getGenerator();
        BlockPos warehouse = origin.offset(new BlockPos(-6, -11, -6).rotate(rotation));
        BlockPos workshop = origin.offset(new BlockPos(7, -10, -4).rotate(rotation));
        BlockPos mouth = origin.offset(new BlockPos(0, -1, 12).rotate(rotation));
        BlockPos flooded = origin.offset(new BlockPos(0, -3, 12).rotate(rotation));
        BlockPos roofCover = origin.offset(new BlockPos(-7, -7, -6).rotate(rotation));

        level.setBlock(workshop, Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean blocked = !feature.place(new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE))
                && level.getBlockState(workshop).is(Blocks.RED_WOOL) && level.getBlockState(warehouse).is(Blocks.STONE)
                && level.getBlockState(mouth).is(Blocks.GRASS_BLOCK);
        level.setBlock(workshop, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(flooded, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean wet = !feature.place(new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE))
                && level.getBlockState(flooded).is(Blocks.WATER) && level.getBlockState(warehouse).is(Blocks.STONE);
        level.setBlock(flooded, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(roofCover, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean buried = !feature.place(new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE))
                && level.getBlockState(roofCover).isAir() && level.getBlockState(warehouse).is(Blocks.STONE);
        level.setBlock(roofCover, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);

        // Препятствие прямо над люком меняет высоту грунта в проверяемом квадрате 3×3.
        BlockPos awning = origin.offset(new BlockPos(1, 2, 12).rotate(rotation));
        level.setBlock(awning, Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        blocked &= !feature.place(new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE))
                && level.getBlockState(awning).is(Blocks.RED_WOOL) && level.getBlockState(warehouse).is(Blocks.STONE);
        level.setBlock(awning, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

        // Над угловой стойкой за пределами шахты помеха отменяет только козырёк.
        BlockPos corner = origin.offset(new BlockPos(2, 2, 10).rotate(rotation));
        boolean covered = rotation == Rotation.CLOCKWISE_90;
        if (covered) {
            level.setBlock(corner, Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        boolean placed = feature.place(new FeaturePlaceContext<>(Optional.empty(), level, generator,
                RandomSource.create(seed), origin, NoneFeatureConfiguration.INSTANCE));
        BlockPos ledge = origin.offset(new BlockPos(2, 0, 12).rotate(rotation));
        BlockPos vineBase = origin.offset(new BlockPos(1, -11, 12).rotate(rotation));
        BlockPos brokenLadder = origin.offset(new BlockPos(1, -10, 11).rotate(rotation));
        Direction backing = rotation.rotate(Direction.EAST);
        BlockState vineState = Blocks.VINE.defaultBlockState().setValue(VineBlock.EAST, true).rotate(rotation);
        boolean climbable = level.getBlockState(ledge).isAir() && level.getBlockState(ledge.above()).isAir();
        for (int y = 0; y <= 8; y++) {
            BlockPos vine = vineBase.above(y);
            BlockPos support = vine.relative(backing);
            climbable &= level.getBlockState(vine).equals(vineState)
                    && level.getBlockState(support).isFaceSturdy(level, support, backing.getOpposite());
        }
        boolean ruin = level.getBlockState(brokenLadder).is(Blocks.LADDER)
                && level.getBlockState(brokenLadder).getValue(LadderBlock.FACING) == facing
                && level.getBlockState(brokenLadder.above(3)).isAir()
                && level.getBlockState(brokenLadder.above(4)).is(Blocks.LADDER)
                && level.getBlockState(origin.offset(new BlockPos(-1, -3, 13).rotate(rotation))).is(Blocks.COBWEB);
        BlockPos hatchPos = origin.offset(new BlockPos(1, -1, 12).rotate(rotation));
        BlockState serviceHatch = level.getBlockState(hatchPos);
        BlockState accessRung = level.getBlockState(hatchPos.below());
        boolean hiddenEntrance = serviceHatch.is(Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR)
                && !serviceHatch.getValue(TrapDoorBlock.OPEN)
                && serviceHatch.getValue(TrapDoorBlock.HALF) == Half.TOP
                && serviceHatch.getValue(TrapDoorBlock.FACING) == backing
                && accessRung.is(Blocks.LADDER) && accessRung.getValue(LadderBlock.FACING) == backing
                && level.getBlockState(hatchPos.above()).isAir() && level.getBlockState(hatchPos.above(2)).isAir();
        BlockPos path = origin.offset(new BlockPos(3, 0, 12).rotate(rotation));
        boolean exterior = level.getBlockState(awning).is(covered ? Blocks.AIR : Blocks.DEEPSLATE_TILE_SLAB)
                && level.getBlockState(corner).is(covered ? Blocks.RED_WOOL : WBlocks.WREINFORCEDIRON.get())
                && level.getBlockState(origin.offset(new BlockPos(2, 1, 10).rotate(rotation)))
                        .is(WBlocks.WREINFORCEDIRON.get())
                && level.getBlockState(origin.offset(new BlockPos(1, 1, 10).rotate(rotation))).is(Blocks.IRON_BARS)
                && level.getBlockState(origin.offset(new BlockPos(2, 0, 14).rotate(rotation)))
                        .is(WBlocks.WREINFORCEDSTONE.get())
                && level.getBlockState(ledge).isAir() && level.getBlockState(path.below()).is(Blocks.ANDESITE)
                && level.getBlockState(path).isAir() && level.getBlockState(path.above()).isAir();
        for (int x = -1; x <= 1; x++) {
            for (int z = 11; z <= 13; z++) {
                BlockPos cover = origin.offset(new BlockPos(x, -1, z).rotate(rotation));
                if (!cover.equals(hatchPos)) {
                    hiddenEntrance &= level.getBlockState(cover).isFaceSturdy(level, cover, Direction.UP);
                }
            }
        }
        boolean access = level.getBlockState(roofCover).is(Blocks.STONE);
        for (int z = -4; z <= 12; z++) {
            BlockPos tunnel = origin.offset(new BlockPos(0, -11, z).rotate(rotation));
            access &= level.getBlockState(tunnel).isAir() && level.getBlockState(tunnel.above()).isAir();
        }
        for (int x = -6; x <= 6; x++) {
            BlockPos step = origin.offset(new BlockPos(x, -11, -4).rotate(rotation));
            access &= level.getBlockState(step).isAir() && level.getBlockState(step.above()).isAir()
                    && level.getBlockState(step.below()).isFaceSturdy(level, step.below(), Direction.UP);
        }
        BlockPos shelf = warehouse.relative(facing);
        access &= level.getBlockState(shelf).isAir() && level.getBlockState(shelf.above()).isAir()
                && level.getBlockState(warehouse.above()).isAir() && level.getBlockState(workshop.above()).isAir();
        boolean decor = level.getBlockState(origin.offset(new BlockPos(-1, -11, 13).rotate(rotation))).is(Blocks.MOSSY_COBBLESTONE)
                && level.getBlockState(origin.offset(new BlockPos(1, -10, 2).rotate(rotation))).is(Blocks.CHAIN)
                && level.getBlockState(origin.offset(new BlockPos(1, -9, 1).rotate(rotation))).isAir()
                && level.getBlockState(origin.offset(new BlockPos(-7, -10, 4).rotate(rotation))).is(Blocks.STRIPPED_SPRUCE_LOG)
                && level.getBlockState(origin.offset(new BlockPos(7, -10, 1).rotate(rotation))).is(Blocks.GRINDSTONE);
        int lights = 0;
        boolean unlitShaft = true;
        for (BlockPos local : BlockPos.betweenClosed(-8, -12, -8, 8, 1, 14)) {
            BlockPos pos = origin.offset(local.rotate(rotation));
            decor &= !level.getBlockState(pos).is(Blocks.BARREL);
            if (level.getBlockState(pos).getLightEmission(level, pos) > 0) {
                lights++;
                unlitShaft &= local.getZ() < 6 && Math.abs(local.getX()) > 2;
            }
        }
        boolean lighting = lights == 2 && unlitShaft;
        for (int x : new int[]{-2, 2}) {
            BlockPos door = origin.offset(new BlockPos(x, -11, -3).rotate(rotation));
            access &= level.getBlockState(door).isAir() && level.getBlockState(door.above()).isAir()
                    && level.getBlockState(door.below()).is(Blocks.CRACKED_DEEPSLATE_TILES);
        }
        Map<Item, Integer> storage = baseChestLoot(warehouse, facing, Style.STORAGE, UndergroundComplexFeature.STORAGE_LOOT);
        boolean storageLoot = storage.size() == 4 && countBetween(storage, Items.TORCH, 6, 10)
                && countBetween(storage, Items.COAL, 5, 9) && countBetween(storage, Items.IRON_INGOT, 3, 5)
                && storage.getOrDefault(WItems.MRE.get(), 0) + storage.getOrDefault(WItems.SMALL_MEDKIT.get(), 0) == 1;
        Map<Item, Integer> parts = baseChestLoot(workshop, rotation.rotate(Direction.WEST), Style.WORKSHOP, UndergroundComplexFeature.WORKSHOP_LOOT);
        int goggles = parts.getOrDefault(WItems.NIGHT_VISION.get(), 0);
        boolean workshopLoot = goggles <= 1 && parts.size() == 5 + goggles && countBetween(parts, Items.DIAMOND, 1, 2)
                && countBetween(parts, Items.COPPER_INGOT, 4, 7)
                && countBetween(parts, Items.AMETHYST_SHARD, 2, 4) && parts.getOrDefault(Items.COMPARATOR, 0) == 1
                && parts.getOrDefault(Items.REPEATER, 0) + parts.getOrDefault(Items.DAYLIGHT_DETECTOR, 0) == 1;
        System.out.println("WARSTUFF-AUDIT complex " + rotation
                + " (blocked=" + blocked + ", wet=" + wet + ", buried=" + buried + ", placed=" + placed
                + ", access=" + access + ", climbable=" + climbable + ", ruin=" + ruin + ", decor=" + decor
                + ", hiddenEntrance=" + hiddenEntrance + ", exterior=" + exterior + ", lighting=" + lighting
                + ", storage=" + storageLoot + ", workshop=" + workshopLoot + ")");
        if (testRadio) {
            checkFieldRadio(hatchPos);
            okSecretComplex(origin, rotation);
            okHazardZone(origin, rotation);
        }
        return blocked && wet && buried && placed && access && climbable && ruin && decor
                && hiddenEntrance && exterior && lighting && storageLoot && workshopLoot;
    }

    /** Полная проверка яруса B2 (4.0.0): 7 комнат, предохранители, топливо, каскад секций, двери, терминалы, сейфы и аварийный выход. */
    private static void okSecretComplex(BlockPos origin, Rotation rotation) {
        FakePlayer player = fakePlayer();
        BlockPos genPos = origin.offset(UndergroundComplexFeature.GENERATOR_POS.rotate(rotation));
        BlockPos lockerPos = origin.offset(UndergroundComplexFeature.GENERATOR_LOCKER_POS.rotate(rotation));
        BlockPos barracksPos = origin.offset(UndergroundComplexFeature.BARRACKS_CRATE_POS.rotate(rotation));
        BlockPos medbayPos = origin.offset(UndergroundComplexFeature.MEDBAY_CRATE_POS.rotate(rotation));
        BlockPos armoryCratePos = origin.offset(UndergroundComplexFeature.ARMORY_CRATE_POS.rotate(rotation));
        BlockPos armorySafePos = origin.offset(UndergroundComplexFeature.ARMORY_SAFE_POS.rotate(rotation));
        BlockPos cmdSafePos = origin.offset(UndergroundComplexFeature.COMMAND_SAFE_POS.rotate(rotation));
        BlockPos srvTermPos = origin.offset(UndergroundComplexFeature.SERVER_TERMINAL_POS.rotate(rotation));
        BlockPos cmdTermPos = origin.offset(UndergroundComplexFeature.COMMAND_TERMINAL_POS.rotate(rotation));
        BlockPos armDoorPos = origin.offset(UndergroundComplexFeature.ARMORY_DOOR_POS.rotate(rotation));
        BlockPos srvDoorPos = origin.offset(UndergroundComplexFeature.SERVER_DOOR_POS.rotate(rotation));
        BlockPos cmdDoorPos = origin.offset(UndergroundComplexFeature.COMMAND_DOOR_POS.rotate(rotation));
        BlockPos lamp1 = origin.offset(new BlockPos(0, UndergroundComplexFeature.CEILING2 - 1, 1).rotate(rotation));
        BlockPos lamp2 = origin.offset(new BlockPos(-6, UndergroundComplexFeature.CEILING2 - 1, 1).rotate(rotation));
        BlockPos lamp3 = origin.offset(new BlockPos(7, UndergroundComplexFeature.CEILING2 - 1, -9).rotate(rotation));
        BlockPos lamp4 = origin.offset(new BlockPos(-7, UndergroundComplexFeature.CEILING2 - 1, -8).rotate(rotation));
        BlockPos rackPos = origin.offset(new BlockPos(5, UndergroundComplexFeature.FLOOR2 + 1, -11).rotate(rotation));
        BlockPos exitHatch = origin.offset(new BlockPos(-10, -1, 9).rotate(rotation));
        BlockPos exitBase = origin.offset(new BlockPos(-10, UndergroundComplexFeature.FLOOR2 + 1, 9).rotate(rotation));

        boolean rooms = level.getBlockState(genPos).is(WBlocks.COMPLEX_GENERATOR.get())
                && level.getBlockState(armDoorPos).is(WBlocks.BLAST_DOOR.get())
                && level.getBlockState(srvDoorPos).is(WBlocks.BLAST_DOOR.get())
                && level.getBlockState(cmdDoorPos).is(WBlocks.BLAST_DOOR.get())
                && level.getBlockState(srvTermPos).is(WBlocks.COMPLEX_TERMINAL.get())
                && level.getBlockState(cmdTermPos).is(WBlocks.COMPLEX_TERMINAL.get())
                && level.getBlockState(armorySafePos).is(WBlocks.COMPLEX_SAFE.get())
                && level.getBlockState(cmdSafePos).is(WBlocks.COMPLEX_SAFE.get())
                && level.getBlockState(rackPos).is(WBlocks.COMPLEX_RACK.get())
                && level.getBlockState(exitHatch).is(Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR)
                && level.getBlockState(exitBase).is(Blocks.LADDER);

        // Гарантированные предохранители и канистра топлива в непитаемых отсеках (без пломб ключ-карт).
        var barracksLoot = unlockedCrateLoot(barracksPos, rotation.rotate(Direction.EAST), Style.BARRACKS, UndergroundComplexFeature.BARRACKS_LOOT);
        var medbayLoot = unlockedCrateLoot(medbayPos, rotation.rotate(Direction.WEST), Style.MEDICAL, UndergroundComplexFeature.MEDBAY_LOOT);
        var lockerLoot = unlockedCrateLoot(lockerPos, rotation.rotate(Direction.WEST), Style.CARGO, UndergroundComplexFeature.GENERATOR_LOCKER_LOOT);
        var armoryLoot = unlockedCrateLoot(armoryCratePos, rotation.rotate(Direction.NORTH), Style.ARMORY, UndergroundComplexFeature.ARMORY_CRATE_LOOT);
        boolean supplies = barracksLoot.getOrDefault(WItems.POWER_FUSE.get(), 0) == 1
                && medbayLoot.getOrDefault(WItems.POWER_FUSE.get(), 0) == 1
                && lockerLoot.getOrDefault(WItems.FUEL_CANISTER.get(), 0) == 1
                && !armoryLoot.isEmpty();

        // Исходно всё обесточено.
        boolean unpowered = !level.getBlockState(lamp1).getValue(ComplexLampBlock.LIT)
                && !level.getBlockState(lamp2).getValue(ComplexLampBlock.LIT)
                && !level.getBlockState(lamp3).getValue(ComplexLampBlock.LIT)
                && !level.getBlockState(lamp4).getValue(ComplexLampBlock.LIT)
                && !level.getBlockState(rackPos).getValue(ServerRackBlock.POWERED)
                && !level.getBlockState(srvTermPos).getValue(ComplexTerminalBlock.POWERED)
                && !level.getBlockState(armDoorPos).getValue(BlastDoorBlock.OPEN)
                && !level.getBlockState(srvDoorPos).getValue(BlastDoorBlock.OPEN)
                && !level.getBlockState(cmdDoorPos).getValue(BlastDoorBlock.OPEN);

        // Проверка гермодвери без питания: снаружи заперта, изнутри срабатывает аварийная разблокировка!
        Direction armOut = level.getBlockState(armDoorPos).getValue(BlastDoorBlock.FACING);
        var armHit = new BlockHitResult(Vec3.atCenterOf(armDoorPos), armOut, armDoorPos, false);
        player.setPos(Vec3.atCenterOf(armDoorPos.relative(armOut)));
        level.getBlockState(armDoorPos).useWithoutItem(level, player, armHit);
        boolean doorLockedOutside = !level.getBlockState(armDoorPos).getValue(BlastDoorBlock.OPEN);
        player.setPos(Vec3.atCenterOf(armDoorPos.relative(armOut.getOpposite())));
        level.getBlockState(armDoorPos).useWithoutItem(level, player, armHit);
        boolean doorOverrideInside = level.getBlockState(armDoorPos).getValue(BlastDoorBlock.OPEN);
        BlastDoorBlock.setOpen(level, armDoorPos, false);

        // Запуск генератора: 2 предохранителя + 1 канистра топлива + поэтапный каскад 4 секций!
        boolean powerCascade = false;
        if (level.getBlockEntity(genPos) instanceof ComplexGeneratorBlockEntity gen) {
            player.setPos(Vec3.atCenterOf(genPos.relative(rotation.rotate(Direction.NORTH))));
            gen.interact(player, ItemStack.EMPTY);
            boolean needParts = !gen.running() && gen.fuses() == 0 && !gen.fueled();
            ItemStack fuses = new ItemStack(WItems.POWER_FUSE.get(), 2);
            ItemStack fuel = new ItemStack(WItems.FUEL_CANISTER.get(), 1);
            gen.interact(player, fuses);
            gen.interact(player, fuses);
            gen.interact(player, fuel);
            boolean prepped = gen.fuses() == 2 && gen.fueled() && fuses.isEmpty() && fuel.isEmpty()
                    && level.getBlockState(genPos).getValue(ComplexGeneratorBlock.STAGE) == 2;
            gen.interact(player, ItemStack.EMPTY);
            boolean started = gen.running() && level.getBlockState(genPos).getValue(ComplexGeneratorBlock.STAGE) == 3;
            for (int t = 0; t < 16; t++) ComplexGeneratorBlockEntity.tickServer(level, genPos, level.getBlockState(genPos), gen);
            boolean sec1 = level.getBlockState(lamp1).getValue(ComplexLampBlock.LIT)
                    && !level.getBlockState(lamp2).getValue(ComplexLampBlock.LIT)
                    && !level.getBlockState(armDoorPos).getValue(BlastDoorBlock.OPEN);
            for (int t = 0; t < 20; t++) ComplexGeneratorBlockEntity.tickServer(level, genPos, level.getBlockState(genPos), gen);
            boolean sec2 = level.getBlockState(lamp2).getValue(ComplexLampBlock.LIT)
                    && !level.getBlockState(lamp3).getValue(ComplexLampBlock.LIT);
            for (int t = 0; t < 20; t++) ComplexGeneratorBlockEntity.tickServer(level, genPos, level.getBlockState(genPos), gen);
            boolean sec3 = level.getBlockState(lamp3).getValue(ComplexLampBlock.LIT)
                    && level.getBlockState(rackPos).getValue(ServerRackBlock.POWERED)
                    && level.getBlockState(srvTermPos).getValue(ComplexTerminalBlock.POWERED)
                    && level.getBlockState(armDoorPos).getValue(BlastDoorBlock.OPEN)
                    && level.getBlockState(srvDoorPos).getValue(BlastDoorBlock.OPEN)
                    && !level.getBlockState(cmdDoorPos).getValue(BlastDoorBlock.OPEN);
            for (int t = 0; t < 20; t++) ComplexGeneratorBlockEntity.tickServer(level, genPos, level.getBlockState(genPos), gen);
            boolean sec4 = level.getBlockState(lamp4).getValue(ComplexLampBlock.LIT)
                    && level.getBlockState(cmdTermPos).getValue(ComplexTerminalBlock.POWERED)
                    && level.getBlockState(cmdDoorPos).getValue(BlastDoorBlock.OPEN);
            powerCascade = needParts && prepped && started && sec1 && sec2 && sec3 && sec4;
        }

        // Терминалы и сейфы: неверный код отклоняется, верный открывает сейф и выдаёт лут.
        boolean terminalsAndSafes = false;
        if (level.getBlockEntity(srvTermPos) instanceof ComplexTerminalBlockEntity srvTerm
                && level.getBlockEntity(cmdTermPos) instanceof ComplexTerminalBlockEntity cmdTerm
                && level.getBlockEntity(armorySafePos) instanceof ComplexSafeBlockEntity armSafe
                && level.getBlockEntity(cmdSafePos) instanceof ComplexSafeBlockEntity cmdSafe) {
            ItemStack prevMain = player.getMainHandItem();
            ItemStack map = new ItemStack(WItems.RECON_MAP.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, map);
            player.setPos(Vec3.atCenterOf(srvTermPos));
            level.getBlockState(srvTermPos).useWithoutItem(level, player,
                    new BlockHitResult(Vec3.atCenterOf(srvTermPos), Direction.UP, srvTermPos, false));
            player.setPos(Vec3.atCenterOf(cmdTermPos));
            level.getBlockState(cmdTermPos).useWithoutItem(level, player,
                    new BlockHitResult(Vec3.atCenterOf(cmdTermPos), Direction.UP, cmdTermPos, false));
            boolean intelSynced = ReconIntel.received(map, cmdTermPos);
            player.setItemInHand(InteractionHand.MAIN_HAND, prevMain);

            String armPin = srvTerm.safeCode();
            String cmdPin = cmdTerm.safeCode();
            player.setPos(Vec3.atCenterOf(armorySafePos));
            boolean wrongRejected = !armSafe.tryUnlock(player, "0000") && armSafe.locked()
                    && !armSafe.canTakeItem(armSafe, 0, ItemStack.EMPTY);
            boolean alarm = false;
            String alarmDetail = "";
            int guards = 0;
            if (level.getBlockEntity(genPos) instanceof ComplexGeneratorBlockEntity gen) {
                // Неверный код: красный свет и сирена, через положенное время всё гаснет.
                boolean raised = gen.alarmed() && level.getBlockState(lamp1).getValue(ComplexLampBlock.ALARM)
                        && level.getBlockState(lamp4).getValue(ComplexLampBlock.ALARM);
                // Охрана появляется только в активных чанках, поэтому сначала будим весь комплекс.
                var area = gen.area();
                var corners = List.of(BlockPos.containing(area.minX, area.minY, area.minZ), BlockPos.containing(area.maxX, area.minY, area.minZ),
                        BlockPos.containing(area.minX, area.minY, area.maxZ), BlockPos.containing(area.maxX, area.minY, area.maxZ));
                var middle = new net.minecraft.world.level.ChunkPos(BlockPos.containing(area.getCenter()));
                level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.FORCED, middle, 5, middle);
                long deadline = System.nanoTime() + 20_000_000_000L;
                level.getServer().managedBlock(() -> System.nanoTime() > deadline
                        || corners.stream().allMatch(level::isPositionEntityTicking));
                guards = warstuff.block.ComplexThreat.release(level, gen.area(), armorySafePos, 3, true, List.of(player));
                var wave = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, gen.area().inflate(2),
                        mob -> mob.getTags().contains(warstuff.block.ComplexThreat.TAG));
                boolean armed = wave.size() == guards && wave.stream().allMatch(mob ->
                        mob.getItemBySlot(EquipmentSlot.HEAD).is(WItems.WF_HELMET.get())
                                && mob.distanceToSqr(player) >= 64);
                wave.forEach(Entity::discard);
                level.getChunkSource().removeRegionTicket(net.minecraft.server.level.TicketType.FORCED, middle, 5, middle);
                for (int t = 0; t < WConfig.alarmTicks(); t++) {
                    ComplexGeneratorBlockEntity.tickServer(level, genPos, level.getBlockState(genPos), gen);
                }
                alarmDetail = ", raised=" + raised + ", armed=" + armed + ", ended=" + !gen.alarmed();
                alarm = raised && armed && guards > 0 && !gen.alarmed()
                        && !level.getBlockState(lamp1).getValue(ComplexLampBlock.ALARM)
                        && !level.getBlockState(lamp4).getValue(ComplexLampBlock.ALARM);
            }
            System.out.println("WARSTUFF-AUDIT smoke complex_alarm " + alarm + " (guards=" + guards + alarmDetail + ")");
            boolean armOpened = armSafe.tryUnlock(player, armPin) && !armSafe.locked()
                    && level.getBlockState(armorySafePos).getValue(ComplexSafeBlock.UNLOCKED);
            armSafe.unpackLootTable(player);
            boolean armHasLoot = false;
            for (int i = 0; i < armSafe.getContainerSize(); i++) {
                if (!armSafe.getItem(i).isEmpty()) armHasLoot = true;
            }
            player.setPos(Vec3.atCenterOf(cmdSafePos));
            boolean cmdOpened = cmdSafe.tryUnlock(player, cmdPin) && !cmdSafe.locked()
                    && level.getBlockState(cmdSafePos).getValue(ComplexSafeBlock.UNLOCKED);
            cmdSafe.unpackLootTable(player);
            int cmdDiamonds = 0;
            boolean hasClassified = false;
            for (int i = 0; i < cmdSafe.getContainerSize(); i++) {
                ItemStack st = cmdSafe.getItem(i);
                if (st.is(Items.DIAMOND)) cmdDiamonds += st.getCount();
                if (st.is(WItems.PAPERS.get(Sheet.REPORT).get())) hasClassified = true;
            }
            // Проверка сохранения состояния сейфа и генератора через NBT (перезапуск сервера).
            CompoundTag safeTag = armSafe.saveWithoutMetadata(level.registryAccess());
            ComplexSafeBlockEntity restoredSafe = new ComplexSafeBlockEntity(armorySafePos, level.getBlockState(armorySafePos));
            restoredSafe.loadWithComponents(safeTag, level.registryAccess());
            boolean persisted = !restoredSafe.locked() && restoredSafe.code().equals(armPin);
            terminalsAndSafes = intelSynced && wrongRejected && armOpened && armHasLoot
                    && cmdOpened && cmdDiamonds >= 2 && hasClassified && persisted;
        }

        // Выключение генератора: все секции гаснут, а аварийный выход остаётся проходимым!
        boolean shutdownAndExit = false;
        if (level.getBlockEntity(genPos) instanceof ComplexGeneratorBlockEntity gen) {
            gen.interact(player, ItemStack.EMPTY);
            for (int t = 0; t < 40; t++) ComplexGeneratorBlockEntity.tickServer(level, genPos, level.getBlockState(genPos), gen);
            boolean off = !gen.running() && gen.activeSection() == 0
                    && !level.getBlockState(lamp1).getValue(ComplexLampBlock.LIT)
                    && !level.getBlockState(lamp4).getValue(ComplexLampBlock.LIT)
                    && !level.getBlockState(armDoorPos).getValue(BlastDoorBlock.OPEN)
                    && !level.getBlockState(cmdDoorPos).getValue(BlastDoorBlock.OPEN);
            boolean exitClear = level.getBlockState(origin.offset(new BlockPos(-6, UndergroundComplexFeature.FLOOR2 + 1, 8).rotate(rotation))).isAir()
                    && level.getBlockState(exitHatch).is(Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR)
                    && level.getBlockState(exitHatch.above()).isAir()
                    && level.getBlockState(exitBase).is(Blocks.LADDER);
            shutdownAndExit = off && exitClear;

            // Топливо расходуется только на ходу, пустой бак глушит генератор, канистра возвращает ход.
            int left = gen.fuelTicks();
            for (int t = 0; t < 40; t++) ComplexGeneratorBlockEntity.tickServer(level, genPos, level.getBlockState(genPos), gen);
            boolean idle = left > 0 && left < WConfig.fuelTicks() && gen.fuelTicks() == left;
            gen.interact(player, ItemStack.EMPTY);
            for (int t = 0; t < left; t++) ComplexGeneratorBlockEntity.tickServer(level, genPos, level.getBlockState(genPos), gen);
            for (int t = 0; t < 40; t++) ComplexGeneratorBlockEntity.tickServer(level, genPos, level.getBlockState(genPos), gen);
            boolean dry = !gen.running() && !gen.fueled() && gen.fuelTicks() == 0
                    && !level.getBlockState(lamp1).getValue(ComplexLampBlock.LIT)
                    && !level.getBlockState(armDoorPos).getValue(BlastDoorBlock.OPEN);
            gen.interact(player, new ItemStack(WItems.FUEL_CANISTER.get()));
            boolean refilled = gen.fueled() && gen.fuelTicks() == WConfig.fuelTicks();
            System.out.println("WARSTUFF-AUDIT smoke generator_fuel " + (idle && dry && refilled)
                    + " (idle=" + idle + ", dry=" + dry + ", refilled=" + refilled + ")");
        }

        boolean ok = rooms && supplies && unpowered && doorLockedOutside && doorOverrideInside
                && powerCascade && terminalsAndSafes && shutdownAndExit;
        System.out.println("WARSTUFF-AUDIT smoke secret_complex " + ok
                + " (rooms=" + rooms + ", supplies=" + supplies + ", unpowered=" + unpowered
                + ", doorLock=" + doorLockedOutside + ", doorOverride=" + doorOverrideInside
                + ", cascade=" + powerCascade + ", terminalsSafes=" + terminalsAndSafes
                + ", shutdownExit=" + shutdownAndExit + ")");
    }

    /**
     * Полная проверка яруса B3 «Зона заражения» (4.1.0):
     * лаборатория с бочками, герметичность санпропускника, газоанализатор через стены,
     * урон без защиты, иммунитет в противогазе+костюме и расход фильтра, сохранение
     * защиты пустого противогаза от дыма/вспышки, замена фильтра, антидот и герметизация лентой.
     */
    private static void okHazardZone(BlockPos origin, Rotation rotation) {
        FakePlayer player = fakePlayer();
        boolean prevCreative = player.getAbilities().instabuild;
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        player.removeAllEffects();
        player.getPersistentData().remove("warstuff_antidote_until");
        player.getPersistentData().remove("warstuff_gas_drain_tick");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);

        try {
            BlockPos hatchPos = origin.offset(UndergroundComplexFeature.LAB_HATCH_POS.rotate(rotation));
            BlockPos airlockDoor = origin.offset(UndergroundComplexFeature.LAB_AIRLOCK_DOOR_POS.rotate(rotation));
            BlockPos prepPos = origin.offset(UndergroundComplexFeature.LAB_PREP_POS.rotate(rotation));
            BlockPos lockerPos = origin.offset(UndergroundComplexFeature.LAB_LOCKER_POS.rotate(rotation));
            BlockPos cratePos = origin.offset(UndergroundComplexFeature.LAB_CRATE_POS.rotate(rotation));
            BlockPos b1 = origin.offset(UndergroundComplexFeature.LAB_BARREL_1.rotate(rotation));
            BlockPos b2 = origin.offset(UndergroundComplexFeature.LAB_BARREL_2.rotate(rotation));
            BlockPos b3 = origin.offset(UndergroundComplexFeature.LAB_BARREL_3.rotate(rotation));
            BlockPos b4 = origin.offset(UndergroundComplexFeature.LAB_BARREL_4.rotate(rotation));
            BlockPos bSealed = origin.offset(UndergroundComplexFeature.LAB_BARREL_SEALED.rotate(rotation));

            boolean labRooms = level.getBlockState(hatchPos).is(Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR)
                    && level.getBlockState(hatchPos.below()).is(Blocks.LADDER)
                    && level.getBlockState(airlockDoor).is(Blocks.IRON_DOOR)
                    && level.getBlockState(b1).is(WBlocks.HAZARD_BARREL.get())
                    && level.getBlockState(b1).getValue(HazardBarrelBlock.LEAKING)
                    && level.getBlockState(b2).is(WBlocks.HAZARD_BARREL.get())
                    && level.getBlockState(b2).getValue(HazardBarrelBlock.LEAKING)
                    && level.getBlockState(b3).is(WBlocks.HAZARD_BARREL.get())
                    && level.getBlockState(b3).getValue(HazardBarrelBlock.LEAKING)
                    && level.getBlockState(b4).is(WBlocks.HAZARD_BARREL.get())
                    && level.getBlockState(b4).getValue(HazardBarrelBlock.LEAKING)
                    && level.getBlockState(bSealed).is(WBlocks.HAZARD_BARREL.get())
                    && !level.getBlockState(bSealed).getValue(HazardBarrelBlock.LEAKING);

            var prepLoot = unlockedCrateLoot(prepPos, rotation.rotate(Direction.WEST),
                    Style.MEDICAL, UndergroundComplexFeature.LAB_PREP_LOOT);
            var lockerLoot = unlockedCrateLoot(lockerPos, rotation.rotate(Direction.EAST),
                    Style.STORAGE, UndergroundComplexFeature.LAB_LOCKER_LOOT);
            var crateLoot = unlockedCrateLoot(cratePos, rotation.rotate(Direction.EAST),
                    Style.SIGNALS, UndergroundComplexFeature.LAB_CRATE_LOOT);
            boolean labLoot = prepLoot.getOrDefault(WItems.GAS_ANALYZER.get(), 0) == 1
                    && prepLoot.getOrDefault(WItems.GAS_FILTER.get(), 0) >= 1
                    && prepLoot.getOrDefault(WItems.ANTIDOTE.get(), 0) >= 1
                    && prepLoot.getOrDefault(WItems.HAZARD_TAPE.get(), 0) >= 1
                    && lockerLoot.getOrDefault(WItems.HAZMAT_BODY.get(), 0) == 1
                    && lockerLoot.getOrDefault(WItems.HAZMAT_LEGS.get(), 0) == 1
                    && lockerLoot.getOrDefault(WItems.HAZMAT_BOOTS.get(), 0) == 1
                    && !crateLoot.isEmpty();

            // 1. Герметичность санпропускника B3: реальное стекло WHAZARDGLASS блокирует газ на дистанции 2 блока!
            BlockPos probeBarrel = origin.offset(new BlockPos(6, UndergroundComplexFeature.FLOOR3 + 1, 4).rotate(rotation));
            BlockPos behindGlass = origin.offset(new BlockPos(6, UndergroundComplexFeature.FLOOR3 + 1, 6).rotate(rotation));
            BlockState prevProbe = level.getBlockState(probeBarrel);
            level.setBlock(probeBarrel, WBlocks.HAZARD_BARREL.get().defaultBlockState()
                    .setValue(HazardBarrelBlock.LEAKING, true), Block.UPDATE_ALL);
            player.setPos(behindGlass.getX() + 0.5, behindGlass.getY(), behindGlass.getZ() + 0.5);
            player.removeAllEffects();
            boolean airlockSafe = !HazardBarrelBlockEntity.exposeEntity(level, probeBarrel, player)
                    && !player.hasEffect(WEffects.TOXIC_GAS)
                    && !player.hasEffect(MobEffects.CONFUSION);
            level.setBlock(probeBarrel, prevProbe, Block.UPDATE_ALL);

            // 2. Газоанализатор: засекает утечку через закрытый шлюз и поднимает hazard_detect.
            BlockPos airlockStand = origin.offset(new BlockPos(3, UndergroundComplexFeature.FLOOR3 + 1, 6).rotate(rotation));
            player.setPos(airlockStand.getX() + 0.5, airlockStand.getY(), airlockStand.getZ() + 0.5);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WItems.GAS_ANALYZER.get()));
            var reading = GasAnalyzerItem.scan(level, player.blockPosition());
            float propVal = GasAnalyzerItem.propertyValue(level, player.blockPosition());
            player.getCooldowns().removeCooldown(WItems.GAS_ANALYZER.get());
            WItems.GAS_ANALYZER.get().use(level, player, InteractionHand.MAIN_HAND);
            boolean analyzerOk = reading.level() >= 2 && propVal >= 0.70F && WTriggers.fired("hazard_detect") > 0;

            // 3. Проверка живого AABB-поиска exposeNearby в тикающем спавн-чанке:
            // открытый зомби получает TOXIC_GAS (amp 1) + тошноту + урон, а зомби за WHAZARDGLASS защищён!
            BlockPos aabbPad = platform(nearSpawn(12, 16));
            BlockPos aabbBarrel = aabbPad.above();
            level.setBlock(aabbBarrel, WBlocks.HAZARD_BARREL.get().defaultBlockState()
                    .setValue(HazardBarrelBlock.LEAKING, true), Block.UPDATE_ALL);
            level.setBlock(aabbBarrel.west(), WBlocks.WHAZARDGLASS.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(aabbBarrel.west().above(), WBlocks.WHAZARDGLASS.get().defaultBlockState(), Block.UPDATE_ALL);
            Zombie exposed = new Zombie(EntityType.ZOMBIE, level);
            exposed.setPos(aabbBarrel.getX() + 2.5, aabbBarrel.getY(), aabbBarrel.getZ() + 0.5);
            level.addFreshEntity(exposed);
            Zombie shielded = new Zombie(EntityType.ZOMBIE, level);
            shielded.setPos(aabbBarrel.getX() - 1.5, aabbBarrel.getY(), aabbBarrel.getZ() + 0.5);
            level.addFreshEntity(shielded);
            float hpBefore = exposed.getHealth();
            HazardBarrelBlockEntity.exposeNearby(level, aabbBarrel);
            var toxicInst = exposed.getEffect(WEffects.TOXIC_GAS);
            boolean gotGas = toxicInst != null && toxicInst.getAmplifier() == 1
                    && exposed.hasEffect(MobEffects.CONFUSION)
                    && !shielded.hasEffect(WEffects.TOXIC_GAS);
            WEffects.TOXIC_GAS.value().applyEffectTick(exposed, 1);
            boolean tookDamage = exposed.getHealth() < hpBefore;
            exposed.discard();
            shielded.discard();
            level.removeBlock(aabbBarrel, false);
            level.removeBlock(aabbBarrel.west(), false);
            level.removeBlock(aabbBarrel.west().above(), false);

            // 4. Полная защита в B3: Противогаз (с активным фильтром) + полный Костюм химзащиты = 100% иммунитет + расход фильтра + hazard_suited!
            BlockPos inCloud = origin.offset(new BlockPos(1, UndergroundComplexFeature.FLOOR3 + 1, 2).rotate(rotation));
            ItemStack mask = new ItemStack(WItems.GAS_MASK.get());
            player.setItemSlot(EquipmentSlot.HEAD, mask);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(WItems.HAZMAT_BODY.get()));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(WItems.HAZMAT_LEGS.get()));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(WItems.HAZMAT_BOOTS.get()));
            player.removeAllEffects();
            player.getPersistentData().putLong("warstuff_gas_drain_tick", level.getGameTime() - 25L);
            player.setPos(inCloud.getX() + 0.5, inCloud.getY(), inCloud.getZ() + 0.5);
            boolean fullSuitOk = HazardBarrelBlockEntity.exposeEntity(level, b3, player)
                    && HazmatArmorItem.isFullSuit(player)
                    && WArmorSets.wornBy(player) == WArmorSets.SetType.NONE
                    && !player.hasEffect(WEffects.TOXIC_GAS)
                    && !player.hasEffect(MobEffects.CONFUSION)
                    && wGasMaskItem.filterCharge(mask) == wGasMaskItem.FILTER_CAPACITY - 1
                    && WTriggers.fired("hazard_suited") > 0;

            // 5. Разряженный фильтр (0 сек): в газе лаборатории НЕ защищает, НО вне лаборатории защищает от дыма и флешбанга!
            wGasMaskItem.setFilterCharge(mask, 0);
            player.removeAllEffects();
            HazardBarrelBlockEntity.exposeEntity(level, b3, player);
            boolean emptyFailsGas = !wGasMaskItem.hasActiveFilter(player)
                    && wGasMaskItem.isWornBy(player)
                    && player.hasEffect(WEffects.TOXIC_GAS)
                    && player.hasEffect(MobEffects.CONFUSION);

            // Проверка сохранения защиты противогаза с пустым фильтром от дыма и флешбанга вне лаборатории!
            BlockPos legacyPad = platform(nearSpawn(12, 10));
            EntitySmokeGrenade legacySmoke = new EntitySmokeGrenade(level, fakePlayer(),
                    ((wThrowable) WItems.SMOKE_GRENADE.get()).stats());
            legacySmoke.setPos(legacyPad.getX() + 0.5, legacyPad.getY() + 1.0, legacyPad.getZ() + 0.5);
            level.addFreshEntity(legacySmoke);
            ArmorStand emptyMaskStand = new ArmorStand(EntityType.ARMOR_STAND, level);
            emptyMaskStand.setPos(legacyPad.getX() + 1.5, legacyPad.getY() + 1.0, legacyPad.getZ() + 0.5);
            ItemStack emptyMaskCopy = new ItemStack(WItems.GAS_MASK.get());
            wGasMaskItem.setFilterCharge(emptyMaskCopy, 0);
            emptyMaskStand.setItemSlot(EquipmentSlot.HEAD, emptyMaskCopy);
            level.addFreshEntity(emptyMaskStand);
            for (int i = 0; i < 75; i++) legacySmoke.tick();
            boolean legacySmokeSafe = !emptyMaskStand.hasEffect(MobEffects.BLINDNESS)
                    && !emptyMaskStand.hasEffect(WEffects.SMOKED);
            legacySmoke.discard();
            EntityFlashbang legacyFlash = new EntityFlashbang(level, fakePlayer(),
                    ((wThrowable) WItems.FLASHBANG.get()).stats());
            legacyFlash.setPos(legacyPad.getX() + 0.5, legacyPad.getY() + 1.0, legacyPad.getZ() + 0.5);
            legacyFlash.setDeltaMovement(0.0, 0.0, 0.0);
            level.addFreshEntity(legacyFlash);
            for (int i = 0; i < 60 && !legacyFlash.isRemoved(); i++) legacyFlash.tick();
            boolean legacyFlashSafe = !emptyMaskStand.hasEffect(MobEffects.BLINDNESS);
            legacyFlash.discard();
            emptyMaskStand.discard();

            // 6. Замена фильтра: ПКМ фильтром при надетом противогазе восстанавливает 180 сек и тратит 1 фильтр.
            ItemStack filters = new ItemStack(WItems.GAS_FILTER.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, filters);
            WItems.GAS_FILTER.get().use(level, player, InteractionHand.MAIN_HAND);
            boolean filterSwapOk = wGasMaskItem.filterCharge(mask) == wGasMaskItem.FILTER_CAPACITY
                    && filters.getCount() == 1;

            // 7. Антидот: снимает TOXIC_GAS/POISON/CONFUSION, даёт 20 с иммунитета даже без брони и поднимает hazard_antidote.
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            player.addEffect(new MobEffectInstance(WEffects.TOXIC_GAS, 100, 1));
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
            ItemStack antidotes = new ItemStack(WItems.ANTIDOTE.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, antidotes);
            player.getCooldowns().removeCooldown(WItems.ANTIDOTE.get());
            WItems.ANTIDOTE.get().use(level, player, InteractionHand.MAIN_HAND);
            boolean cured = !player.hasEffect(WEffects.TOXIC_GAS)
                    && !player.hasEffect(MobEffects.POISON)
                    && !player.hasEffect(MobEffects.CONFUSION)
                    && player.hasEffect(MobEffects.ABSORPTION)
                    && AntidoteItem.isImmune(player)
                    && antidotes.getCount() == 1
                    && WTriggers.fired("hazard_antidote") > 0;
            HazardBarrelBlockEntity.exposeEntity(level, b3, player);
            boolean antidoteImmune = cured && !player.hasEffect(WEffects.TOXIC_GAS);
            player.getPersistentData().remove("warstuff_antidote_until");

            // 8. Герметизация бочки сигнальной лентой останавливает утечку.
            ItemStack tape = new ItemStack(WItems.HAZARD_TAPE.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, tape);
            level.getBlockState(b3).useItemOn(tape, level, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(b3), Direction.UP, b3, false));
            boolean sealedState = !level.getBlockState(b3).getValue(HazardBarrelBlock.LEAKING)
                    && tape.getCount() == 1;
            player.removeAllEffects();
            boolean sealedSafe = sealedState
                    && !HazardBarrelBlockEntity.exposeEntity(level, b3, player)
                    && !player.hasEffect(WEffects.TOXIC_GAS);

            // 9. Тултипы 4.1.0 + сохранённые старые строки противогаза.
            boolean tooltipsOk = hasAll(tooltipKeys(new ItemStack(WItems.GAS_MASK.get())),
                            wGasMaskItem.SMOKE_KEY, wGasMaskItem.FLASH_KEY, wGasMaskItem.SLOT_KEY,
                            wGasMaskItem.FILTER_KEY, wGasMaskItem.FILTER_SWAP_KEY)
                    && hasAll(tooltipKeys(new ItemStack(WItems.GAS_FILTER.get())), GasFilterItem.TOOLTIP_KEY)
                    && hasAll(tooltipKeys(new ItemStack(WItems.GAS_ANALYZER.get())), GasAnalyzerItem.TOOLTIP_KEY)
                    && hasAll(tooltipKeys(new ItemStack(WItems.ANTIDOTE.get())), AntidoteItem.TOOLTIP_KEY)
                    && hasAll(tooltipKeys(new ItemStack(WItems.HAZMAT_BODY.get())), HazmatArmorItem.TOOLTIP_KEY)
                    && hasAll(tooltipKeys(new ItemStack(WItems.HAZMAT_LEGS.get())), HazmatArmorItem.TOOLTIP_KEY)
                    && hasAll(tooltipKeys(new ItemStack(WItems.HAZMAT_BOOTS.get())), HazmatArmorItem.TOOLTIP_KEY);

            boolean ok = labRooms && labLoot && airlockSafe && analyzerOk && gotGas && tookDamage
                    && fullSuitOk && emptyFailsGas && legacySmokeSafe && legacyFlashSafe
                    && filterSwapOk && antidoteImmune && sealedSafe && tooltipsOk;
            System.out.println("WARSTUFF-AUDIT smoke hazard_zone " + ok
                    + " (labRooms=" + labRooms + ", labLoot=" + labLoot + ", airlockSafe=" + airlockSafe
                    + ", analyzer=" + analyzerOk + ", exposed=" + (gotGas && tookDamage)
                    + ", fullSuit=" + fullSuitOk + ", emptyFailsGas=" + emptyFailsGas
                    + ", legacySmokeFlash=" + (legacySmokeSafe && legacyFlashSafe)
                    + ", filterSwap=" + filterSwapOk + ", antidote=" + antidoteImmune
                    + ", sealed=" + sealedSafe + ", tooltips=" + tooltipsOk + ")");
        } finally {
            player.getAbilities().instabuild = prevCreative;
            player.removeAllEffects();
            player.getPersistentData().remove("warstuff_antidote_until");
            player.getPersistentData().remove("warstuff_gas_drain_tick");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        }
    }

    private static void checkFieldRadio(BlockPos hatch) {
        FakePlayer player = fakePlayer();
        ItemStack previous = player.getOffhandItem();
        var position = player.position();
        ItemStack stack = new ItemStack(WItems.FIELD_RADIO.get());
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        boolean fresh = FieldRadioItem.read(stack, level).equals(FieldRadioItem.Reading.EMPTY);
        boolean tiers = true;
        int expected = 0;
        for (int distance : new int[]{513, 512, 224, 112, 48, 16}) {
            tiers &= FieldRadioItem.measure(hatch.east(distance), hatch).strength() == expected++;
        }
        player.setPos(hatch.east(90).getCenter());
        stack.getItem().use(level, player, InteractionHand.OFF_HAND);
        var reading = FieldRadioItem.read(stack.copy(), level);
        boolean bearing = reading.strength() == 3 && reading.sector(0) == 2 && reading.sector(90) == 0;
        player.setPos(hatch.getCenter());
        stack.getItem().use(level, player, InteractionHand.OFF_HAND);
        boolean cooldown = reading.equals(FieldRadioItem.read(stack, level));
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        boolean dimension = nether == null || FieldRadioItem.read(stack, nether).equals(FieldRadioItem.Reading.EMPTY);
        player.getCooldowns().removeCooldown(stack.getItem());
        stack.getItem().use(level, player, InteractionHand.OFF_HAND);
        boolean near = FieldRadioItem.read(stack, level).equals(new FieldRadioItem.Reading(5, 0));
        player.getCooldowns().removeCooldown(stack.getItem());
        player.setPos(hatch.east(600).getCenter());
        stack.getItem().use(level, player, InteractionHand.OFF_HAND);
        boolean miss = FieldRadioItem.read(stack, level).equals(new FieldRadioItem.Reading(0, 0));
        player.getCooldowns().removeCooldown(stack.getItem());
        player.setPos(position);
        player.setItemInHand(InteractionHand.OFF_HAND, previous);
        System.out.println("WARSTUFF-AUDIT smoke field_radio " + (fresh && tiers && bearing && cooldown && dimension && near && miss)
                + " (fresh=" + fresh + ", tiers=" + tiers + ", bearing=" + bearing + ", cooldown=" + cooldown
                + ", dimension=" + dimension + ", near=" + near + ", miss=" + miss + ")");
    }

    private static void checkReconIntel() {
        boolean ok = true;
        ItemStack map = new ItemStack(WItems.RECON_MAP.get());

        ok &= ReconIntel.read(map).isEmpty();
        ok &= ReconIntel.progress(map) == 0;

        ok &= !ReconIntel.hint(map, ReconNotes.Kind.PIN, 100, 200);
        ok &= !ReconIntel.hint(map, ReconNotes.Kind.SIGHT, 100, 200);
        ok &= ReconIntel.read(map).isEmpty();

        ok &= ReconIntel.hint(map, ReconNotes.Kind.CAMP, 100, 200);
        ok &= ReconIntel.read(map).size() == 1;
        ok &= ReconIntel.read(map).get(0).x() == ReconIntel.center(100);
        ok &= ReconIntel.read(map).get(0).z() == ReconIntel.center(200);
        ok &= !ReconIntel.hint(map, ReconNotes.Kind.CAMP, 115, 217);
        ok &= ReconIntel.read(map).size() == 1;

        ok &= ReconIntel.hint(map, ReconNotes.Kind.CAMP, 500, 500);
        ok &= ReconIntel.read(map).size() == 2;

        ok &= ReconNotes.add(map, ReconNotes.Kind.CAMP, 100, 200);
        ok &= ReconIntel.progress(map) == 1;

        ok &= !ReconIntel.hint(map, ReconNotes.Kind.CAMP, 100, 200);
        ok &= !ReconIntel.hint(map, ReconNotes.Kind.CAMP, 105, 205);

        ok &= ReconIntel.hint(map, ReconNotes.Kind.BUNKER, 100, 200);
        ok &= ReconIntel.read(map).size() == 3;
        ok &= ReconIntel.progress(map) == 1;

        ok &= ReconIntel.clear(map, ReconNotes.Kind.CAMP, 100, 200);
        ok &= !ReconIntel.clear(map, ReconNotes.Kind.CAMP, 100, 200);
        ok &= ReconIntel.read(map).size() == 2;

        ok &= !ReconIntel.hint(map, ReconNotes.Kind.CAMP, 100, 200);

        ItemStack small = new ItemStack(WItems.RECON_MAP.get());
        for (int i = 0; i < 40; i++) {
            ReconIntel.hint(small, ReconNotes.Kind.SUPPLY, i * 200, i * 200);
        }
        ok &= ReconIntel.read(small).size() == 32;
        var dropMap = small.copy();
        var zone = new ReconIntel.Lead(ReconNotes.Kind.DROP, -224, 352);
        ok &= ReconIntel.intercept(dropMap, BlockPos.ZERO, zone)
                && !ReconIntel.intercept(dropMap, BlockPos.ZERO, zone)
                && ReconIntel.read(dropMap.copy()).size() == 33
                && ReconIntel.clear(dropMap, zone.kind(), -220, 350)
                && ReconNotes.add(dropMap, zone.kind(), -220, 350)
                && ReconIntel.progress(dropMap) == 0 && ReconIntel.read(dropMap).equals(ReconIntel.read(small));

        ItemStack untagged = new ItemStack(WItems.RECON_MAP.get());
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, untagged, t -> t.putString("ws_unrelated", "keepme"));
        ReconIntel.hint(untagged, ReconNotes.Kind.WRECK, 1000, 1000);
        CompoundTag readBack = untagged.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
        ok &= readBack.contains("ws_unrelated");
        ok &= "keepme".equals(readBack.getString("ws_unrelated"));
        ok &= ReconIntel.read(untagged).size() == 1;

        ItemStack copy = untagged.copy();
        ReconIntel.hint(copy, ReconNotes.Kind.TOWER, 2000, 2000);
        ok &= ReconIntel.read(untagged).size() == 1; // original untouched
        ok &= ReconIntel.read(copy).size() == 2;

        ItemStack manualOnly = new ItemStack(WItems.RECON_MAP.get());
        ReconIntel.hint(manualOnly, ReconNotes.Kind.MEDICAL, 300, 300);
        ReconNotes.add(manualOnly, ReconNotes.Kind.PIN, 0, 0);
        ReconNotes.add(manualOnly, ReconNotes.Kind.SIGHT, 10, 10);
        int p = ReconIntel.progress(manualOnly);
        ok &= p == 0;

        ok &= !ReconIntel.hint(null, ReconNotes.Kind.CAMP, 0, 0);
        ok &= !ReconIntel.hint(new ItemStack(Items.PAPER), ReconNotes.Kind.CAMP, 0, 0);
        ok &= ReconIntel.read(new ItemStack(Items.PAPER)).isEmpty();
        ok &= ReconIntel.progress(new ItemStack(Items.PAPER)) == 0;

        ok &= ReconNotes.add(map, ReconNotes.Kind.CAMP, -127, -90);
        ok &= ReconIntel.progress(map) == 1;
        ok &= ReconNotes.add(map, ReconNotes.Kind.BASE, -62, -100);
        ok &= ReconIntel.progress(map) == 2;
        int c = ReconIntel.center(-1);
        ok &= c == -32;
        int c2 = ReconIntel.center(64);
        ok &= c2 == 96;
        int c3 = ReconIntel.center(0);
        ok &= c3 == 32;

        System.out.println("WARSTUFF-AUDIT smoke recon_intel " + ok + " (center=" + ReconIntel.center(100) + "," + ReconIntel.center(200) + " leadsOnSmall=" + ReconIntel.read(small).size() + ")");
    }

    private static void checkAssembly() {
        var player = fakePlayer();
        var inv = player.getInventory();
        var snapshot = inv.items.stream().map(ItemStack::copy).toList();
        var offhand = player.getOffhandItem();
        boolean incomplete, complete, repeat;
        try {
            java.util.Collections.fill(inv.items, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            var order = WItems.PAPERS.get(Sheet.ORDER).get();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(order));
            order.use(level, player, InteractionHand.MAIN_HAND);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WItems.PAPERS.get(Sheet.PLAN).get()));
            inv.items.set(22, new ItemStack(WItems.PAPERS.get(Sheet.TOPO).get()));
            inv.items.set(23, new ItemStack(WItems.PAPERS.get(Sheet.TOPO).get()));
            int before = WTriggers.fired("recon_assembled");
            incomplete = !AssemblePayload.assemble(player) && !inv.items.get(22).isEmpty() && !inv.items.get(23).isEmpty()
                    && WTriggers.fired("recon_assembled") == before;
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(WItems.PAPERS.get(Sheet.INTEL).get()));
            complete = AssemblePayload.assemble(player) && player.getMainHandItem().is(WItems.RECON_MAP.get())
                    && inv.items.get(22).isEmpty() && !inv.items.get(23).isEmpty() && player.getOffhandItem().isEmpty();
            repeat = !AssemblePayload.assemble(player) && WTriggers.fired("recon_assembled") == before + 1;
        } finally {
            for (int slot = 0; slot < snapshot.size(); slot++) inv.items.set(slot, snapshot.get(slot));
            player.setItemInHand(InteractionHand.OFF_HAND, offhand);
        }
        System.out.println("WARSTUFF-AUDIT smoke recon_assembly " + (incomplete && complete && repeat)
                + " (incomplete=" + incomplete + ", complete=" + complete + ", repeat=" + repeat + ")");
    }

    private static void smokeReconNotes() {
        boolean ok = true;
        ItemStack a = new ItemStack(WItems.RECON_MAP.get());
        ItemStack b = a.copy();

        ok &= ReconNotes.read(a).isEmpty();

        ok &= ReconNotes.add(a, ReconNotes.Kind.CAMP, -1234, -5678);
        ok &= ReconNotes.add(a, ReconNotes.Kind.BUNKER, 100, 200);
        ok &= !ReconNotes.add(a, ReconNotes.Kind.CAMP, -1234, -5675);
        ok &= ReconNotes.add(a, ReconNotes.Kind.TOWER, -1234, -5678);
        ok &= ReconNotes.add(a, ReconNotes.Kind.PIN, 10, 10);
        ok &= !ReconNotes.add(a, ReconNotes.Kind.PIN, 13, 13);
        ok &= !ReconNotes.add(a, ReconNotes.Kind.SIGHT, 12, 8);
        ok &= ReconNotes.add(a, ReconNotes.Kind.SIGHT, 20, 20);

        ok &= ReconNotes.read(b).isEmpty();
        b = a.copy();
        ok &= ReconNotes.read(b).size() == ReconNotes.read(a).size();

        ok &= ReconNotes.remove(a, 11, 9);
        boolean pinStillThere = ReconNotes.read(a).stream()
                .anyMatch(m -> m.kind() == ReconNotes.Kind.PIN);
        ok &= !pinStillThere;
        ok &= !ReconNotes.remove(a, -1234, -5678);
        boolean sightStillThere = ReconNotes.read(a).stream()
                .anyMatch(m -> m.kind() == ReconNotes.Kind.SIGHT);
        ok &= sightStillThere;

        ItemStack cap = new ItemStack(WItems.RECON_MAP.get());
        for (int i = 0; i < 96; i++) {
            ReconNotes.add(cap, ReconNotes.Kind.CAMP, i * 100, 0);
        }
        int before = ReconNotes.read(cap).size();
        ok &= before == 96;
        ok &= !ReconNotes.add(cap, ReconNotes.Kind.CAMP, 99999, 99999);
        ok &= ReconNotes.read(cap).size() == 96;

        ItemStack man = new ItemStack(WItems.RECON_MAP.get());
        for (int i = 0; i < 24; i++) {
            ok &= ReconNotes.add(man, ReconNotes.Kind.PIN, i * 100, 100);
        }
        ok &= ReconNotes.read(man).size() == 24;
        ok &= !ReconNotes.add(man, ReconNotes.Kind.PIN, 99999, 100);

        ok &= ReconNotes.bearing(a) == null;
        ReconNotes.bearing(a, new ReconNotes.Bearing(50, -50, -90, 3));
        var bRead = ReconNotes.bearing(a);
        ok &= bRead != null && bRead.x() == 50 && bRead.z() == -50 && bRead.degrees() == -90 && bRead.strength() == 3;
        ok &= bRead != null && bRead.range(java.util.List.of()) == 112
                && bRead.range(java.util.List.of(new ReconNotes.Mark(ReconNotes.Kind.COMPLEX, 130, -50))) == 80
                && bRead.range(java.util.List.of(new ReconNotes.Mark(ReconNotes.Kind.BUNKER, 130, -50),
                        new ReconNotes.Mark(ReconNotes.Kind.COMPLEX, -30, -50))) == 112;
        ReconNotes.bearing(a, new ReconNotes.Bearing(1, 2, 3, 4));
        var bRead2 = ReconNotes.bearing(a);
        ok &= bRead2 != null && bRead2.x() == 1 && bRead2.strength() == 4;
        ReconNotes.bearing(a, null);
        ok &= ReconNotes.bearing(a) == null;

        ItemStack neg = new ItemStack(WItems.RECON_MAP.get());
        ok &= ReconNotes.add(neg, ReconNotes.Kind.COMPLEX, -2000000, -2000000);
        ok &= ReconNotes.read(neg).stream()
                .anyMatch(m -> m.kind() == ReconNotes.Kind.COMPLEX
                        && m.x() == -2000000 && m.z() == -2000000);

        ok &= ReconNotes.add(cap, ReconNotes.Kind.PIN, 0, 0);
        ok &= ReconNotes.add(man, ReconNotes.Kind.BASE, 0, 0);
        System.out.println("WARSTUFF-AUDIT smoke recon_notes " + ok + " (marks=" + ReconNotes.read(a).size()
                + ", sitesAndPin=" + ReconNotes.read(cap).size() + ", pinsAndBase=" + ReconNotes.read(man).size() + ")");
    }

    private static void checkNightVision() {
        FakePlayer player = fakePlayer();
        var item = WItems.NIGHT_VISION.get();
        ItemStack head = new ItemStack(item);
        ItemStack savedHead = player.getItemBySlot(EquipmentSlot.HEAD);
        ItemStack savedMain = player.getMainHandItem();
        ItemStack savedOff = player.getOffhandItem();
        boolean creative = player.getAbilities().instabuild;
        boolean crouching = player.isShiftKeyDown();
        int tick = player.tickCount;
        try {
            player.getAbilities().instabuild = false;
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, head);
            NightVisionItem.toggle(player);
            boolean slot = !NightVisionItem.isActive(head) && NightVisionItem.charge(head) == NightVisionItem.CAPACITY;
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.HEAD, head);
            NightVisionItem.toggle(player);
            NightVisionItem.toggle(player);
            boolean active = NightVisionItem.isActive(head);
            player.getAbilities().instabuild = true;
            player.tickCount = 20;
            item.inventoryTick(head, level, player, 39, false);
            boolean free = NightVisionItem.charge(head) == NightVisionItem.CAPACITY;
            player.getAbilities().instabuild = false;
            for (int i = 1; i <= 20; i++) {
                player.tickCount = i;
                item.inventoryTick(head, level, player, 39, false);
            }
            boolean drain = NightVisionItem.charge(head) == NightVisionItem.CAPACITY - 1;
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            item.inventoryTick(head, level, player, 0, true);
            boolean removed = !NightVisionItem.isActive(head) && NightVisionItem.charge(head) == NightVisionItem.CAPACITY - 1;
            NightVisionItem.setCharge(head, 1);
            player.setItemSlot(EquipmentSlot.HEAD, head);
            player.getCooldowns().removeCooldown(item);
            NightVisionItem.toggle(player);
            item.inventoryTick(head, level, player, 39, false);
            player.getCooldowns().removeCooldown(item);
            NightVisionItem.toggle(player);
            boolean cutoff = !NightVisionItem.isActive(head) && NightVisionItem.charge(head) == 0;

            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, head);
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.REDSTONE, 3));
            item.use(level, player, InteractionHand.MAIN_HAND);
            boolean refill = NightVisionItem.charge(head) == NightVisionItem.PER_DUST && player.getOffhandItem().getCount() == 2;
            NightVisionItem.setCharge(head, NightVisionItem.CAPACITY - 1);
            item.use(level, player, InteractionHand.MAIN_HAND);
            item.use(level, player, InteractionHand.MAIN_HAND);
            refill &= NightVisionItem.charge(head) == NightVisionItem.CAPACITY && player.getOffhandItem().getCount() == 1;

            var table = level.getServer().reloadableRegistries().getLootTable(UndergroundComplexFeature.WORKSHOP_LOOT);
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, player.position())
                    .create(LootContextParamSets.CHEST);
            int drops = 0;
            for (int seed = 1; seed <= 256; seed++) {
                for (ItemStack stack : table.getRandomItems(params, seed)) {
                    if (stack.is(item)) drops += stack.getCount();
                }
            }
            boolean ok = slot && active && free && drain && removed && cutoff && refill && drops > 20 && drops < 90;
            System.out.println("WARSTUFF-AUDIT smoke night_vision " + ok + " (slot=" + slot + ", active=" + active
                    + ", creative=" + free + ", drain=" + drain + ", removed=" + removed + ", cutoff=" + cutoff
                    + ", refill=" + refill + ", drops=" + drops + "/256)");
        } finally {
            player.tickCount = tick;
            player.setShiftKeyDown(crouching);
            player.getAbilities().instabuild = creative;
            player.getCooldowns().removeCooldown(item);
            player.setItemSlot(EquipmentSlot.HEAD, savedHead);
            player.setItemInHand(InteractionHand.MAIN_HAND, savedMain);
            player.setItemInHand(InteractionHand.OFF_HAND, savedOff);
        }
    }

    private static void checkBackpacks() {
        var player = fakePlayer();
        var pos = nearSpawn(-90, -45).above(4);
        boolean ok = true;
        for (var block : List.of(WBlocks.FOREST_PACK, WBlocks.DESERT_PACK, WBlocks.SNOW_PACK)) {
            var state = block.get().defaultBlockState();
            var pack = block.get().newBlockEntity(pos, state);
            var item = new ItemStack(block.get());
            var shulker = new ItemStack(Blocks.SHULKER_BOX);
            var cargo = new ItemStack(Items.DIAMOND, 13);
            var menu = new BackpackMenu(1, player.getInventory(), pack);
            ok &= player.getEquipmentSlotForItem(item) == EquipmentSlot.CHEST && item.getMaxStackSize() == 1
                    && pack.getContainerSize() == 18 && menu.getRowCount() == 2
                    && !menu.getSlot(0).mayPlace(item) && !menu.getSlot(0).mayPlace(shulker)
                    && !pack.canPlaceItem(0, item) && !pack.canPlaceItem(0, shulker)
                    && menu.getSlot(17).mayPlace(cargo);
            pack.setItem(17, cargo);
            var restored = block.get().newBlockEntity(pos, state);
            restored.loadWithComponents(pack.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            var loot = Block.getDrops(state, level, pos, restored);
            ok &= loot.size() == 1 && loot.getFirst().is(item.getItem());
            if (loot.isEmpty()) continue;
            var placed = block.get().newBlockEntity(pos, state);
            placed.applyComponentsFromItemStack(loot.getFirst());
            ok &= placed.getItem(0).isEmpty() && ItemStack.matches(placed.getItem(17), cargo);
        }
        System.out.println("WARSTUFF-AUDIT smoke backpacks " + ok);
    }

    private static void checkCaseStyles() {
        BlockState base = WBlocks.WSUPPLYCRATE.get().defaultBlockState();
        BlockPos test = nearSpawn(-90, -45).above(3);
        boolean ok = true;
        for (var style : wSupplyCrateBlock.Style.values()) {
            var state = base.setValue(wSupplyCrateBlock.STYLE, style).setValue(wSupplyCrateBlock.OPEN, true)
                    .setValue(wSupplyCrateBlock.FACING, Direction.EAST);
            var drops = Block.getDrops(state, level, test, null);
            ok &= drops.size() == 1 && drops.getFirst().is(WItems.WSUPPLYCRATE.get())
                    && Style.fromStack(drops.getFirst()) == style && drops.getFirst()
                    .getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                            net.minecraft.world.item.component.BlockItemStateProperties.EMPTY)
                    .apply(base).equals(base.setValue(wSupplyCrateBlock.STYLE, style));
        }
        System.out.println("WARSTUFF-AUDIT smoke case_styles " + ok);
    }

    private static void checkBinoculars() {
        FakePlayer player = fakePlayer();
        boolean hands = true;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack previous = player.getItemInHand(hand);
            ItemStack stack = new ItemStack(WItems.BINOCULARS.get());
            try {
                player.setItemInHand(hand, stack);
                stack.getItem().use(level, player, hand);
                hands &= player.isUsingItem() && player.getUsedItemHand() == hand && !player.isScoping()
                        && player.getUseItem() == stack && stack.getUseAnimation() == net.minecraft.world.item.UseAnim.SPYGLASS;
                player.releaseUsingItem();
                hands &= !player.isUsingItem() && stack.getCount() == 1;
            } finally {
                player.stopUsingItem();
                player.setItemInHand(hand, previous);
            }
        }
        boolean zoom = BinocularsItem.zoomMultiplier(0) == 2 && BinocularsItem.zoomMultiplier(99) == 12;
        for (int step = 1; step <= 6; step++) {
            double fov = BinocularsItem.fovForZoom(BinocularsItem.zoomMultiplier(step), 70);
            double ratio = Math.tan(Math.toRadians(35)) / Math.tan(Math.toRadians(fov / 2));
            zoom &= Math.abs(ratio - 2 * step) < 1e-5;
        }
        boolean compass = BinocularsItem.headingFromYaw(-180) == 0 && BinocularsItem.headingFromYaw(-90) == 90
                && BinocularsItem.headingFromYaw(0) == 180 && BinocularsItem.headingFromYaw(90) == 270
                && BinocularsItem.headingFromYaw(540) == 0;
        System.out.println("WARSTUFF-AUDIT smoke binoculars " + (hands && zoom && compass)
                + " (hands=" + hands + ", zoom=" + zoom + ", compass=" + compass + ")");
    }

    private static void checkFlashlight() {
        FakePlayer player = fakePlayer();
        ItemStack main = new ItemStack(WItems.FLASHLIGHT.get());
        ItemStack off = new ItemStack(WItems.FLASHLIGHT.get());
        ItemStack previousMain = player.getMainHandItem();
        ItemStack previousOff = player.getOffhandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, main);
        player.setItemInHand(InteractionHand.OFF_HAND, off);
        boolean offByDefault = !FlashlightItem.isLit(main) && !FlashlightItem.isLit(off);
        main.getItem().use(level, player, InteractionHand.OFF_HAND);
        boolean hands = !FlashlightItem.isLit(main) && FlashlightItem.isLit(off);
        off.getItem().use(level, player, InteractionHand.OFF_HAND);
        boolean toggled = !FlashlightItem.isLit(off);
        player.setItemInHand(InteractionHand.MAIN_HAND, previousMain);
        player.setItemInHand(InteractionHand.OFF_HAND, previousOff);

        BlockPos test = platform(nearSpawn(-100, -90)).above(2);
        BlockState defaultLight = WBlocks.FLASHLIGHT_LIGHT.get().defaultBlockState()
                .setValue(FlashlightLightBlock.CAVE, true);
        level.setBlock(test, defaultLight.setValue(FlashlightLightBlock.EMISSION, 10), Block.UPDATE_CLIENTS);
        BlockState foreground = level.getBlockState(test);
        level.setBlock(test, foreground.setValue(FlashlightLightBlock.EMISSION, 14), Block.UPDATE_CLIENTS);
        BlockState focus = level.getBlockState(test);
        boolean light = defaultLight.getLightEmission(level, test) == 12
                && foreground.getLightEmission(level, test) == 10
                && focus.getLightEmission(level, test) == 14
                && focus.getCollisionShape(level, test).isEmpty();
        focus.tick(level, test, level.getRandom());
        boolean expired = level.getBlockState(test).is(Blocks.CAVE_AIR);
        System.out.println("WARSTUFF-AUDIT smoke flashlight " + (offByDefault && hands && toggled && light && expired)
                + " (switch=" + (offByDefault && toggled) + ", hands=" + hands + ", light=" + light
                + ", expired=" + expired + ")");
    }

    private static boolean countBetween(Map<Item, Integer> contents, Item item, int minimum, int maximum) {
        int count = contents.getOrDefault(item, 0);
        return minimum <= count && count <= maximum;
    }

    private static boolean caseAt(BlockPos pos, Direction facing, Style style) {
        return level.getBlockState(pos).equals(style.facing(facing))
                && level.getBlockEntity(pos) instanceof wSupplyCrateBlockEntity crate && !AirdropLoot.isAirdrop(crate)
                && level.getBlockState(pos.above()).isAir() && level.getBlockState(pos.relative(facing)).isAir()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    private static Map<Item, Integer> unlockedCrateLoot(BlockPos pos, Direction facing, Style style,
            ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot) {
        if (!caseAt(pos, facing, style) || !(level.getBlockEntity(pos) instanceof wSupplyCrateBlockEntity chest)) return Map.of();
        if (chest.locked() || chest.tier() != null || !loot.equals(chest.getLootTable())) return Map.of();
        chest.unpackLootTable(null);
        return chestContents(pos);
    }

    private static Map<Item, Integer> baseChestLoot(BlockPos pos, Direction facing, Style style,
            ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot) {
        if (!caseAt(pos, facing, style) || !(level.getBlockEntity(pos) instanceof wSupplyCrateBlockEntity chest)) return Map.of();
        Tier tier = switch (style) {
            case BARRACKS -> Tier.GREEN;
            case ARMORY -> Tier.YELLOW;
            case WORKSHOP -> Tier.RED;
            default -> null;
        };
        if (tier != chest.tier() || (tier != null && !checkKeycard(chest, tier))) return Map.of();
        if (loot.equals(chest.getLootTable())) {
            chest.unpackLootTable(null);
            return chestContents(pos);
        }
        return Map.of();
    }

    private static boolean checkKeycard(wSupplyCrateBlockEntity chest, Tier tier) {
        FakePlayer player = fakePlayer();
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        boolean creative = player.getAbilities().instabuild;
        try {
            player.getAbilities().instabuild = false;
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            var registry = level.registryAccess();
            var saved = chest.saveWithoutMetadata(registry);
            var copy = new wSupplyCrateBlockEntity(chest.getBlockPos(), chest.getBlockState());
            if (copy.locked() || copy.tier() != null) return false;
            copy.loadWithComponents(saved, registry);
            if (chest.getBlockState().getDestroyProgress(player, level, chest.getBlockPos()) != 0) return false;
            if (!copy.locked() || copy.tier() != tier || chest.canOpen(player) || chest.tryUnlock(player)
                    || chest.getUpdateTag(registry).contains("SealedSeed")) return false;
            var wrong = new ItemStack(WItems.CARDS.get(tier == Tier.RED ? Tier.YELLOW : Tier.RED).get());
            player.setItemInHand(InteractionHand.MAIN_HAND, wrong);
            chest.unpackLootTable(null);
            if (chest.canPlaceItem(0, wrong) || chest.canTakeItem(copy, 0, wrong)
                    || chest.getLootTable() != null || !chest.isEmpty()
                    || chest.tryUnlock(player) || wrong.isEmpty()) return false;
            var key = new ItemStack(WItems.CARDS.get(tier).get(), 2);
            player.setItemInHand(InteractionHand.OFF_HAND, key);
            if (!chest.tryUnlock(player) || chest.locked() || chest.tryUnlock(player)
                    || key.getCount() != 1 || wrong.getCount() != 1) return false;
            copy.loadWithComponents(chest.saveWithoutMetadata(registry), registry);
            return !copy.locked() && copy.tier() == tier && copy.getLootTable() == chest.getLootTable();
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, main);
            player.setItemInHand(InteractionHand.OFF_HAND, off);
            player.getAbilities().instabuild = creative;
        }
    }

    private static void checkFortificationShapes() {
        BlockPos pos = nearSpawn(194, 28);
        level.setBlock(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean collision = true;
        boolean light = true;
        for (var block : List.of(WBlocks.WFSANDBAGS, WBlocks.WDSANDBAGS, WBlocks.WSSANDBAGS,
                WBlocks.WBARRICADE, WBlocks.WFBARRICADE, WBlocks.WDBARRICADE, WBlocks.WSBARRICADE,
                WBlocks.WBARRICADEKC, WBlocks.WFBARRICADEKC, WBlocks.WDBARRICADEKC, WBlocks.WSBARRICADEKC)) {
            BlockState state = block.get().defaultBlockState();
            collision &= state.isCollisionShapeFullBlock(level, pos);
            light &= state.getLightBlock(level, pos) == level.getMaxLightLevel();
        }
        level.setBlock(pos, WBlocks.WFSANDBAGS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        boolean groundVisible = Block.shouldRenderFace(level.getBlockState(pos.below()), level,
                pos.below(), Direction.UP, pos);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        System.out.println("WARSTUFF-AUDIT smoke fortification_shapes " + (collision && light && groundVisible)
                + " (collision=" + collision + ", light=" + light + ", groundVisible=" + groundVisible + ")");
    }

    private static AABB wideArea() {
        return new AABB(-512, -64, -512, 512, 320, 512);
    }

    // У каждого стенда своя полоса X. На обычной карте исходная точка может попасть в реку.
    private static BlockPos landFixture(int dx, int dz) {
        BlockPos spawn = level.getSharedSpawnPos();
        for (int step = 0; step <= 256; step += 16) {
            BlockPos pos = new BlockPos(spawn.getX() + dx, TEST_Y, spawn.getZ() + dz + step);
            if (CampsiteGround.isLandBiome(level, pos)) {
                return nearSpawn(dx, dz + step);
            }
        }
        throw new IllegalStateException("No land for worldgen audit at offset " + dx + ", " + dz);
    }

    private static BlockPos nearSpawn(int dx, int dz) {
        BlockPos spawn = level.getSharedSpawnPos();
        BlockPos pos = new BlockPos(spawn.getX() + dx, TEST_Y, spawn.getZ() + dz);
        // Мир переиспользуется между прогонами: чанк должен быть загружен и тикать.
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        return pos;
    }

    private static void forceChunks(BlockPos from, BlockPos to) {
        for (int chunkX = from.getX() >> 4; chunkX <= to.getX() >> 4; chunkX++) {
            for (int chunkZ = from.getZ() >> 4; chunkZ <= to.getZ() >> 4; chunkZ++) {
                level.setChunkForced(chunkX, chunkZ, true);
            }
        }
    }

    private static FakePlayer fakePlayer() {
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        // Без позиции FakePlayer стоит в (0,0,0), где вполне может не быть загруженного чанка.
        player.setPos(level.getSharedSpawnPos().getX() + 0.5, TEST_Y, level.getSharedSpawnPos().getZ() + 0.5);
        return player;
    }

    private static void rightClick(BlockPos pos) {
        rightClick(pos, fakePlayer());
    }

    private static void rightClick(BlockPos pos, Player player) {
        BlockState state = level.getBlockState(pos);
        state.useWithoutItem(level, player,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /**
     * ПКМ по блоку как в игре: сначала событие RightClickBlock (на нём висят достижения
     * открытия сундуков и люков), затем обычное использование блока.
     */
    private static void clickBlock(BlockPos pos) {
        FakePlayer player = fakePlayer();
        player.setShiftKeyDown(false);
        PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        NeoForge.EVENT_BUS.post(event);
        if (!event.isCanceled()) {
            rightClick(pos, player);
        }
    }

    /**
     * Лагеря 2.5: по ПКМ по ящику начинается поэтапное разворачивание; проверяем, что все
     * блоки раскладки встают на место, сундук получает лут, кровати стоят вплотную к стенам
     * по обе стороны, в малой палатке есть печь и фонарь на верстаке, в большой - двойной
     * сундук; бункер по центру точки установки: люк в центре крыши заподлицо, под ним
     * лестница, снаружи нет мешков-окантовки, а крыша замаскирована камуфляжными кочками,
     * сетями и травой (декорации необязательны для целостности); целый лагерь сворачивается
     * Shift+ПКМ по стене в предмет (с засыпкой грунта), повреждённый - нет, а повторная
     * установка использованного ящика не даёт лут заново (защита от дюпа).
     */
    private static void checkCamps() {
        // Малая палатка (лес): 6x7 снаружи, x -3..2, y -1..2, z -3..3.
        BlockPos small = nearSpawn(10, 10);
        deployCamp(small, WBlocks.WFSMALLTENT.get(), CampType.SMALL_TENT, 0, -3, 2, -1, 2, -3, 3);
        boolean smallIntact = CampDeployer.isIntact(level, small, CampType.SMALL_TENT, 0);
        int smallCanvas = countBlock(small, -3, 2, -1, 2, -3, 3, WBlocks.WTENTCANVAS_F.get());
        int smallRoof = countBlock(small, -3, 2, -1, 2, -3, 3, WBlocks.WTENTROOF_F.get());
        boolean smallFurnace = level.getBlockState(small.offset(-1, 0, -2)).is(Blocks.FURNACE);
        boolean smallBedFlush = level.getBlockState(small.offset(-2, 0, -2)).is(Blocks.GREEN_BED)
                && level.getBlockState(small.offset(-2, 0, -3)).is(WBlocks.WTENTCANVAS_F.get())
                && level.getBlockState(small.offset(-3, 0, -2)).is(WBlocks.WTENTCANVAS_F.get());
        boolean smallLanternOnBench = level.getBlockState(small.offset(0, 1, -2)).is(Blocks.LANTERN)
                && level.getBlockState(small.offset(0, 0, -2)).is(Blocks.CRAFTING_TABLE);
        boolean smallOriginAir = level.getBlockState(small).isAir();
        boolean smallInterior = level.getBlockState(small.offset(1, 0, 0)).is(Blocks.BARREL)
                && level.getBlockState(small.offset(1, 0, 1)).is(Blocks.SPRUCE_SLAB)
                && level.getBlockState(small.offset(-1, 0, 1)).is(Blocks.GREEN_CARPET);
        System.out.println("WARSTUFF-AUDIT smoke small_tent "
                + (smallIntact && smallCanvas == 32 && smallRoof == 42 && smallFurnace
                        && smallBedFlush && smallLanternOnBench && smallOriginAir && smallInterior)
                + " (intact=" + smallIntact + ", canvas=" + smallCanvas + ", roof=" + smallRoof
                + ", furnace=" + smallFurnace + ", bedFlush=" + smallBedFlush
                + ", lanternOnBench=" + smallLanternOnBench + ", originAir=" + smallOriginAir
                + ", interior=" + smallInterior + ")");

        // Большая палатка (пустыня): 8x11, x -4..3, y -1..3, z -5..5. Кровати у западной и
        // восточной стен изголовьями к северной, между ними двойной сундук, печь и верстак.
        BlockPos big = nearSpawn(40, 10);
        deployCamp(big, WBlocks.WDBIGTENT.get(), CampType.BIG_TENT, 1, -4, 3, -1, 3, -5, 5);
        boolean bigIntact = CampDeployer.isIntact(level, big, CampType.BIG_TENT, 1);
        int bigCanvas = countBlock(big, -4, 3, -1, 3, -5, 5, WBlocks.WTENTCANVAS_D.get());
        int bigRoof = countBlock(big, -4, 3, -1, 3, -5, 5, WBlocks.WTENTROOF_D.get());
        boolean bigBedsFlush = level.getBlockState(big.offset(-3, 0, -4)).is(Blocks.BROWN_BED)
                && level.getBlockState(big.offset(-3, 0, -5)).is(WBlocks.WTENTCANVAS_D.get())
                && level.getBlockState(big.offset(-4, 0, -4)).is(WBlocks.WTENTCANVAS_D.get())
                && level.getBlockState(big.offset(2, 0, -4)).is(Blocks.BROWN_BED)
                && level.getBlockState(big.offset(2, 0, -5)).is(WBlocks.WTENTCANVAS_D.get())
                && level.getBlockState(big.offset(3, 0, -4)).is(WBlocks.WTENTCANVAS_D.get());
        BlockPos bigChestA = big.offset(-2, 0, -4);
        BlockPos bigChestB = big.offset(-1, 0, -4);
        boolean bigDoubleChest = level.getBlockState(bigChestA).is(Blocks.CHEST)
                && level.getBlockState(bigChestB).is(Blocks.CHEST)
                && level.getBlockState(bigChestA).getValue(ChestBlock.TYPE) == ChestType.RIGHT
                && level.getBlockState(bigChestB).getValue(ChestBlock.TYPE) == ChestType.LEFT
                && level.getBlockState(bigChestA).getValue(ChestBlock.FACING) == Direction.SOUTH
                && level.getBlockState(bigChestB).getValue(ChestBlock.FACING) == Direction.SOUTH
                && chestContainerSize(bigChestA) == 54;
        boolean bigFurniture = level.getBlockState(big.offset(0, 0, -4)).is(Blocks.FURNACE)
                && level.getBlockState(big.offset(1, 0, -4)).is(Blocks.CRAFTING_TABLE);
        boolean bigLantern = level.getBlockState(big.offset(-1, 2, -2)).is(Blocks.LANTERN);
        boolean bigInterior = level.getBlockState(big.offset(-3, 0, 0)).is(Blocks.BARREL)
                && level.getBlockState(big.offset(-3, 0, 2)).is(Blocks.SPRUCE_SLAB)
                && level.getBlockState(big.offset(2, 1, 1)).is(Blocks.SPRUCE_SLAB)
                && level.getBlockState(big.offset(0, 0, 2)).is(Blocks.BROWN_CARPET);
        System.out.println("WARSTUFF-AUDIT smoke big_tent "
                + (bigIntact && bigCanvas == 80 && bigRoof == 88 && bigBedsFlush && bigDoubleChest
                        && bigFurniture && bigLantern && bigInterior)
                + " (intact=" + bigIntact + ", canvas=" + bigCanvas + ", roof=" + bigRoof
                + ", bedsFlush=" + bigBedsFlush + ", doubleChest=" + bigDoubleChest
                + ", furniture=" + bigFurniture + ", lantern=" + bigLantern
                + ", interior=" + bigInterior + ")");

        // Снимок старой раскладки для проверки совместимости. Игрок её больше не разворачивает.
        BlockPos bunker = nearSpawn(70, 10);
        forceChunks(bunker.offset(-5, 0, -5), bunker.offset(5, 0, 5));
        clearBox(bunker, -4, 4, -6, 1, -4, 4);
        boolean worldOnly = checkBunkerCrates(bunker);
        for (var p : CampStructures.build(CampType.BUNKER, 2)) {
            level.setBlock(bunker.offset(p.dx(), p.dy(), p.dz()), p.state(), Block.UPDATE_CLIENTS);
        }
        CampStructures.fillLoot(level, bunker, CampType.BUNKER, 2);
        boolean bunkerIntact = CampDeployer.isIntact(level, bunker, CampType.BUNKER, 2);
        int camo = countBlock(bunker, -4, 4, -6, 1, -4, 4, WBlocks.SCAMO.get());
        int nets = countBlock(bunker, -4, 4, -6, 1, -4, 4, WBlocks.SCAMONET.get());
        int sandbags = countBlock(bunker, -4, 4, -6, 1, -4, 4, WBlocks.WSSANDBAGS.get());
        int plants = countBlock(bunker, -4, 4, -6, 1, -4, 4, Blocks.SHORT_GRASS)
                + countBlock(bunker, -4, 4, -6, 1, -4, 4, Blocks.FERN);
        int ladders = countBlock(bunker, -4, 4, -6, 1, -4, 4, Blocks.LADDER);
        BlockPos hatchPos = bunker.offset(0, -1, 0);
        BlockState hatchState = level.getBlockState(hatchPos);
        boolean hatchFlush = hatchState.is(WBlocks.WCAMOHATCH_S.get())
                && hatchState.getValue(TrapDoorBlock.HALF) == Half.TOP
                && !hatchState.getValue(TrapDoorBlock.OPEN)
                && level.getBlockState(bunker).isAir(); // над люком пусто, он не торчит
        // Люк открывается и закрывается по ПКМ, лестница под ним смотрит туда же (facing=north),
        // и у неё есть опора-колонна (0,dy,1): открытый люк работает как проход.
        rightClick(hatchPos);
        boolean hatchOpened = level.getBlockState(hatchPos).getValue(TrapDoorBlock.OPEN);
        boolean ladderMatches = level.getBlockState(bunker.offset(0, -2, 0)).is(Blocks.LADDER)
                && level.getBlockState(bunker.offset(0, -2, 0)).getValue(LadderBlock.FACING) == Direction.NORTH
                && level.getBlockState(bunker.offset(0, -5, 0)).is(Blocks.LADDER)
                && level.getBlockState(bunker.offset(0, -5, 0)).getValue(LadderBlock.FACING) == Direction.NORTH
                && level.getBlockState(hatchPos).getValue(TrapDoorBlock.FACING) == Direction.NORTH
                && level.getBlockState(bunker.offset(0, -2, 1)).is(WBlocks.SCAMO.get())
                && level.getBlockState(bunker.offset(0, -5, 1)).is(WBlocks.SCAMO.get());
        rightClick(hatchPos);
        boolean hatchClosed = !level.getBlockState(hatchPos).getValue(TrapDoorBlock.OPEN);
        boolean underground = level.getBlockState(bunker.offset(0, -6, 2)).is(WBlocks.WREINFORCEDSTONE.get())
                && level.getBlockState(bunker.offset(0, -5, 2)).isAir()
                && level.getBlockState(bunker.offset(0, -2, 2)).isAir()
                && level.getBlockState(bunker.offset(0, -5, 3)).isAir()
                && level.getBlockState(bunker.offset(0, -2, 3)).isAir()
                && level.getBlockState(bunker.offset(0, -1, 3)).is(WBlocks.SCAMO.get())
                && level.getBlockState(bunker.offset(-3, -5, -1)).isAir()
                && level.getBlockState(bunker.offset(-4, -5, -1)).is(WBlocks.SCAMO.get())
                && level.getBlockState(bunker.offset(0, -1, 2)).is(WBlocks.SCAMO.get())
                && level.getBlockState(bunker.offset(0, -5, 0)).is(Blocks.LADDER)
                && level.getBlockState(bunker.offset(0, -5, 1)).is(WBlocks.SCAMO.get());
        boolean decor = level.getBlockState(bunker.offset(-2, 0, -3)).is(WBlocks.SCAMO.get())
                && level.getBlockState(bunker.offset(-1, 0, -3)).is(WBlocks.SCAMONET.get())
                && level.getBlockState(bunker.offset(-3, 0, -3)).is(Blocks.GRASS_BLOCK)
                && isPlant(level.getBlockState(bunker.offset(-3, 1, -3)))
                && level.getBlockState(bunker.offset(-1, 0, -1)).is(WBlocks.SCAMONET.get())
                && level.getBlockState(bunker.offset(-1, 0, 0)).isAir()
                && level.getBlockState(bunker.offset(-4, 0, -3)).is(WBlocks.SCAMO.get())
                && level.getBlockState(bunker.offset(-4, 0, 0)).is(WBlocks.SCAMONET.get())
                && level.getBlockState(bunker.offset(-4, 0, -4)).is(Blocks.GRASS_BLOCK)
                && isPlant(level.getBlockState(bunker.offset(-4, 1, -4)))
                && isPlant(level.getBlockState(bunker.offset(-4, 0, -1)))
                && level.getBlockState(bunker.offset(-4, -1, -1)).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(bunker.offset(-3, -1, -4)).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(bunker.offset(-3, 0, -4)).isAir();
        // Декорация необязательна: ломаем траву снаружи - лагерь всё равно цел.
        level.setBlock(bunker.offset(-4, 0, -1), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        boolean decorOptional = level.getBlockState(bunker.offset(-4, 0, -1)).isAir()
                && CampDeployer.isIntact(level, bunker, CampType.BUNKER, 2);
        boolean bunkerBedsFlush = level.getBlockState(bunker.offset(-3, -5, -3)).is(Blocks.LIGHT_GRAY_BED)
                && level.getBlockState(bunker.offset(-3, -5, -4)).is(WBlocks.SCAMO.get())
                && level.getBlockState(bunker.offset(-4, -5, -3)).is(WBlocks.SCAMO.get())
                && level.getBlockState(bunker.offset(3, -5, -3)).is(Blocks.LIGHT_GRAY_BED)
                && level.getBlockState(bunker.offset(3, -5, -4)).is(WBlocks.SCAMO.get())
                && level.getBlockState(bunker.offset(4, -5, -3)).is(WBlocks.SCAMO.get());
        boolean bunkerFurniture = level.getBlockState(bunker.offset(-1, -5, -3)).is(Blocks.FURNACE)
                && level.getBlockState(bunker.offset(0, -5, -3)).is(Blocks.CRAFTING_TABLE)
                && level.getBlockState(bunker.offset(1, -5, -3)).is(Blocks.CHEST);
        boolean bunkerLantern = level.getBlockState(bunker.offset(-2, -2, -2)).is(Blocks.LANTERN)
                && level.getBlockState(bunker.offset(2, -2, 2)).is(Blocks.LANTERN);
        boolean bunkerInterior = level.getBlockState(bunker.offset(-3, -5, 2)).is(Blocks.SPRUCE_SLAB)
                && level.getBlockState(bunker.offset(3, -4, 2)).is(Blocks.SPRUCE_SLAB)
                && level.getBlockState(bunker.offset(-1, -6, 2)).is(WBlocks.WREINFORCEDIRON.get());
        System.out.println("WARSTUFF-AUDIT smoke bunker "
                + (worldOnly && bunkerIntact && camo == 231 && nets == 25 && plants == 24 && sandbags == 0
                        && ladders == 4 && hatchFlush && hatchOpened && hatchClosed && ladderMatches
                        && underground && decor && decorOptional && bunkerBedsFlush && bunkerFurniture
                        && bunkerLantern && bunkerInterior)
                + " (worldOnly=" + worldOnly + ", intact=" + bunkerIntact + ", camo=" + camo + ", nets=" + nets
                + ", plants=" + plants + ", sandbags=" + sandbags + ", ladders=" + ladders
                + ", hatchFlush=" + hatchFlush + ", open=" + hatchOpened + ", closed=" + hatchClosed
                + ", ladderMatches=" + ladderMatches + ", underground=" + underground
                + ", decor=" + decor + ", decorOptional=" + decorOptional
                + ", bedsFlush=" + bunkerBedsFlush + ", furniture=" + bunkerFurniture
                + ", lantern=" + bunkerLantern + ", interior=" + bunkerInterior + ")");

        checkCampLoot(small, big, bunker);
        // Достижение camp_looted теперь проверяем на сундуке палатки.
        clickBlock(small.offset(1, 0, -2));

        // Сворачивание малой палатки: Shift+ПКМ по блоку ткани, целый лагерь исчезает,
        // игрок получает ящик, а на месте пола остаётся грунт (без ямы). Прогоняем настоящее
        // событие, как в игре.
        FakePlayer folder = fakePlayer();
        folder.getInventory().clearContent();
        folder.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        folder.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        BlockPos smallWall = small.offset(-2, 0, 3);
        BlockPos barrelPos = small.offset(1, 0, 0);
        BlockPos furnacePos = small.offset(-1, 0, -2);
        ((Container) level.getBlockEntity(small.offset(1, 0, -2))).setItem(10, new ItemStack(Items.DIAMOND, 5));
        ((Container) level.getBlockEntity(barrelPos)).setItem(0, new ItemStack(Items.EMERALD, 3));
        ((Container) level.getBlockEntity(furnacePos)).setItem(0, new ItemStack(Items.GOLD_INGOT, 2));
        level.setBlock(barrelPos, level.getBlockState(barrelPos).setValue(
                net.minecraft.world.level.block.BarrelBlock.OPEN, true), Block.UPDATE_CLIENTS);
        level.setBlock(furnacePos, level.getBlockState(furnacePos).setValue(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true), Block.UPDATE_CLIENTS);
        AABB foldArea = new AABB(small).inflate(8);
        List<ItemEntity> previousDrops = level.getEntitiesOfClass(ItemEntity.class, foldArea);
        sneakRightClick(smallWall, folder);
        boolean cleared = level.getBlockState(smallWall).isAir()
                && level.getBlockState(small.offset(-2, 0, -2)).isAir()
                && level.getBlockState(small.offset(0, -1, 0)).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(small.offset(1, 0, -2)).isAir()
                && level.getBlockState(barrelPos).isAir();
        Map<Item, Integer> foldedContents = new HashMap<>();
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, foldArea)) {
            if (!previousDrops.contains(entity)) {
                ItemStack stack = entity.getItem();
                foldedContents.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        boolean contentsOnce = foldedContents.equals(Map.of(
                Items.DIAMOND, 5, Items.EMERALD, 3, Items.GOLD_INGOT, 2,
                Items.TORCH, 8, Items.COAL, 8, Items.COOKED_PORKCHOP, 4,
                WItems.F_CAMO_CLOTH.get(), 2));
        ItemStack returnedTent = ItemStack.EMPTY;
        for (int i = 0; i < folder.getInventory().getContainerSize(); i++) {
            if (folder.getInventory().getItem(i).is(WBlocks.WFSMALLTENT.get().asItem())) {
                returnedTent = folder.getInventory().getItem(i).copy();
            }
        }
        boolean gotItem = !returnedTent.isEmpty();
        System.out.println("WARSTUFF-AUDIT smoke camp_fold " + (cleared && gotItem && contentsOnce)
                + " (cleared=" + cleared + ", item=" + gotItem + ", contentsOnce=" + contentsOnce + ")");

        // Защита от дюпа: возвращённый ящик помечен как использованный. Ставим его снова
        // (как настоящий BlockItem: setPlacedBy переносит метку в CampData) и разворачиваем:
        // сундук должен остаться пустым, а в тултипе - строка "сундук уже обыскан".
        BlockPos small2 = nearSpawn(-45, 10);
        forceChunks(small2.offset(-4, 0, -4), small2.offset(3, 0, 4));
        clearBox(small2, -3, 2, -1, 2, -3, 3);
        Block smallBlock = WBlocks.WFSMALLTENT.get();
        level.setBlock(small2, smallBlock.defaultBlockState(), Block.UPDATE_ALL);
        smallBlock.setPlacedBy(level, small2, level.getBlockState(small2), folder, returnedTent);
        rightClick(small2);
        int guard0 = 0;
        while (CampDeployer.pending(level) > 0 && guard0++ < 2000) {
            CampDeployer.tickLevel(level);
        }
        boolean stillIntact2 = CampDeployer.isIntact(level, small2, CampType.SMALL_TENT, 0);
        boolean emptyChest = chestContents(small2.offset(1, 0, -2)).isEmpty()
                && level.getBlockState(small2.offset(1, 0, -2)).is(Blocks.CHEST);
        boolean lootedHint = tooltipKeys(returnedTent).contains("tooltip.warstuff.camp_looted");
        System.out.println("WARSTUFF-AUDIT smoke camp_loot_once "
                + (stillIntact2 && emptyChest && lootedHint)
                + " (intact=" + stillIntact2 + ", emptyChest=" + emptyChest
                + ", lootedHint=" + lootedHint + ")");

        // Повреждённый лагерь (большая палатка): ломаем ткань - свернуть нельзя.
        BlockPos bigWall = big.offset(-4, 0, 1);
        level.setBlock(big.offset(-4, 0, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        sneakRightClick(bigWall, folder);
        boolean wallKept = level.getBlockState(bigWall).is(WBlocks.WTENTCANVAS_D.get());
        boolean damagedRefused = wallKept && level.getBlockState(big.offset(-4, 0, 0)).isAir()
                && !CampDeployer.isIntact(level, big, CampType.BIG_TENT, 1);
        System.out.println("WARSTUFF-AUDIT smoke camp_damaged " + damagedRefused
                + " (wallKept=" + wallKept + ", refused=" + damagedRefused + ")");

        // Анимация: после клика по ящику есть очередь, origin очищен, за один тик ставится
        // только часть блоков, а после нескольких тиков лагерь собран целиком.
        BlockPos anim = nearSpawn(-20, 30);
        forceChunks(anim.offset(-4, 0, -4), anim.offset(4, 0, 4));
        clearBox(anim, -3, 2, -1, 2, -3, 3);
        level.setBlock(anim, WBlocks.WFSMALLTENT.get().defaultBlockState(), Block.UPDATE_ALL);
        rightClick(anim);
        boolean pendingAfterClick = CampDeployer.pending(level) > 0;
        boolean originCleared = level.getBlockState(anim).isAir();
        CampDeployer.tickLevel(level);
        boolean partial = !CampDeployer.isIntact(level, anim, CampType.SMALL_TENT, 0);
        int guard = 0;
        while (CampDeployer.pending(level) > 0 && guard++ < 2000) {
            CampDeployer.tickLevel(level);
        }
        boolean finished = CampDeployer.isIntact(level, anim, CampType.SMALL_TENT, 0);
        System.out.println("WARSTUFF-AUDIT smoke camp_anim "
                + (pendingAfterClick && originCleared && partial && finished)
                + " (queued=" + pendingAfterClick + ", originAir=" + originCleared
                + ", partial=" + partial + ", finished=" + finished + ")");
    }

    private static boolean checkBunkerCrates(BlockPos pos) {
        var tab = WCreativeTab.WARSTUFF.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, level.registryAccess()));
        var visible = tab.getDisplayItems().stream().map(ItemStack::getItem).toList();
        boolean ok = List.of(WBlocks.WFSMALLTENT, WBlocks.WDSMALLTENT, WBlocks.WSSMALLTENT,
                WBlocks.WFBIGTENT, WBlocks.WDBIGTENT, WBlocks.WSBIGTENT).stream()
                .allMatch(tent -> visible.contains(tent.get().asItem()));
        FakePlayer player = fakePlayer();
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
        int color = 0;
        for (var marker : List.of(WBlocks.WFBUNKER, WBlocks.WDBUNKER, WBlocks.WSBUNKER)) {
            var stack = new ItemStack(marker.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
            ok &= !visible.contains(stack.getItem())
                    && ((BlockItem) stack.getItem()).place(context) == InteractionResult.FAIL
                    && level.getBlockState(pos).isAir() && stack.getCount() == 1;
            level.setBlock(pos, marker.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            rightClick(pos);
            ok &= !CampDeployer.start(level, pos, CampType.BUNKER, color++)
                    && CampDeployer.pending(level) == 0 && level.getBlockState(pos).is(marker.get());
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        return ok;
    }

    /** Проверка рецептов, двух раскладок, лута и поиска постоянного бункера. */
    private static void checkCampWorldgen() {
        int tentRecipes = 0;
        int bunkerRecipes = 0;
        for (var holder : level.getServer().getRecipeManager().getRecipes()) {
            if (!holder.id().getNamespace().equals(WarStuff.MOD_ID)) {
                continue;
            }
            String path = holder.id().getPath();
            if (path.endsWith("tent")) {
                tentRecipes++;
            }
            if (path.endsWith("bunker")) {
                bunkerRecipes++;
            }
        }
        System.out.println("WARSTUFF-AUDIT smoke camp_craft " + (tentRecipes == 6 && bunkerRecipes == 0)
                + " (tents=" + tentRecipes + ", bunkers=" + bunkerRecipes + ")");

        BlockPos gen = nearSpawn(100, 10);
        forceChunks(gen.offset(-5, 0, -5), gen.offset(5, 0, 5));
        clearBox(gen, -4, 4, -6, 1, -4, 4);
        // Ровная земля под площадкой (как в обычном мире), чтобы трава снаружи нашла опору.
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlock(gen.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        CampStructures.placeGenerated(level, gen, 0);
        boolean genIntact = CampDeployer.isGeneratedIntact(level, gen, 0, CampStructures.Layout.FIELD);
        int camo = countBlock(gen, -4, 4, -6, 1, -4, 4, WBlocks.FCAMO.get());
        int nets = countBlock(gen, -4, 4, -6, 1, -4, 4, WBlocks.FCAMONET.get());
        int plants = countBlock(gen, -4, 4, -6, 1, -4, 4, Blocks.SHORT_GRASS)
                + countBlock(gen, -4, 4, -6, 1, -4, 4, Blocks.FERN);
        BlockPos genHatch = gen.offset(0, -1, 0);
        boolean hatch = level.getBlockState(genHatch).is(WBlocks.WCAMOHATCH_F.get())
                && !Blocks.SNOW.defaultBlockState().canSurvive(level, gen)
                && level.getBlockState(genHatch).getValue(TrapDoorBlock.HALF) == Half.TOP
                && level.getBlockState(genHatch).getValue(TrapDoorBlock.FACING) == Direction.NORTH;
        boolean passage = level.getBlockState(gen.offset(1, -3, -3)).isAir();
        for (int z = 0; z <= 4; z++) {
            var path = gen.offset(0, 0, z);
            passage &= level.getBlockState(path).isAir() && level.getBlockState(path.above()).isAir()
                    && !level.getBlockState(path.below()).getCollisionShape(level, path.below()).isEmpty();
        }
        for (int y = -5; y <= -2; y++) {
            var step = gen.offset(0, y, 0);
            var ladder = level.getBlockState(step);
            passage &= ladder.is(Blocks.LADDER) && ladder.getValue(LadderBlock.FACING) == Direction.NORTH
                    && ladder.canSurvive(level, step);
        }
        boolean workshop = level.getBlockState(gen.offset(-1, 0, -3)).is(Blocks.WAXED_EXPOSED_COPPER_GRATE)
                && level.getBlockState(gen.offset(-1, -5, -3)).is(Blocks.FURNACE)
                && level.getBlockState(gen.offset(0, -5, -3)).is(Blocks.CRAFTING_TABLE)
                && level.getBlockState(gen.offset(3, -5, -3)).is(Blocks.GREEN_BED)
                && countBlock(gen, -3, 3, -3, -2, -3, 3, Blocks.LANTERN) == 3;
        Map<Item, Integer> expectedLoot = Map.of(
                Items.IRON_INGOT, 8, Items.COAL, 16, Items.COOKED_PORKCHOP, 8,
                Items.TORCH, 8, WItems.F_CAMO_CLOTH.get(), 4);
        boolean loot = chestContents(gen.offset(1, -4, -3)).equals(expectedLoot)
                && caseAt(gen.offset(1, -4, -3), Direction.SOUTH, Style.BUNKER);
        // Сгенерированный бункер - постоянная постройка мира: Shift+ПКМ по люку его не сворачивает.
        FakePlayer visitor = fakePlayer();
        visitor.getInventory().clearContent();
        visitor.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        visitor.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        sneakRightClick(genHatch, visitor);
        boolean notFoldable = level.getBlockState(genHatch).is(WBlocks.WCAMOHATCH_F.get())
                && CampDeployer.isGeneratedIntact(level, gen, 0, CampStructures.Layout.FIELD)
                && visitor.getInventory().isEmpty();

        BlockPos supply = nearSpawn(215, 28);
        forceChunks(supply.offset(-5, 0, -5), supply.offset(5, 0, 5));
        clearBox(supply, -4, 4, -6, 1, -4, 4);
        CampStructures.placeGenerated(level, supply, 0, CampStructures.Layout.SUPPLY);
        boolean supplyLayout = CampDeployer.isGeneratedIntact(level, supply, 0, CampStructures.Layout.SUPPLY)
                && level.getBlockState(supply.offset(-3, -5, 1)).is(Blocks.GREEN_BED)
                && level.getBlockState(supply.offset(3, -5, -3)).is(Blocks.BARREL)
                && level.getBlockState(supply.offset(3, -4, 1)).is(Blocks.SPRUCE_SLAB)
                && chestContents(supply.offset(1, -4, -3)).equals(expectedLoot);
        boolean flatAccess = !(level.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource)
                || checkShallowBunker(gen);
        System.out.println("WARSTUFF-AUDIT smoke camp_gen "
                + (genIntact && camo > 0 && nets > 0 && plants > 0 && hatch && loot && notFoldable
                        && supplyLayout && passage && workshop && flatAccess)
                + " (intact=" + genIntact + ", passage=" + passage + ", workshop=" + workshop + ", access=" + flatAccess
                + ", camo=" + camo + ", nets=" + nets
                + ", plants=" + plants + ", hatch=" + hatch + ", loot=" + loot
                + ", notFoldable=" + notFoldable + ", supplyLayout=" + supplyLayout + ")");

        // Детектор бункеров и команда поиска (2.7): находят сгенерированный бункер.
        BunkerLocator.Search search = BunkerLocator.findNearest(level, gen.offset(0, 0, 3), 1);
        boolean locator = search.found() != null
                && search.found().origin().equals(gen)
                && search.found().color() == 0
                && search.found().distance() < 5.0;
        boolean commandTree = level.getServer().getCommands().getDispatcher().getRoot().getChild("warstuffbunker") != null
                && level.getServer().getCommands().getDispatcher().getRoot().getChild("wsbunker") != null;
        CommandSourceStack auditSource = level.getServer().createCommandSourceStack()
                .withPosition(Vec3.atCenterOf(gen.offset(0, 0, 3))).withPermission(4);
        int commandResult = -1;
        try {
            commandResult = level.getServer().getCommands().getDispatcher()
                    .execute("warstuffbunker find 1", auditSource);
        } catch (CommandSyntaxException exception) {
            commandResult = -1;
        }
        boolean commandWorks = commandResult == 1;
        FakePlayer scout = fakePlayer();
        GameType previousMode = scout.gameMode.getGameModeForPlayer();
        scout.setGameMode(GameType.CREATIVE);
        scout.setPos(gen.getX() + 0.5, gen.getY(), gen.getZ() + 3.5);
        scout.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WItems.BUNKER_LOCATOR.get()));
        var useResult = WItems.BUNKER_LOCATOR.get().use(level, scout, InteractionHand.MAIN_HAND);
        boolean itemWorks = useResult.getResult().consumesAction()
                && scout.getCooldowns().isOnCooldown(WItems.BUNKER_LOCATOR.get());
        // Вернуть общего FakePlayer в исходное состояние, иначе следующие тесты (фляга) увидят креатив.
        scout.setGameMode(previousMode);
        scout.getAbilities().instabuild = false;
        scout.getCooldowns().removeCooldown(WItems.BUNKER_LOCATOR.get());
        scout.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        scout.setPos(level.getSharedSpawnPos().getX() + 0.5, TEST_Y, level.getSharedSpawnPos().getZ() + 0.5);
        BlockPos remote = gen.offset(32000, 0, 32000);
        var miss = BunkerLocator.findNearest(level, remote, 1);
        boolean noGeneration = miss.found() == null && miss.scannedChunks() == 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                noGeneration &= level.getChunkSource().getChunkNow(
                        (remote.getX() >> 4) + dx, (remote.getZ() >> 4) + dz) == null;
            }
        }
        System.out.println("WARSTUFF-AUDIT smoke camp_locate "
                + (locator && commandTree && commandWorks && itemWorks && noGeneration)
                + " (locator=" + locator + ", noGeneration=" + noGeneration + ", commandTree=" + commandTree
                + ", commandWorks=" + commandWorks + ", itemWorks=" + itemWorks + ")");

        // Скрытые достижения: открыть люк и сундук сгенерированного бункера.
        clickBlock(genHatch);
        clickBlock(gen.offset(1, -4, -3));
    }

    private static boolean checkShallowBunker(BlockPos above) {
        BlockPos ground = above.atY(level.getMinBuildHeight() + 4);
        forceChunks(ground.offset(-5, 0, -5), ground.offset(5, 0, 6));
        clearBox(ground, -4, 4, 0, 5, -4, 5);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlock(ground.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        var context = new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                RandomSource.create(370), ground, NoneFeatureConfiguration.INSTANCE);
        if (!WFeatures.CAMP_BUNKER.get().place(context)) {
            return false;
        }
        for (int y = 0; y < 3; y++) {
            BlockPos step = ground.offset(0, y, 5);
            if (!level.getBlockState(step).is(Blocks.LADDER) || !level.getBlockState(step).canSurvive(level, step)) {
                return false;
            }
        }
        return level.getBlockState(ground.below(4)).is(Blocks.BEDROCK)
                && level.getBlockState(ground.below(3)).is(WBlocks.WREINFORCEDSTONE.get())
                && BunkerLocator.hatchColor(level.getBlockState(ground.above(2))) >= 0;
    }

    private static boolean isPlant(BlockState state) {
        return state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
    }

    private static void deployCamp(BlockPos origin, Block anchor, CampType type, int color,
            int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        forceChunks(origin.offset(minX - 1, 0, minZ - 1), origin.offset(maxX + 1, 0, maxZ + 1));
        clearBox(origin, minX, maxX, minY, maxY, minZ, maxZ);
        level.setBlock(origin, anchor.defaultBlockState(), Block.UPDATE_ALL);
        rightClick(origin);
        int guard = 0;
        while (CampDeployer.pending(level) > 0 && guard++ < 2000) {
            CampDeployer.tickLevel(level);
        }
    }

    private static void clearBox(BlockPos origin, int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        for (int dx = minX - 1; dx <= maxX + 1; dx++) {
            for (int dy = minY - 1; dy <= maxY + 1; dy++) {
                for (int dz = minZ - 1; dz <= maxZ + 1; dz++) {
                    level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    private static int countBlock(BlockPos origin, int minX, int maxX, int minY, int maxY, int minZ, int maxZ,
            Block block) {
        int count = 0;
        for (int dx = minX; dx <= maxX; dx++) {
            for (int dy = minY; dy <= maxY; dy++) {
                for (int dz = minZ; dz <= maxZ; dz++) {
                    if (level.getBlockState(origin.offset(dx, dy, dz)).is(block)) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static Container chestContainer(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(WBlocks.WSUPPLYCRATE.get()) && level.getBlockEntity(pos) instanceof wSupplyCrateBlockEntity crate) {
            return crate;
        }
        if (!state.is(Blocks.CHEST)) {
            return null;
        }
        return ChestBlock.getContainer((ChestBlock) Blocks.CHEST, state, level, pos, false);
    }

    private static int chestContainerSize(BlockPos pos) {
        Container container = chestContainer(pos);
        return container == null ? 0 : container.getContainerSize();
    }

    private static Map<Item, Integer> chestContents(BlockPos pos) {
        Map<Item, Integer> out = new HashMap<>();
        Container container = chestContainer(pos);
        if (container != null) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty()) {
                    out.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
            }
        }
        return out;
    }

    /** Shift+ПКМ с пустыми руками: прогоняем настоящее событие, как в игре. */
    private static void sneakRightClick(BlockPos pos, Player player) {
        player.setShiftKeyDown(true);
        PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        NeoForge.EVENT_BUS.post(event);
        player.setShiftKeyDown(false);
    }

    /** Лут новых сундуков: у каждой постройки свой набор (и своя ткань по цвету). */
    private static void checkCampLoot(BlockPos small, BlockPos big, BlockPos bunker) {
        Map<Item, Integer> smallExpected = Map.of(
                Items.TORCH, 8, Items.COAL, 8, Items.COOKED_PORKCHOP, 4, WItems.F_CAMO_CLOTH.get(), 2);
        Map<Item, Integer> bigExpected = Map.of(
                Items.TORCH, 16, Items.COAL, 16, Items.COOKED_PORKCHOP, 8,
                WItems.D_CAMO_CLOTH.get(), 4, Items.WHITE_WOOL, 4);
        Map<Item, Integer> bunkerExpected = Map.of(
                Items.IRON_INGOT, 8, Items.COAL, 16, Items.COOKED_PORKCHOP, 8,
                Items.TORCH, 8, WItems.S_CAMO_CLOTH.get(), 4);
        boolean smallOk = chestContents(small.offset(1, 0, -2)).equals(smallExpected);
        boolean bigOk = chestContents(big.offset(-2, 0, -4)).equals(bigExpected);
        boolean bunkerOk = chestContents(bunker.offset(1, -5, -3)).equals(bunkerExpected);
        System.out.println("WARSTUFF-AUDIT smoke camp_loot " + (smallOk && bigOk && bunkerOk)
                + " (small=" + smallOk + ", big=" + bigOk + ", bunker=" + bunkerOk + ")");
    }

    private static void checkLight() {
        BlockPos pos = nearSpawn(10, 30);
        level.setBlock(pos, WBlocks.WCARBONLIGHTON.get().defaultBlockState(), Block.UPDATE_ALL);
        rightClick(pos);
        System.out.println("WARSTUFF-AUDIT smoke light_toggle "
                + level.getBlockState(pos).is(WBlocks.WCARBONLIGHTOFF.get()));
    }

    /** Четыре медицинских предмета, отмена применения и защита от лишнего расхода. */
    private static void checkMedkit() {
        FakePlayer player = fakePlayer();
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        ItemStack bandage = new ItemStack(WItems.EMERGENCY_BANDAGE.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, bandage);
        boolean fullHealth = !bandage.use(level, player, InteractionHand.MAIN_HAND).getResult().consumesAction()
                && bandage.getCount() == 2 && !player.isUsingItem();

        player.setHealth(4.0F);
        bandage.use(level, player, InteractionHand.MAIN_HAND);
        boolean bandageHold = player.isUsingItem() && bandage.getUseDuration(player) == 12;
        player.releaseUsingItem();
        boolean interrupted = player.getHealth() == 4.0F && bandage.getCount() == 2;
        bandage.use(level, player, InteractionHand.MAIN_HAND);
        player.setHealth(player.getMaxHealth());
        bandage.finishUsingItem(level, player);
        player.stopUsingItem();
        boolean noLongerNeeded = bandage.getCount() == 2;
        player.setHealth(4.0F);
        bandage.use(level, player, InteractionHand.MAIN_HAND);
        bandage.finishUsingItem(level, player);
        player.stopUsingItem();
        boolean bandaged = player.getHealth() == 7.0F && bandage.getCount() == 1
                && !player.hasEffect(MobEffects.REGENERATION);

        player.setHealth(4.0F);
        ItemStack small = new ItemStack(WItems.SMALL_MEDKIT.get());
        player.setItemInHand(InteractionHand.OFF_HAND, small);
        small.use(level, player, InteractionHand.OFF_HAND);
        MobEffectInstance shortRegen = player.getEffect(MobEffects.REGENERATION);
        boolean smallHealed = player.getHealth() == 8.0F && small.isEmpty()
                && shortRegen != null && shortRegen.getDuration() == 80;

        player.removeAllEffects();
        player.setHealth(4.0F);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
        ItemStack big = new ItemStack(WItems.BIG_MEDKIT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, big);
        big.use(level, player, InteractionHand.MAIN_HAND);
        boolean bigHold = player.isUsingItem() && big.getUseDuration(player) == 32 && !big.isEmpty();
        big.finishUsingItem(level, player);
        player.stopUsingItem();
        MobEffectInstance longRegen = player.getEffect(MobEffects.REGENERATION);
        boolean bigHealed = player.getHealth() == 12.0F && big.isEmpty()
                && longRegen != null && longRegen.getDuration() == 160
                && !player.hasEffect(MobEffects.POISON) && player.hasEffect(MobEffects.MOVEMENT_SPEED);

        player.removeAllEffects();
        ItemStack pill = new ItemStack(WItems.PAINKILLER.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, pill);
        pill.use(level, player, InteractionHand.MAIN_HAND);
        MobEffectInstance absorption = player.getEffect(MobEffects.ABSORPTION);
        boolean buffered = player.getHealth() == 12.0F && pill.getCount() == 1
                && player.getAbsorptionAmount() == 4.0F && absorption != null && absorption.getDuration() == 200;
        player.setAbsorptionAmount(2.0F);
        pill.use(level, player, InteractionHand.MAIN_HAND);
        boolean noStacking = pill.getCount() == 1 && player.getAbsorptionAmount() == 2.0F;

        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        boolean bandageOk = bandageHold && interrupted && bandaged;
        boolean bigOk = bigHold && bigHealed;
        boolean shield = buffered && noStacking;
        boolean eligible = fullHealth && noLongerNeeded;
        System.out.println("WARSTUFF-AUDIT smoke medkit_heal " + (bandageOk && smallHealed && bigOk && shield && eligible)
                + " (bandage=" + bandageOk + ", small=" + smallHealed + ", big=" + bigOk
                + ", shield=" + shield + ", eligibility=" + eligible + ")");
    }

    /** Фляга: 32 тика питья, снятие эффектов, обмен на пустую. */
    private static void checkCanteen() {
        FakePlayer player = fakePlayer();
        ItemStack full = new ItemStack(WItems.WATER_CANTEEN_FULL.get());
        int useDuration = WItems.WATER_CANTEEN_FULL.get().getUseDuration(full, player);
        ItemStack result = WItems.WATER_CANTEEN_FULL.get().finishUsingItem(full, level, player);
        boolean empty = result.is(WItems.WATER_CANTEEN_EMPTY.get());
        System.out.println("WARSTUFF-AUDIT smoke canteen " + (empty && useDuration == 32)
                + " (duration=" + useDuration + ", empty=" + empty + ")");
    }

    /**
     * Шлем: 2 брони от материала WsArmor.
     *
     * <p>Читаем защиту самого предмета: атрибут ARMOR пересчитывается только на тике живой
     * сущности, а FakePlayer не тикает.</p>
     */
    private static void checkArmor() {
        ItemStack helmet = new ItemStack(WItems.WF_HELMET.get());
        int defense = helmet.getItem() instanceof ArmorItem armor ? armor.getDefense() : -1;
        int durability = helmet.getMaxDamage();
        boolean ok = defense == 2 && durability == ArmorItem.Type.HELMET.getDurability(10);
        System.out.println("WARSTUFF-AUDIT smoke armor_helmet " + ok
                + " (defense=" + defense + ", durability=" + durability + ")");
    }

    /**
     * Взрывы проверяются ручным тиком: на выделенном сервере без игроков чанки не тикают
     * сущности вообще, поэтому полагаться на серверный цикл нельзя. Тикаем сами ровно столько,
     * сколько нужно фитилю (50 тиков).
     */
    private static void prepareExplosions() {
        level.getEntitiesOfClass(EntityGrenade.class, wideArea()).forEach(Entity::discard);

        grenadeCrater = platform(nearSpawn(-20, -20));
        EntityGrenade grenade = new EntityGrenade(level, fakePlayer(),
                ((wThrowable) WItems.GRENADE.get()).stats());
        grenade.setPos(grenadeCrater.getX() + 0.5, grenadeCrater.getY() + 2.0, grenadeCrater.getZ() + 0.5);
        grenade.setDeltaMovement(0.0, 0.0, 0.0);
        level.addFreshEntity(grenade);
        for (int i = 0; i < 60 && !grenade.isRemoved(); i++) {
            grenade.tick();
        }

        reportExplosions(grenade);
    }

    private static BlockPos platform(BlockPos center) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(center.offset(dx, 0, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        return center;
    }

    private static void reportExplosions(EntityGrenade grenade) {
        boolean grenadeGone = grenade.isRemoved();
        boolean grenadeCratered = !level.getBlockState(grenadeCrater).is(Blocks.STONE);

        System.out.println("WARSTUFF-AUDIT smoke grenade_exploded " + (grenadeGone && grenadeCratered)
                + " (gone=" + grenadeGone + ", crater=" + grenadeCratered + ")");
    }

    /**
     * Коктейль Молотова: разбивается о землю, оставляет огонь и накладывает эффект горения.
     * Сущность тикаем вручную - на сервере без игроков чанки не тикают.
     */
    private static void checkMolotov() {
        level.getEntitiesOfClass(EntityMolotov.class, wideArea()).forEach(Entity::discard);
        BlockPos origin = platform(nearSpawn(20, -20));
        EntityMolotov molotov = new EntityMolotov(level, fakePlayer());
        molotov.setPos(origin.getX() + 0.5, origin.getY() + 3.0, origin.getZ() + 0.5);
        molotov.setDeltaMovement(0.0, -1.0, 0.0);
        level.addFreshEntity(molotov);
        for (int i = 0; i < 40 && !molotov.isRemoved(); i++) {
            molotov.tick();
        }

        boolean fire = false;
        for (int dx = -3; dx <= 3 && !fire; dx++) {
            for (int dy = -1; dy <= 2 && !fire; dy++) {
                for (int dz = -3; dz <= 3 && !fire; dz++) {
                    if (level.getBlockState(origin.offset(dx, dy, dz)).is(Blocks.FIRE)) {
                        fire = true;
                    }
                }
            }
        }

        System.out.println("WARSTUFF-AUDIT smoke molotov " + (molotov.isRemoved() && fire)
                + " (gone=" + molotov.isRemoved() + ", fire=" + fire + ")");
    }

    /**
     * Дымовая граната: после фитиля не взрывается, а дымит; живые в облаке получают
     * слепоту и собственный эффект warstuff:smoked. Свидетель - стойка для брони.
     */
    private static void checkSmokeGrenade() {
        level.getEntitiesOfClass(EntitySmokeGrenade.class, wideArea()).forEach(Entity::discard);
        BlockPos origin = platform(nearSpawn(28, -28));
        EntitySmokeGrenade smoke = new EntitySmokeGrenade(level, fakePlayer(),
                ((wThrowable) WItems.SMOKE_GRENADE.get()).stats());
        smoke.setPos(origin.getX() + 0.5, origin.getY() + 1.0, origin.getZ() + 0.5);
        level.addFreshEntity(smoke);

        ArmorStand witness = new ArmorStand(EntityType.ARMOR_STAND, level);
        witness.setPos(origin.getX() + 2.0, origin.getY() + 1.0, origin.getZ() + 0.5);
        level.addFreshEntity(witness);

        ArmorStand covered = new ArmorStand(EntityType.ARMOR_STAND, level);
        covered.setPos(origin.getX() + .5, origin.getY() + 1, origin.getZ() + 3.5);
        level.addFreshEntity(covered);
        BlockPos wall = origin.offset(0, 1, 1);
        level.setBlockAndUpdate(wall, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(wall.above(), Blocks.BEDROCK.defaultBlockState());
        ArmorStand diagonal = new ArmorStand(EntityType.ARMOR_STAND, level);
        diagonal.setPos(origin.getX() + 5.5, origin.getY() + 1, origin.getZ() - 4.5);
        level.addFreshEntity(diagonal);
        var hunter = EntityType.ZOMBIE.create(level);
        var prey = EntityType.VILLAGER.create(level);
        hunter.setNoAi(true);
        prey.setNoAi(true);
        hunter.setPos(origin.getX() - 4.5, origin.getY() + 1, origin.getZ() + .5);
        prey.setPos(origin.getX() + 4.5, origin.getY() + 1, origin.getZ() + .5);
        level.addFreshEntity(hunter);
        level.addFreshEntity(prey);
        hunter.setTarget(prey);
        boolean seen = hunter.getTarget() == prey;
        for (int i = 0; i < 49; i++) {
            smoke.tick();
        }
        boolean exact = !smoke.isSmoking() && hunter.getTarget() == prey;
        smoke.tick();
        boolean smoking = exact && smoke.isSmoking();
        for (int i = 0; i < 20; i++) {
            smoke.tick();
        }
        boolean effects = witness.hasEffect(MobEffects.BLINDNESS) && witness.hasEffect(WEffects.SMOKED);
        double slowed = witness.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                / witness.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        boolean lost = hunter.getTarget() == null;
        hunter.setTarget(prey);
        boolean refused = hunter.getTarget() == null;
        hunter.setPos(prey.getX() - 2, prey.getY(), prey.getZ());
        hunter.setTarget(prey);
        boolean close = hunter.getTarget() == prey;
        hunter.setPos(origin.getX() - 4.5, origin.getY() + 1, origin.getZ() + .5);
        hunter.setTarget(null);
        for (int i = 20; i < 239; i++) smoke.tick();
        boolean alive = !smoke.isRemoved() && !covered.hasEffect(WEffects.SMOKED)
                && !diagonal.hasEffect(WEffects.SMOKED);
        smoke.tick();
        boolean expired = smoke.isRemoved();
        hunter.setTarget(prey);
        boolean found = hunter.getTarget() == prey;
        hunter.discard();
        prey.discard();
        System.out.println("WARSTUFF-AUDIT smoke smoke_hides "
                + (seen && lost && refused && close && found && Math.abs(slowed - .95) < .001)
                + " (seen=" + seen + ", lost=" + lost + ", refused=" + refused + ", close=" + close
                + ", found=" + found + ", speed=" + slowed + ")");
        covered.discard();
        diagonal.discard();
        level.removeBlock(wall, false);
        level.removeBlock(wall.above(), false);
        boolean noCrater = level.getBlockState(origin).is(Blocks.STONE);

        System.out.println("WARSTUFF-AUDIT smoke smoke_grenade "
                + (smoking && effects && alive && expired && noCrater)
                + " (smoking=" + smoking + ", effects=" + effects + ", coverAndLifetime=" + (alive && expired)
                + ", noCrater=" + noCrater + ")");

        witness.discard();
        smoke.discard();
    }

    /** Ключи перевода в строках тултипа предмета (для проверки характеристик). */
    private static List<String> tooltipKeys(ItemStack stack) {
        List<Component> lines = stack.getTooltipLines(Item.TooltipContext.of(level), null,
                TooltipFlag.Default.NORMAL);
        List<String> out = new ArrayList<>();
        for (Component line : lines) {
            if (line.getContents() instanceof TranslatableContents translatable) {
                out.add(translatable.getKey());
            } else {
                out.add("text:" + line.getString());
            }
        }
        return out;
    }

    private static boolean hasAll(List<String> actual, String... expected) {
        for (String key : expected) {
            if (!actual.contains(key)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Тултипы: у взрывчатки есть фитиль, радиус взрыва, осколки/огонь/дым; у аптечек,
     * еды и фляги - свои характеристики; у палатки и светильника - подсказка по ПКМ;
     * у ножей и брони - ванильные строки атрибутов (урон, броня).
     */
    private static void checkTooltips() {
        List<String> bomb = tooltipKeys(new ItemStack(WItems.BOMB.get()));
        List<String> grenade = tooltipKeys(new ItemStack(WItems.GRENADE.get()));
        List<String> molotov = tooltipKeys(new ItemStack(WItems.MOLOTOV.get()));
        List<String> smoke = tooltipKeys(new ItemStack(WItems.SMOKE_GRENADE.get()));
        List<String> flashbang = tooltipKeys(new ItemStack(WItems.FLASHBANG.get()));
        List<String> medkit = tooltipKeys(new ItemStack(WItems.SMALL_MEDKIT.get()));
        List<String> canteen = tooltipKeys(new ItemStack(WItems.WATER_CANTEEN_FULL.get()));
        List<String> mre = tooltipKeys(new ItemStack(WItems.MRE.get()));
        List<String> tent = tooltipKeys(new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "wfsmalltent"))));
        List<String> bunker = tooltipKeys(new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "wfbunker"))));
        List<String> light = tooltipKeys(new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "wcarbonlighton"))));
        List<String> knife = tooltipKeys(new ItemStack(WItems.KNIFE.get()));
        List<String> armor = tooltipKeys(new ItemStack(WItems.WF_BODY.get()));
        List<String> locator = tooltipKeys(new ItemStack(WItems.BUNKER_LOCATOR.get()));

        boolean stats = hasAll(bomb, "tooltip.warstuff.fuse", "tooltip.warstuff.blast_radius",
                        "tooltip.warstuff.throwable")
                && hasAll(grenade, "tooltip.warstuff.fuse", "tooltip.warstuff.blast_radius",
                        "tooltip.warstuff.fragments", "tooltip.warstuff.throwable")
                && hasAll(molotov, "tooltip.warstuff.impact_break", "tooltip.warstuff.fire_radius",
                        "tooltip.warstuff.fire_damage", "tooltip.warstuff.burn_time",
                        "tooltip.warstuff.throwable")
                && hasAll(smoke, "tooltip.warstuff.fuse", "tooltip.warstuff.smoke_radius",
                        "tooltip.warstuff.smoke_time", "tooltip.warstuff.smoke_effect")
                && hasAll(flashbang, "tooltip.warstuff.fuse", "tooltip.warstuff.flash_radius",
                        "tooltip.warstuff.blind_time", "tooltip.warstuff.nausea_time",
                        "tooltip.warstuff.stun_time", "tooltip.warstuff.no_damage",
                        "tooltip.warstuff.throwable")
                && hasAll(medkit, "tooltip.warstuff.heal", "tooltip.warstuff.regen")
                && hasAll(canteen, "tooltip.warstuff.cures")
                && hasAll(mre, "tooltip.warstuff.hunger", "tooltip.warstuff.saturation")
                && hasAll(tent, "tooltip.warstuff.camp_place", "tooltip.warstuff.camp_fold")
                && hasAll(bunker, "tooltip.warstuff.bunker_hatch", "tooltip.warstuff.bunker_world_only")
                && !bunker.contains("tooltip.warstuff.camp_place") && !bunker.contains("tooltip.warstuff.camp_fold")
                && hasAll(light, "tooltip.warstuff.toggle")
                && hasAll(locator, "tooltip.warstuff.locator_find", "tooltip.warstuff.locator_tp");
        boolean knifeAttr = knife.stream().anyMatch(k -> k.startsWith("item.modifiers."));
        boolean armorAttr = armor.stream().anyMatch(k -> k.startsWith("item.modifiers."));

        System.out.println("WARSTUFF-AUDIT smoke tooltips " + (stats && knifeAttr && armorAttr)
                + " (stats=" + stats + ", knifeAttr=" + knifeAttr + ", armorAttr=" + armorAttr
                + ", locator=" + hasAll(locator, "tooltip.warstuff.locator_find", "tooltip.warstuff.locator_tp") + ")");
    }

    /** Аргументы строки тултипа с данным ключом (для проверки конкретных цифр). */
    private static List<String> tooltipStatArgs(ItemStack stack, String key) {
        List<Component> lines = stack.getTooltipLines(Item.TooltipContext.of(level), null,
                TooltipFlag.Default.NORMAL);
        for (Component line : lines) {
            if (line.getContents() instanceof TranslatableContents tc && tc.getKey().equals(key)) {
                List<String> args = new ArrayList<>();
                for (Object arg : tc.getArgs()) {
                    args.add(String.valueOf(arg));
                }
                return args;
            }
        }
        return List.of();
    }

    /**
     * Гранаты различаются по мощности и осколкам (2.1): Mk2 - лёгкая, M67 - базовая,
     * золотая M67 - усиленная с коротким фитилём. Проверяем цифры в ThrowStats, аргументы
     * тултипа и реальное время фитиля: за 45 тиков золотая (40) уже взорвалась, а Mk2 (50)
     * ещё нет.
     */
    private static void checkGrenadeTiers() {
        wThrowable mk2Item = (wThrowable) WItems.GRENADE.get();
        wThrowable m67Item = (wThrowable) WItems.GRENADE_M67.get();
        wThrowable goldItem = (wThrowable) WItems.GRENADE_M67_GOLD.get();

        boolean statsOk = mk2Item.stats().equals(new ThrowStats(3.5F, 50, 5.0F, 5.0))
                && m67Item.stats().equals(new ThrowStats(4.0F, 50, 6.0F, 6.0))
                && goldItem.stats().equals(new ThrowStats(4.5F, 40, 8.0F, 7.0));

        boolean tooltipOk = tooltipStatArgs(new ItemStack(mk2Item), "tooltip.warstuff.fuse").equals(List.of("2.5"))
                && tooltipStatArgs(new ItemStack(mk2Item), "tooltip.warstuff.blast_radius").equals(List.of("3.5"))
                && tooltipStatArgs(new ItemStack(mk2Item), "tooltip.warstuff.fragments").equals(List.of("5", "5"))
                && tooltipStatArgs(new ItemStack(m67Item), "tooltip.warstuff.fuse").equals(List.of("2.5"))
                && tooltipStatArgs(new ItemStack(m67Item), "tooltip.warstuff.blast_radius").equals(List.of("4"))
                && tooltipStatArgs(new ItemStack(m67Item), "tooltip.warstuff.fragments").equals(List.of("6", "6"))
                && tooltipStatArgs(new ItemStack(goldItem), "tooltip.warstuff.fuse").equals(List.of("2"))
                && tooltipStatArgs(new ItemStack(goldItem), "tooltip.warstuff.blast_radius").equals(List.of("4.5"))
                && tooltipStatArgs(new ItemStack(goldItem), "tooltip.warstuff.fragments").equals(List.of("8", "7"));

        level.getEntitiesOfClass(EntityGrenade.class, wideArea()).forEach(Entity::discard);
        FakePlayer user = fakePlayer();
        BlockPos pad = platform(nearSpawn(-36, -52));
        user.stopUsingItem();
        user.setPos(level.getSharedSpawnPos().getX() + .5, TEST_Y, level.getSharedSpawnPos().getZ() + .5);
        user.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(mk2Item));
        ItemStack held = user.getMainHandItem();
        mk2Item.use(level, user, InteractionHand.MAIN_HAND);
        boolean windup = user.isUsingItem() && held.getUseDuration(user) == 5;
        held.finishUsingItem(level, user);
        user.stopUsingItem();
        var launched = level.getEntitiesOfClass(EntityGrenade.class, wideArea());
        boolean release = windup && held.isEmpty() && launched.size() == 1;
        launched.forEach(Entity::discard);

        BlockPos wall = pad.above().east();
        var original = level.getBlockState(wall);
        level.setBlockAndUpdate(wall, Blocks.IRON_BLOCK.defaultBlockState());
        EntityGrenade test = new EntityGrenade(level, user, mk2Item.stats());
        test.setPos(pad.getX() + .5, pad.getY() + 1.1, pad.getZ() + .5);
        test.setDeltaMovement(.45, -.18, 0);
        test.tick();
        var bounce = test.getDeltaMovement();
        boolean reflected = Math.abs(bounce.x + .45 * .16) < 1E-6 && bounce.y > 0;

        // Косой удар в воздухе: короткий отскок от стены, трение вдоль неё, без подброса.
        EntityGrenade glancing = new EntityGrenade(level, user, mk2Item.stats());
        glancing.setPos(pad.getX() + .5, pad.getY() + 1.25, pad.getZ() + .5);
        glancing.setDeltaMovement(1.5, .05, .4);
        glancing.tick();
        Vec3 deflected = glancing.getDeltaMovement();
        boolean softWall = Math.abs(deflected.x + .19) < 1E-6
                && Math.abs(deflected.z - .4 * .98 * .78) < 1E-6
                && Math.abs(deflected.y - .01 * .98) < 1E-6;
        glancing.discard();

        EntityGrenade brush = new EntityGrenade(level, user, mk2Item.stats());
        brush.setPos(wall.getX() - brush.getBbWidth() / 2.0 - .01, pad.getY() + 1.25, pad.getZ() + .5);
        brush.setDeltaMovement(.05, .04, .02);
        brush.tick();
        boolean brushStopped = brush.getDeltaMovement().x == 0
                && Math.abs(brush.getDeltaMovement().z - .02 * .98 * .78) < 1E-6;
        brush.discard();
        level.setBlockAndUpdate(wall, original);
        for (int i = 0; i < 25; ++i) {
            test.tick();
        }
        boolean stopped = test.getDeltaMovement().lengthSqr() < 1E-6;
        test.discard();

        // Проверка фитиля на практике.
        BlockPos goldPos = platform(nearSpawn(-40, -40));
        EntityGrenade gold = new EntityGrenade(level, fakePlayer(), goldItem.stats());
        gold.setPos(goldPos.getX() + 0.5, goldPos.getY() + 2.0, goldPos.getZ() + 0.5);
        gold.setDeltaMovement(0.0, 0.0, 0.0);
        level.addFreshEntity(gold);

        BlockPos mk2Pos = platform(nearSpawn(-40, -60));
        EntityGrenade mk2 = new EntityGrenade(level, fakePlayer(), mk2Item.stats());
        mk2.setPos(mk2Pos.getX() + 0.5, mk2Pos.getY() + 2.0, mk2Pos.getZ() + 0.5);
        mk2.setDeltaMovement(0.0, 0.0, 0.0);
        level.addFreshEntity(mk2);

        for (int i = 0; i < 39; i++) {
            if (!gold.isRemoved()) {
                gold.tick();
            }
            if (!mk2.isRemoved()) {
                mk2.tick();
            }
        }
        boolean fuseOk = !gold.isRemoved() && !mk2.isRemoved();
        gold.tick();
        mk2.tick();
        fuseOk &= gold.isRemoved() && !mk2.isRemoved();
        for (int i = 40; i < 49 && !mk2.isRemoved(); ++i) mk2.tick();
        fuseOk &= !mk2.isRemoved();
        mk2.tick();
        fuseOk &= mk2.isRemoved();
        mk2.discard();

        boolean ok = statsOk && tooltipOk && fuseOk && release && reflected && softWall && brushStopped && stopped;
        System.out.println("WARSTUFF-AUDIT smoke grenade_tiers " + ok
                + " (stats=" + statsOk + ", tooltip=" + tooltipOk + ", fuse=" + fuseOk
                + ", windup=" + windup + ", spent=" + held.isEmpty() + ", count=" + launched.size()
                + ", release=" + release + ", bounce=" + reflected + ", softWall=" + softWall
                + ", brush=" + brushStopped + ", stopped=" + stopped + ")");
    }

    /** Свои звуки разворота конструкций зарегистрированы (файлы проверяет validate_assets.py). */
    private static void checkDeploySounds() {
        boolean tent = BuiltInRegistries.SOUND_EVENT.get(
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "tent.deploy")) != null;
        boolean bunker = BuiltInRegistries.SOUND_EVENT.get(
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "bunker.deploy")) != null;
        System.out.println("WARSTUFF-AUDIT smoke deploy_sounds " + (tent && bunker)
                + " (tent=" + tent + ", bunker=" + bunker + ")");
    }

    /** Настройка разрушения блоков: с выключенной взрыв ранит, но земля остаётся целой. */
    private static void checkBlockDamageSwitch() {
        BlockPos origin = platform(nearSpawn(18, -8));
        boolean[] broken = new boolean[2];
        boolean[] hurt = new boolean[2];
        try {
            for (int round = 0; round < 2; round++) {
                WConfig.setBlockDamageForAudit(round == 1);
                BlockPos dirt = origin.offset(1, 1, 0);
                level.setBlockAndUpdate(dirt, Blocks.DIRT.defaultBlockState());
                var pig = EntityType.PIG.create(level);
                pig.setPos(origin.getX() - 1.5, origin.getY() + 1, origin.getZ() + .5);
                level.addFreshEntity(pig);
                float health = pig.getHealth();
                EntityGrenade grenade = new EntityGrenade(level, fakePlayer(), ((wThrowable) WItems.GRENADE.get()).stats());
                grenade.setPos(origin.getX() + .5, origin.getY() + 1, origin.getZ() + .5);
                level.addFreshEntity(grenade);
                for (int i = 0; i < 60 && !grenade.isRemoved(); i++) grenade.tick();
                broken[round] = level.getBlockState(dirt).isAir();
                hurt[round] = pig.getHealth() < health;
                pig.discard();
                grenade.discard();
                level.removeBlock(dirt, false);
            }
        } finally {
            WConfig.setBlockDamageForAudit(true);
        }
        platform(origin);
        System.out.println("WARSTUFF-AUDIT smoke block_damage_switch "
                + (!broken[0] && broken[1] && hurt[0] && hurt[1])
                + " (off=" + broken[0] + ", on=" + broken[1] + ", hurts=" + (hurt[0] && hurt[1]) + ")");
    }

    /**
     * Флешбанг: после фитиля не взрывается и не наносит урона, а слепит и мутит живых
     * в радиусе 7 блоков. Свидетель в 1.5 блока получает слепоту и тошноту, дальний
     * (в 8.5 блока) - нет, блок на месте, здоровье свидетеля не изменилось.
     */
    private static void checkFlashbang() {
        level.getEntitiesOfClass(EntityFlashbang.class, wideArea()).forEach(Entity::discard);
        // Площадка должна быть в тикающих спавн-чанках (по умолчанию радиус 2), иначе секции
        // сущностей недоступны в запросах по AABB и манекены не находятся.
        BlockPos origin = platform(nearSpawn(18, -8));
        EntityFlashbang flash = new EntityFlashbang(level, fakePlayer(),
                ((wThrowable) WItems.FLASHBANG.get()).stats());
        flash.setPos(origin.getX() + 0.5, origin.getY() + 1.0, origin.getZ() + 0.5);
        flash.setDeltaMovement(0.0, 0.0, 0.0);
        level.addFreshEntity(flash);

        ArmorStand witness = new ArmorStand(EntityType.ARMOR_STAND, level);
        witness.setPos(origin.getX() + 2.0, origin.getY() + 1.0, origin.getZ() + 0.5);
        level.addFreshEntity(witness);
        float hpBefore = witness.getHealth();

        ArmorStand farWitness = new ArmorStand(EntityType.ARMOR_STAND, level);
        farWitness.setPos(origin.getX() + 9.0, origin.getY() + 1.0, origin.getZ() + 0.5);
        level.addFreshEntity(farWitness);

        var zombie = EntityType.ZOMBIE.create(level);
        zombie.setPos(origin.getX() - 1.0, origin.getY() + 1.0, origin.getZ() + 0.5);
        level.addFreshEntity(zombie);
        double pace = zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        zombie.setTarget(witness);

        for (int i = 0; i < 60; i++) {
            if (!flash.isRemoved()) {
                flash.tick();
            }
        }

        boolean frozen = warstuff.entity.MobSenses.stunned(zombie) && zombie.getTarget() == null
                && zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == 0;
        zombie.setTarget(witness);
        frozen &= zombie.getTarget() == null;
        // Часы вперёд на три секунды: моб должен прийти в себя и снова брать цель.
        var clock = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
        long now = level.getGameTime();
        clock.setGameTime(now + EntityFlashbang.MOB_FREEZE_TICKS);
        warstuff.entity.MobSenses.tick(new net.neoforged.neoforge.event.tick.LevelTickEvent.Pre(() -> true, level));
        boolean awake = !warstuff.entity.MobSenses.stunned(zombie)
                && zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == pace;
        clock.setGameTime(now);
        zombie.setTarget(witness);
        awake &= zombie.getTarget() == witness;
        zombie.discard();
        System.out.println("WARSTUFF-AUDIT smoke flash_stun " + (frozen && awake)
                + " (frozen=" + frozen + ", awake=" + awake + ")");

        boolean gone = flash.isRemoved();
        boolean blind = witness.hasEffect(MobEffects.BLINDNESS);
        boolean nausea = witness.hasEffect(MobEffects.CONFUSION);
        boolean stun = witness.hasEffect(WEffects.FLASHED);
        boolean undamaged = witness.getHealth() == hpBefore;
        boolean farSafe = !farWitness.hasEffect(MobEffects.BLINDNESS)
                && !farWitness.hasEffect(MobEffects.CONFUSION)
                && !farWitness.hasEffect(WEffects.FLASHED);
        boolean noCrater = level.getBlockState(origin).is(Blocks.STONE);

        System.out.println("WARSTUFF-AUDIT smoke flashbang "
                + (gone && blind && nausea && stun && undamaged && farSafe && noCrater)
                + " (gone=" + gone + ", blind=" + blind + ", nausea=" + nausea + ", stun=" + stun
                + ", undamaged=" + undamaged + ", farSafe=" + farSafe + ", noCrater=" + noCrater + ")");

        witness.discard();
        farWitness.discard();
        flash.discard();
    }

    /**
     * Полевая база (4.2.0): складная кровать, соединяемые полевые столы, армейский шкафчик,
     * стойка снаряжения с мгновенной сменой комплекта, переносной прожектор с лучом 14 м,
     * маскировочные сети 2x2/3x3/5x5, штабной радиопередатчик и настенная разведкарта
     * с общим просмотром и выбором цели без выдачи личных достижений разведки.
     */
    private static void checkFieldBase() {
        BlockPos base = platform(nearSpawn(-56, 20));
        forceChunks(base.offset(-16, 0, -16), base.offset(16, 0, 16));
        clearBox(base, -8, 16, 1, 8, -8, 10);
        for (int x = -8; x <= 16; x++) {
            for (int z = -8; z <= 10; z++) {
                level.setBlock(base.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        FakePlayer player = fakePlayer();
        boolean prevCreative = player.getAbilities().instabuild;
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        player.setShiftKeyDown(false);

        try {
            // 1. Складная кровать: 2 блока, точка возрождения и складывание через Shift+ПКМ.
            BlockPos cotFoot = base.offset(-4, 1, 0);
            BlockPos cotHead = cotFoot.north();
            BlockState cotState = WBlocks.FIELD_COT.get().defaultBlockState()
                    .setValue(FieldCotBlock.FACING, Direction.NORTH)
                    .setValue(FieldCotBlock.PART, BedPart.FOOT);
            level.setBlock(cotFoot, cotState, Block.UPDATE_ALL);
            WBlocks.FIELD_COT.get().setPlacedBy(level, cotFoot, cotState, player, new ItemStack(WItems.FIELD_COT.get()));
            boolean cotPlaced = level.getBlockState(cotFoot).is(WBlocks.FIELD_COT.get())
                    && level.getBlockState(cotHead).is(WBlocks.FIELD_COT.get())
                    && level.getBlockState(cotHead).getValue(FieldCotBlock.PART) == BedPart.HEAD
                    && WBlocks.FIELD_COT.get().isBed(level.getBlockState(cotHead), level, cotHead, player)
                    && WTriggers.fired("field_base_hq") > 0;
            player.setPos(cotFoot.getX() + 0.5, cotFoot.getY(), cotFoot.getZ() + 1.5);
            level.getBlockState(cotFoot).useWithoutItem(level, player,
                    new BlockHitResult(Vec3.atCenterOf(cotFoot), Direction.UP, cotFoot, false));
            boolean cotSpawn = cotHead.equals(player.getRespawnPosition());
            if (player.isSleeping()) player.stopSleeping();
            player.setShiftKeyDown(true);
            level.getBlockState(cotFoot).useWithoutItem(level, player,
                    new BlockHitResult(Vec3.atCenterOf(cotFoot), Direction.UP, cotFoot, false));
            player.setShiftKeyDown(false);
            boolean cotFolded = level.getBlockState(cotFoot).isAir() && level.getBlockState(cotHead).isAir()
                    && player.getInventory().countItem(WItems.FIELD_COT.get()) == 1;
            boolean cotOk = cotPlaced && cotSpawn && cotFolded;

            // 2. Полевой стол: автоматическое соединение 3 столов в ряд + встроенный верстак.
            BlockPos t1 = base.offset(-2, 1, 2);
            BlockPos t2 = base.offset(-1, 1, 2);
            BlockPos t3 = base.offset(0, 1, 2);
            BlockState baseTable = WBlocks.FIELD_TABLE.get().defaultBlockState()
                    .setValue(FieldTableBlock.FACING, Direction.NORTH);
            level.setBlock(t1, baseTable, Block.UPDATE_ALL);
            level.setBlock(t2, baseTable, Block.UPDATE_ALL);
            level.setBlock(t3, baseTable, Block.UPDATE_ALL);
            // Пересчёт соединений через updateShape.
            for (BlockPos tp : new BlockPos[]{t1, t2, t3}) {
                BlockState cur = level.getBlockState(tp);
                cur = cur.updateShape(Direction.WEST, level.getBlockState(tp.west()), level, tp, tp.west());
                cur = cur.updateShape(Direction.EAST, level.getBlockState(tp.east()), level, tp, tp.east());
                level.setBlock(tp, cur, Block.UPDATE_ALL);
            }
            boolean tablesConnected = !level.getBlockState(t1).getValue(FieldTableBlock.LEFT)
                    && level.getBlockState(t1).getValue(FieldTableBlock.RIGHT)
                    && level.getBlockState(t2).getValue(FieldTableBlock.LEFT)
                    && level.getBlockState(t2).getValue(FieldTableBlock.RIGHT)
                    && level.getBlockState(t3).getValue(FieldTableBlock.LEFT)
                    && !level.getBlockState(t3).getValue(FieldTableBlock.RIGHT);
            var tableProvider = level.getBlockState(t2).getMenuProvider(level, t2);
            var tableMenuInst = tableProvider != null ? tableProvider.createMenu(1, player.getInventory(), player) : null;
            player.setPos(t2.getX() + 0.5, t2.getY(), t2.getZ() + 1.5);
            boolean tableMenu = tableMenuInst != null && tableMenuInst.stillValid(player);
            boolean tableOk = tablesConnected && tableMenu;

            // 3. Армейский шкафчик: 2 блока, 27 слотов, синхронное OPEN и NBT.
            BlockPos lockPos = base.offset(3, 1, 2);
            BlockState lockState = WBlocks.ARMY_LOCKER.get().defaultBlockState()
                    .setValue(ArmyLockerBlock.FACING, Direction.NORTH)
                    .setValue(ArmyLockerBlock.HALF, DoubleBlockHalf.LOWER);
            level.setBlock(lockPos, lockState, Block.UPDATE_ALL);
            WBlocks.ARMY_LOCKER.get().setPlacedBy(level, lockPos, lockState, player, new ItemStack(WItems.ARMY_LOCKER.get()));
            boolean lockerOk = false;
            if (level.getBlockEntity(lockPos) instanceof ArmyLockerBlockEntity locker) {
                locker.setItem(0, new ItemStack(WItems.MRE.get(), 4));
                locker.setItem(26, new ItemStack(WItems.ANTIDOTE.get(), 2));
                locker.startOpen(player);
                boolean bothOpen = level.getBlockState(lockPos).getValue(ArmyLockerBlock.OPEN)
                        && level.getBlockState(lockPos.above()).getValue(ArmyLockerBlock.OPEN);
                locker.stopOpen(player);
                boolean bothClosed = !level.getBlockState(lockPos).getValue(ArmyLockerBlock.OPEN)
                        && !level.getBlockState(lockPos.above()).getValue(ArmyLockerBlock.OPEN);
                CompoundTag saved = locker.saveWithoutMetadata(level.registryAccess());
                ArmyLockerBlockEntity restored = new ArmyLockerBlockEntity(lockPos, level.getBlockState(lockPos));
                restored.loadWithComponents(saved, level.registryAccess());
                lockerOk = locker.getContainerSize() == 27 && bothOpen && bothClosed
                        && restored.getItem(0).getCount() == 4 && restored.getItem(26).is(WItems.ANTIDOTE.get());
                locker.clearContent();
            }

            // 4. Стойка для снаряжения: 2 блока, мгновенный обмен полных комплектов (Лесной <-> Химзащита) + NBT.
            BlockPos rackPos = base.offset(5, 1, 2);
            BlockState rackState = WBlocks.GEAR_RACK.get().defaultBlockState()
                    .setValue(GearRackBlock.FACING, Direction.NORTH)
                    .setValue(GearRackBlock.HALF, DoubleBlockHalf.LOWER);
            level.setBlock(rackPos, rackState, Block.UPDATE_ALL);
            WBlocks.GEAR_RACK.get().setPlacedBy(level, rackPos, rackState, player, new ItemStack(WItems.GEAR_RACK.get()));
            boolean rackOk = false;
            if (level.getBlockEntity(rackPos) instanceof GearRackBlockEntity rack) {
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(WItems.WF_HELMET.get()));
                player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(WItems.WF_BODY.get()));
                player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(WItems.WF_LEGS.get()));
                player.setItemSlot(EquipmentSlot.FEET, new ItemStack(WItems.WF_BOOTS.get()));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WItems.KNIFE.get()));
                rack.swapLoadout(player);
                boolean storedForest = player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                        && rack.getItem(GearRackBlockEntity.SLOT_HEAD).is(WItems.WF_HELMET.get())
                        && rack.getItem(GearRackBlockEntity.SLOT_CHEST).is(WItems.WF_BODY.get())
                        && rack.getItem(GearRackBlockEntity.SLOT_WEAPON).is(WItems.KNIFE.get())
                        && WTriggers.fired("field_base_rack") > 0;
                // Надеваем химзащиту + противогаз + газоанализатор и меняемся одним кликом!
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(WItems.GAS_MASK.get()));
                player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(WItems.HAZMAT_BODY.get()));
                player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(WItems.HAZMAT_LEGS.get()));
                player.setItemSlot(EquipmentSlot.FEET, new ItemStack(WItems.HAZMAT_BOOTS.get()));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WItems.GAS_ANALYZER.get()));
                rack.swapLoadout(player);
                boolean swappedKits = player.getItemBySlot(EquipmentSlot.HEAD).is(WItems.WF_HELMET.get())
                        && player.getMainHandItem().is(WItems.KNIFE.get())
                        && rack.getItem(GearRackBlockEntity.SLOT_HEAD).is(WItems.GAS_MASK.get())
                        && rack.getItem(GearRackBlockEntity.SLOT_CHEST).is(WItems.HAZMAT_BODY.get())
                        && rack.getItem(GearRackBlockEntity.SLOT_WEAPON).is(WItems.GAS_ANALYZER.get());
                CompoundTag savedRack = rack.saveWithoutMetadata(level.registryAccess());
                GearRackBlockEntity restoredRack = new GearRackBlockEntity(rackPos, level.getBlockState(rackPos));
                restoredRack.loadWithComponents(savedRack, level.registryAccess());
                rackOk = storedForest && swappedKits
                        && restoredRack.getItem(GearRackBlockEntity.SLOT_HEAD).is(WItems.GAS_MASK.get())
                        && restoredRack.getItem(GearRackBlockEntity.SLOT_WEAPON).is(WItems.GAS_ANALYZER.get());
                rack.clearContent();
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
                player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }

            // 5. Переносной прожектор: луч на 14 м, остановка стеной, переключение и упаковка.
            BlockPos flPos = base.offset(0, 1, -4);
            BlockState flState = WBlocks.FIELD_FLOODLIGHT.get().defaultBlockState()
                    .setValue(FieldFloodlightBlock.FACING, Direction.EAST)
                    .setValue(FieldFloodlightBlock.LIT, true);
            level.setBlock(flPos, flState, Block.UPDATE_ALL);
            BlockPos wallPos = flPos.east(8);
            level.setBlock(wallPos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            FieldFloodlightBlockEntity.projectBeam(level, flPos, flState);
            boolean beamWorks = level.getBlockState(flPos).getLightEmission(level, flPos) == 15
                    && level.getBlockState(flPos.east(3)).is(WBlocks.FLASHLIGHT_LIGHT.get())
                    && level.getBlockState(flPos.east(7)).is(WBlocks.FLASHLIGHT_LIGHT.get())
                    && !level.getBlockState(flPos.east(11)).is(WBlocks.FLASHLIGHT_LIGHT.get());
            level.getBlockState(flPos).useWithoutItem(level, player,
                    new BlockHitResult(Vec3.atCenterOf(flPos), Direction.UP, flPos, false));
            boolean toggledOff = !level.getBlockState(flPos).getValue(FieldFloodlightBlock.LIT);
            player.getInventory().clearContent();
            player.setShiftKeyDown(true);
            level.getBlockState(flPos).useWithoutItem(level, player,
                    new BlockHitResult(Vec3.atCenterOf(flPos), Direction.UP, flPos, false));
            player.setShiftKeyDown(false);
            boolean packedUp = level.getBlockState(flPos).isAir()
                    && player.getInventory().countItem(WItems.FIELD_FLOODLIGHT.get()) == 1;
            boolean floodlightOk = beamWorks && toggledOff && packedUp;

            // 6. Маскировочные сети разных размеров (2x2, 3x3, 5x5): разворот и сворачивание без дюпа.
            boolean camoNetsOk = true;
            for (var entry : List.of(
                    new Object[]{WItems.CAMO_NET_SMALL.get(), 4, base.offset(-5, 0, -4)},
                    new Object[]{WItems.CAMO_NET_MEDIUM.get(), 9, base.offset(-5, 0, 5)},
                    new Object[]{WItems.CAMO_NET_LARGE.get(), 25, base.offset(4, 0, 6)})) {
                Item kit = (Item) entry[0];
                int expectedTiles = (int) entry[1];
                BlockPos ground = (BlockPos) entry[2];
                player.getInventory().clearContent();
                ItemStack stack = new ItemStack(kit, 1);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                var ctx = new net.minecraft.world.item.context.UseOnContext(level, player, InteractionHand.MAIN_HAND, stack,
                        new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false));
                kit.useOn(ctx);
                int found = 0;
                BlockPos anyTile = null;
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        BlockPos p = ground.offset(dx, 3, dz);
                        if (level.getBlockState(p).is(WBlocks.CAMO_NET_CANOPY.get())) {
                            found++;
                            anyTile = p;
                        }
                    }
                }
                boolean deployed = found == expectedTiles && stack.isEmpty() && anyTile != null;
                boolean folded = false;
                if (anyTile != null) {
                    player.setShiftKeyDown(true);
                    level.getBlockState(anyTile).useWithoutItem(level, player,
                            new BlockHitResult(Vec3.atCenterOf(anyTile), Direction.DOWN, anyTile, false));
                    player.setShiftKeyDown(false);
                    int rem = 0;
                    for (int dx = -3; dx <= 3; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                            if (level.getBlockState(ground.offset(dx, 3, dz)).is(WBlocks.CAMO_NET_CANOPY.get())) rem++;
                        }
                    }
                    folded = rem == 0 && player.getInventory().countItem(kit) == 1;
                }
                camoNetsOk &= deployed && folded;
            }

            // 7. Настенная разведкарта + штабной радиопередатчик + проверка "просмотр НЕ выдаёт личные достижения"!
            BlockPos wallBack = base.offset(0, 2, -1);
            level.setBlock(wallBack, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
            BlockPos wallMapPos = wallBack.south();
            level.setBlock(wallMapPos, WBlocks.WALL_RECON_MAP.get().defaultBlockState()
                    .setValue(WallReconMapBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
            BlockPos txPos = base.offset(0, 2, 2);
            level.setBlock(txPos, WBlocks.FIELD_TRANSMITTER.get().defaultBlockState()
                    .setValue(FieldTransmitterBlock.FACING, Direction.SOUTH)
                    .setValue(FieldTransmitterBlock.ACTIVE, true), Block.UPDATE_ALL);

            boolean wallMapOk = false;
            boolean noAchLeak = false;
            boolean transmitterOk = false;
            if (level.getBlockEntity(wallMapPos) instanceof WallReconMapBlockEntity wm
                    && level.getBlockEntity(txPos) instanceof FieldTransmitterBlockEntity tx) {
                int visitsBefore = WTriggers.fired("recon_visit");
                ItemStack mapA = new ItemStack(WItems.RECON_MAP.get());
                ReconNotes.add(mapA, ReconNotes.Kind.BASE, base.getX() + 120, base.getZ() - 80);
                ReconNotes.add(mapA, ReconNotes.Kind.COMPLEX, base.getX() - 90, base.getZ() + 140);
                ReconIntel.hint(mapA, ReconNotes.Kind.TOWER, base.getX() + 200, base.getZ() + 60);
                player.setPos(wallMapPos.getX() + 0.5, base.getY() + 1, wallMapPos.getZ() + 1.5);
                wm.syncWithItem(level, player, mapA);

                // Второй игрок (без личных открытий!) просматривает настенную карту и выбирает цель.
                FakePlayer viewer = FakePlayerFactory.get(level,
                        new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("warstuff_hq_viewer".getBytes()), "HQViewer"));
                viewer.setPos(wallMapPos.getX() + 0.5, base.getY() + 1, wallMapPos.getZ() + 1.5);
                wm.openFor(level, viewer);
                int visitsAfterView = WTriggers.fired("recon_visit");
                wm.setTarget(level, viewer, false, base.getX() + 120, base.getZ() - 80, ReconNotes.Kind.BASE.ordinal());
                int visitsAfterTarget = WTriggers.fired("recon_visit");

                ItemStack board = wm.boardStack();
                boolean merged = ReconNotes.read(board).size() == 2
                        && ReconIntel.read(board).size() == 1
                        && warstuff.worldgen.ReconSurvey.tileCount(level, wm.boardId()) > 0;
                boolean targetSet = wm.hasTarget()
                        && wm.targetX() == base.getX() + 120
                        && wm.targetZ() == base.getZ() - 80
                        && wm.targetKind() == ReconNotes.Kind.BASE.ordinal()
                        && WTriggers.fired("field_base_map") > 0;

                // Проверка сохранения настенной карты в NBT.
                CompoundTag savedWm = wm.saveWithoutMetadata(level.registryAccess());
                WallReconMapBlockEntity restoredWm = new WallReconMapBlockEntity(wallMapPos, level.getBlockState(wallMapPos));
                restoredWm.loadWithComponents(savedWm, level.registryAccess());
                boolean wmSaved = restoredWm.hasTarget() && restoredWm.targetX() == wm.targetX()
                        && ReconNotes.read(restoredWm.boardStack()).size() == 2;

                wallMapOk = merged && targetSet && wmSaved;
                noAchLeak = visitsAfterView == visitsBefore && visitsAfterTarget == visitsBefore;

                // Штабной радиопередатчик находит ближайшую настенную карту и транслирует цель!
                transmitterOk = tx.findNearbyWallMap(level) == wm && tx.broadcastObjective(level, player);
            }

            // 8. Тултипы всех 10 предметов полевой базы.
            boolean tooltipsOk = hasAll(tooltipKeys(new ItemStack(WItems.FIELD_COT.get())), "tooltip.warstuff.field_cot")
                    && hasAll(tooltipKeys(new ItemStack(WItems.FIELD_TABLE.get())), "tooltip.warstuff.field_table")
                    && hasAll(tooltipKeys(new ItemStack(WItems.ARMY_LOCKER.get())), "tooltip.warstuff.army_locker")
                    && hasAll(tooltipKeys(new ItemStack(WItems.GEAR_RACK.get())), "tooltip.warstuff.gear_rack")
                    && hasAll(tooltipKeys(new ItemStack(WItems.FIELD_FLOODLIGHT.get())), "tooltip.warstuff.field_floodlight")
                    && hasAll(tooltipKeys(new ItemStack(WItems.CAMO_NET_SMALL.get())), CamoNetKitItem.TOOLTIP_KEY)
                    && hasAll(tooltipKeys(new ItemStack(WItems.CAMO_NET_MEDIUM.get())), CamoNetKitItem.TOOLTIP_KEY)
                    && hasAll(tooltipKeys(new ItemStack(WItems.CAMO_NET_LARGE.get())), CamoNetKitItem.TOOLTIP_KEY)
                    && hasAll(tooltipKeys(new ItemStack(WItems.FIELD_TRANSMITTER.get())), "tooltip.warstuff.field_transmitter")
                    && hasAll(tooltipKeys(new ItemStack(WItems.WALL_RECON_MAP.get())), "tooltip.warstuff.wall_recon_map");

            boolean ok = cotOk && tableOk && lockerOk && rackOk && floodlightOk
                    && camoNetsOk && wallMapOk && noAchLeak && transmitterOk && tooltipsOk;
            System.out.println("WARSTUFF-AUDIT smoke field_base " + ok
                    + " (cot=" + cotOk + ", table=" + tableOk + ", locker=" + lockerOk + ", rack=" + rackOk
                    + ", floodlight=" + floodlightOk + ", camoNets=" + camoNetsOk + ", wallMap=" + wallMapOk
                    + ", noAchLeak=" + noAchLeak + ", transmitter=" + transmitterOk + ", tooltips=" + tooltipsOk + ")");
        } finally {
            player.getAbilities().instabuild = prevCreative;
            player.setShiftKeyDown(false);
            player.getInventory().clearContent();
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            clearBox(base, -8, 16, 1, 8, -8, 10);
        }
    }

    /**
     * Совместная разведка (4.3.0): радиоканалы отряда, фильтр приёма и мьют отправителей,
     * временные сигналы через бинокль (45 с) и вызов помощи SOS (60 с) с истечением срока,
     * передача выбранной отметки по подтверждению без выдачи личных достижений,
     * переносной радиомаячок, выход из группы, отключение игрока и лечение товарища аптечкой/антидотом.
     */
    private static void checkCoopRecon() {
        BlockPos pad = platform(nearSpawn(-76, -24));
        forceChunks(pad.offset(-8, 0, -8), pad.offset(8, 0, 8));
        clearBox(pad, -4, 4, 1, 5, -4, 4);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlock(pad.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        FakePlayer alpha = FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("warstuff_coop_alpha".getBytes()), "ScoutAlpha"));
        FakePlayer bravo = FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("warstuff_coop_bravo".getBytes()), "MedicBravo"));
        FakePlayer charlie = FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("warstuff_coop_charlie".getBytes()), "SniperCharlie"));
        SquadRadioState state = SquadRadioState.get(level);

        for (FakePlayer fp : new FakePlayer[]{alpha, bravo, charlie}) {
            fp.getAbilities().instabuild = false;
            fp.getInventory().clearContent();
            fp.setShiftKeyDown(false);
            fp.setHealth(fp.getMaxHealth());
            fp.removeAllEffects();
            fp.setPos(pad.getX() + 0.5, pad.getY() + 1, pad.getZ() + 0.5);
        }

        try {
            long now = level.getServer().overworld().getGameTime();

            // 1. Радиоканалы отряда, глобальный приём и индивидуальный мьют отправителя.
            state.joinChannel(level, alpha, 7);
            state.joinChannel(level, bravo, 7);
            state.joinChannel(level, charlie, 7);
            state.setMuted(level, charlie, alpha.getUUID(), "ScoutAlpha", true);

            BlockPos pingPos = pad.offset(32, 0, -18);
            boolean pingSent = state.sendBinocularPing(level, alpha, pingPos);
            boolean bravoSeesPing = state.visibleSignalsFor(bravo.getUUID(), now).size() == 1
                    && state.visibleSignalsFor(bravo.getUUID(), now).get(0).pos().equals(pingPos);
            boolean charlieMuted = state.visibleSignalsFor(charlie.getUUID(), now).isEmpty()
                    && !state.canReceiveFrom(charlie.getUUID(), alpha.getUUID(), 7);
            state.setAcceptSignals(level, bravo, false);
            boolean bravoSilenced = state.visibleSignalsFor(bravo.getUUID(), now).isEmpty();
            state.setAcceptSignals(level, bravo, true);
            boolean bravoRestored = state.visibleSignalsFor(bravo.getUUID(), now).size() == 1;
            boolean channelsAndPrivacy = state.channelOf(alpha.getUUID()) == 7
                    && pingSent && bravoSeesPing && charlieMuted && bravoSilenced && bravoRestored
                    && WTriggers.fired("coop_signal") > 0;

            // 2. Вызов помощи (SOS) и истечение временных отметок (45 с пинг, 60 с SOS).
            boolean sosSent = state.sendDistressSos(level, alpha);
            boolean bothVisible = state.visibleSignalsFor(bravo.getUUID(), now).size() == 2;
            state.expireSignals(level, now + SquadRadioState.PING_DURATION_TICKS);
            List<SquadRadioState.Signal> afterPingExp = state.visibleSignalsFor(bravo.getUUID(), now + SquadRadioState.PING_DURATION_TICKS);
            boolean pingExpiredOnly = afterPingExp.size() == 1
                    && afterPingExp.get(0).kind() == SquadRadioState.SignalKind.DISTRESS_SOS;
            state.expireSignals(level, now + SquadRadioState.SOS_DURATION_TICKS);
            boolean sosExpired = state.visibleSignalsFor(bravo.getUUID(), now + SquadRadioState.SOS_DURATION_TICKS).isEmpty();
            boolean sosAndExpiry = sosSent && bothVisible && pingExpiredOnly && sosExpired;

            // 3. Передача ОДНОЙ выбранной отметки, подтверждение/отклонение получателем, 0 утечек достижений.
            ItemStack mapAlpha = new ItemStack(WItems.RECON_MAP.get());
            ReconNotes.add(mapAlpha, ReconNotes.Kind.BASE, pad.getX() + 180, pad.getZ() - 90);
            ReconNotes.add(mapAlpha, ReconNotes.Kind.COMPLEX, pad.getX() - 220, pad.getZ() + 160);
            alpha.getInventory().setItem(0, mapAlpha);

            ItemStack mapBravo = new ItemStack(WItems.RECON_MAP.get());
            bravo.getInventory().setItem(0, mapBravo);

            int visitsBefore = WTriggers.fired("recon_visit");
            int delivered = state.shareMark(level, alpha, ReconNotes.Kind.BASE.ordinal(),
                    pad.getX() + 180, pad.getZ() - 90, false, List.of(bravo, charlie));
            List<SquadRadioState.SharedMarkOffer> bravoOffers = state.pendingOffersFor(bravo.getUUID(), now);
            boolean onlyUnmutedGotOffer = delivered == 1 && bravoOffers.size() == 1
                    && state.pendingOffersFor(charlie.getUUID(), now).isEmpty();
            boolean accepted = state.respondOffer(level, bravo, bravoOffers.get(0).id(), true);
            List<ReconNotes.Mark> bravoMarks = ReconNotes.read(mapBravo);
            boolean exactMarkAdded = bravoMarks.size() == 1
                    && bravoMarks.get(0).kind() == ReconNotes.Kind.BASE
                    && bravoMarks.get(0).x() == pad.getX() + 180
                    && WTriggers.fired("recon_visit") == visitsBefore;

            // Проверка отклонения входящей отметки (COMPLEX).
            int delivered2 = state.shareMark(level, alpha, ReconNotes.Kind.COMPLEX.ordinal(),
                    pad.getX() - 220, pad.getZ() + 160, false, List.of(bravo));
            List<SquadRadioState.SharedMarkOffer> bravoOffers2 = state.pendingOffersFor(bravo.getUUID(), now);
            boolean declined = delivered2 == 1 && bravoOffers2.size() == 1
                    && state.respondOffer(level, bravo, bravoOffers2.get(0).id(), false)
                    && ReconNotes.read(mapBravo).size() == 1
                    && state.pendingOffersFor(bravo.getUUID(), now).isEmpty();
            boolean markShareNoLeak = onlyUnmutedGotOffer && accepted && exactMarkAdded && declined;

            // 4. Переносной маячок: установка -> привязка к каналу -> пауза/возобновление -> Shift+ПКМ упаковка.
            BlockPos beaconPos = pad.offset(1, 1, 0);
            BlockState beaconState = WBlocks.SQUAD_BEACON.get().defaultBlockState()
                    .setValue(SquadBeaconBlock.FACING, Direction.NORTH)
                    .setValue(SquadBeaconBlock.ACTIVE, true);
            level.setBlock(beaconPos, beaconState, Block.UPDATE_ALL);
            WBlocks.SQUAD_BEACON.get().setPlacedBy(level, beaconPos, beaconState, alpha,
                    new ItemStack(WItems.SQUAD_BEACON.get()));
            boolean beaconActive = level.getBlockEntity(beaconPos) instanceof SquadBeaconBlockEntity be
                    && be.channel() == 7
                    && state.visibleSignalsFor(bravo.getUUID(), now).stream()
                            .anyMatch(s -> s.kind() == SquadRadioState.SignalKind.PORTABLE_BEACON && s.pos().equals(beaconPos))
                    && WTriggers.fired("coop_beacon") > 0;
            // Выключаем ПКМ -> сигнал исчезает; включаем обратно -> возвращается.
            level.getBlockState(beaconPos).useWithoutItem(level, alpha,
                    new BlockHitResult(Vec3.atCenterOf(beaconPos), Direction.UP, beaconPos, false));
            boolean beaconStandby = !level.getBlockState(beaconPos).getValue(SquadBeaconBlock.ACTIVE)
                    && state.visibleSignalsFor(bravo.getUUID(), now).isEmpty();
            level.getBlockState(beaconPos).useWithoutItem(level, alpha,
                    new BlockHitResult(Vec3.atCenterOf(beaconPos), Direction.UP, beaconPos, false));
            boolean beaconResumed = level.getBlockState(beaconPos).getValue(SquadBeaconBlock.ACTIVE)
                    && state.visibleSignalsFor(bravo.getUUID(), now).size() == 1;
            // Shift + ПКМ сворачивает маячок обратно в инвентарь и удаляет ориентир.
            alpha.setShiftKeyDown(true);
            level.getBlockState(beaconPos).useWithoutItem(level, alpha,
                    new BlockHitResult(Vec3.atCenterOf(beaconPos), Direction.UP, beaconPos, false));
            alpha.setShiftKeyDown(false);
            boolean beaconPacked = level.getBlockState(beaconPos).isAir()
                    && alpha.getInventory().countItem(WItems.SQUAD_BEACON.get()) == 1
                    && state.visibleSignalsFor(bravo.getUUID(), now).isEmpty();
            boolean beaconOk = beaconActive && beaconStandby && beaconResumed && beaconPacked;

            // 5. Отключение игрока и выход из группы.
            level.setBlock(beaconPos, beaconState, Block.UPDATE_ALL);
            WBlocks.SQUAD_BEACON.get().setPlacedBy(level, beaconPos, beaconState, alpha,
                    new ItemStack(WItems.SQUAD_BEACON.get()));
            state.sendBinocularPing(level, alpha, pad.offset(-20, 0, 15));
            boolean preDisconnect = state.visibleSignalsFor(bravo.getUUID(), now).size() == 2;
            state.onDisconnect(level, alpha.getUUID());
            List<SquadRadioState.Signal> afterDisconnect = state.visibleSignalsFor(bravo.getUUID(), now);
            // После дисконнекта временный пинг очищен, а физический маячок в мире остался.
            boolean disconnectClearedTemp = afterDisconnect.size() == 1
                    && afterDisconnect.get(0).kind() == SquadRadioState.SignalKind.PORTABLE_BEACON;
            state.sendDistressSos(level, alpha);
            state.leaveChannel(level, alpha);
            boolean leaveClearedAll = state.channelOf(alpha.getUUID()) == 0
                    && state.visibleSignalsFor(bravo.getUUID(), now).isEmpty();
            boolean leaveAndDisconnect = preDisconnect && disconnectClearedTemp && leaveClearedAll;
            level.setBlock(beaconPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

            // 6. Применение аптечки, обезболивающего и антидота к товарищу.
            bravo.setHealth(8.0F);
            bravo.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            ItemStack bigMed = new ItemStack(WItems.BIG_MEDKIT.get(), 1);
            alpha.setItemInHand(InteractionHand.MAIN_HAND, bigMed);
            InteractionResult medRes = ((wMedKit) WItems.BIG_MEDKIT.get())
                    .interactLivingEntity(bigMed, alpha, bravo, InteractionHand.MAIN_HAND);
            boolean healedAlly = medRes.consumesAction()
                    && bravo.getHealth() > 8.0F
                    && !bravo.hasEffect(MobEffects.POISON)
                    && bravo.hasEffect(MobEffects.REGENERATION)
                    && bigMed.isEmpty()
                    && WTriggers.fired("coop_medic") > 0;

            ItemStack painkiller = new ItemStack(WItems.PAINKILLER.get(), 2);
            alpha.setItemInHand(InteractionHand.MAIN_HAND, painkiller);
            ((wMedKit) WItems.PAINKILLER.get()).interactLivingEntity(painkiller, alpha, bravo, InteractionHand.MAIN_HAND);
            boolean painkillerAlly = bravo.hasEffect(MobEffects.ABSORPTION) && painkiller.getCount() == 1;

            bravo.addEffect(new MobEffectInstance(WEffects.TOXIC_GAS, 200));
            ItemStack antidote = new ItemStack(WItems.ANTIDOTE.get(), 2);
            alpha.setItemInHand(InteractionHand.MAIN_HAND, antidote);
            ((AntidoteItem) WItems.ANTIDOTE.get()).interactLivingEntity(antidote, alpha, bravo, InteractionHand.MAIN_HAND);
            boolean antidoteAlly = !bravo.hasEffect(WEffects.TOXIC_GAS)
                    && AntidoteItem.isImmune(bravo)
                    && antidote.getCount() == 1;
            boolean allyHeal = healedAlly && painkillerAlly && antidoteAlly;

            // 7. Команда /wssquad и тултипы 4.3.0.
            boolean commandTree = level.getServer().getCommands().getDispatcher()
                    .getRoot().getChild("wssquad") != null;
            boolean tooltipsOk = hasAll(tooltipKeys(new ItemStack(WItems.SQUAD_BEACON.get())), "tooltip.warstuff.squad_beacon")
                    && hasAll(tooltipKeys(new ItemStack(WItems.FIELD_RADIO.get())), "tooltip.warstuff.radio_squad")
                    && hasAll(tooltipKeys(new ItemStack(WItems.SMALL_MEDKIT.get())), "tooltip.warstuff.medkit_ally")
                    && hasAll(tooltipKeys(new ItemStack(WItems.ANTIDOTE.get())), "tooltip.warstuff.medkit_ally");

            boolean ok = channelsAndPrivacy && sosAndExpiry && markShareNoLeak && beaconOk
                    && leaveAndDisconnect && allyHeal && commandTree && tooltipsOk;
            System.out.println("WARSTUFF-AUDIT smoke coop_recon " + ok
                    + " (channels=" + channelsAndPrivacy + ", sosExpiry=" + sosAndExpiry
                    + ", markShare=" + markShareNoLeak + ", beacon=" + beaconOk
                    + ", leaveDisc=" + leaveAndDisconnect + ", allyHeal=" + allyHeal
                    + ", cmd=" + commandTree + ", tooltips=" + tooltipsOk + ")");
        } finally {
            state.leaveChannel(level, alpha);
            state.leaveChannel(level, bravo);
            state.leaveChannel(level, charlie);
            for (FakePlayer fp : new FakePlayer[]{alpha, bravo, charlie}) {
                fp.setShiftKeyDown(false);
                fp.getInventory().clearContent();
                fp.removeAllEffects();
                fp.setHealth(fp.getMaxHealth());
            }
            clearBox(pad, -4, 4, 1, 5, -4, 4);
        }
    }
}
