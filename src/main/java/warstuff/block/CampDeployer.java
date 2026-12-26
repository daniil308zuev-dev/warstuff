package warstuff.block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import warstuff.WarStuff;
import warstuff.registry.WBlocks;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;

/**
 * Разворачивание и сворачивание лагерей (2.2).
 *
 * <p>Разворачивание идёт волной по серверным тикам: слои снизу вверх, в каждом слое сначала
 * расчищается воздух, затем ставятся блоки; в результате палатка «вырастает» от пола к
 * крыше, а бункер - от подземного пола к брустверу. Скорость: малая палатка 5 блоков/тик,
 * большая и бункер - 10.</p>
 *
 * <p>Сворачивание: Shift+ПКМ по любому блоку оболочки развёрнутого лагеря (ткань, скат,
 * камуфляж, бронеплиты, мешки, дверь). Блок-маркер внутри не остаётся: лагеря хранятся в
 * {@link CampData}. Сначала проверяется целостность (все блоки раскладки на местах) -
 * повреждённый лагерь свернуть нельзя. Содержимое сундука выпадает у места клика.</p>
 *
 * <p>Перед разворачиванием из точки установки вычищаются остатки лагерей старых версий
 * (порта 2.0 с камуфляжными палатками/бункером и промежуточных 2.2/2.3), чтобы при установке
 * нового лагеря на старом месте не оставалось «старого варианта» рядом с новым.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class CampDeployer {
    private static final List<Job> JOBS = new ArrayList<>();

    private CampDeployer() {
    }

    private static final class Job {
        final ServerLevel level;
        final BlockPos origin;
        final CampType type;
        final int color;
        final boolean looted;
        final List<CampStructures.Placement> queue;
        int index;

        Job(ServerLevel level, BlockPos origin, CampType type, int color, boolean looted,
                List<CampStructures.Placement> queue) {
            this.level = level;
            this.origin = origin;
            this.type = type;
            this.color = color;
            this.looted = looted;
            this.queue = queue;
        }
    }

    /** Запускает разворачивание из ящика-палатки в точке origin. */
    public static boolean start(ServerLevel level, BlockPos origin, CampType type, int color) {
        for (Job job : JOBS) {
            if (job.level == level && job.origin.equals(origin)) {
                return false;
            }
        }
        cleanLegacy(level, origin, type);
        boolean looted = CampData.get(level).takePacked(origin);
        CampData.get(level).removeAt(origin);
        CampStructures.Layout layout = CampStructures.Layout.FIELD;
        List<CampStructures.Placement> queue = orderForDeploy(CampStructures.build(type, color, layout));
        // Исходный ящик убираем сразу, чтобы его нельзя было нажать повторно во время анимации.
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        JOBS.add(new Job(level, origin, type, color, looted, queue));
        CampData.get(level).add(new CampData.Camp(type, color, origin, layout));
        level.playSound(null, origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5,
                type.deploySound().value(), SoundSource.BLOCKS, type.deployVolume(), type.deployPitch());
        return true;
    }

    // ------------------------------------------------------------------ чистка старых версий

    private static Set<Block> legacyBlocks;

    private static Set<Block> legacyBlocks() {
        if (legacyBlocks == null) {
            Set<Block> set = new HashSet<>();
            // блоки лагерей 2.2/2.3 и порта 2.0 (камуфляж, ткань, скаты, люки, броня, мешки, окна)
            set.add(WBlocks.FCAMO.get());
            set.add(WBlocks.DCAMO.get());
            set.add(WBlocks.SCAMO.get());
            set.add(WBlocks.WTENTCANVAS_F.get());
            set.add(WBlocks.WTENTCANVAS_D.get());
            set.add(WBlocks.WTENTCANVAS_S.get());
            set.add(WBlocks.WTENTROOF_F.get());
            set.add(WBlocks.WTENTROOF_D.get());
            set.add(WBlocks.WTENTROOF_S.get());
            set.add(WBlocks.WCAMOHATCH_F.get());
            set.add(WBlocks.WCAMOHATCH_D.get());
            set.add(WBlocks.WCAMOHATCH_S.get());
            set.add(WBlocks.WREINFORCEDSTONE.get());
            set.add(WBlocks.WREINFORCEDIRON.get());
            set.add(WBlocks.WFSANDBAGS.get());
            set.add(WBlocks.WDSANDBAGS.get());
            set.add(WBlocks.WSSANDBAGS.get());
            set.add(WBlocks.WFWINDOW.get());
            set.add(WBlocks.WDWINDOW.get());
            set.add(WBlocks.WSWINDOW.get());
            set.add(WBlocks.WCARBONLIGHTON.get());
            set.add(WBlocks.WCARBONLIGHTOFF.get());
            // маскировочные сети, которыми оброс бункер 2.5
            set.add(WBlocks.FCAMONET.get());
            set.add(WBlocks.DCAMONET.get());
            set.add(WBlocks.SCAMONET.get());
            // мебель и прочие блоки, которые ставили старые лагеря
            set.add(Blocks.CHEST);
            set.add(Blocks.CRAFTING_TABLE);
            set.add(Blocks.FURNACE);
            set.add(Blocks.LANTERN);
            set.add(Blocks.JACK_O_LANTERN);
            set.add(Blocks.RED_BED);
            set.add(Blocks.IRON_DOOR);
            set.add(Blocks.OAK_FENCE);
            set.add(Blocks.LADDER);
            set.add(Blocks.TORCH);
            set.add(Blocks.WALL_TORCH);
            set.add(Blocks.OAK_TRAPDOOR);
            set.add(Blocks.SPRUCE_TRAPDOOR);
            set.add(Blocks.IRON_TRAPDOOR);
            legacyBlocks = Set.copyOf(set);
        }
        return legacyBlocks;
    }

    /**
     * Убирает блоки старых лагерей в объёмах, которые занимали прежние версии построек в этой
     * же точке, и засыпает образовавшиеся подземные пустоты грунтом. Чужие блоки (постройки
     * игрока) не трогаются, потому что чистятся только типы блоков, из которых состояли лагеря.
     */
    private static void cleanLegacy(ServerLevel level, BlockPos origin, CampType type) {
        List<int[]> boxes = new ArrayList<>();
        switch (type) {
            case SMALL_TENT -> {
                // порт 2.0: камуфляжная палатка 7x9
                boxes.add(new int[]{-3, 3, -1, 3, -3, 2});
            }
            case BIG_TENT -> {
                // порт 2.0: камуфляжная большая палатка 13x13
                boxes.add(new int[]{-6, 6, -1, 3, -6, 6});
            }
            case BUNKER -> {
                // порт 2.0: камуфляжный бункер 12x9x7
                boxes.add(new int[]{-8, 3, -5, 4, -3, 3});
                // 2.3/2.4: заглублённый бункер с траншеей/люком (z=-10..1) и люком в крыше
                boxes.add(new int[]{-3, 3, -5, 4, -10, 3});
                // 2.5: заросли маскировки вокруг крыши
                boxes.add(new int[]{-4, 4, -1, 2, -4, 4});
                // 2.8: тот же бункер 7x7, но с полом на dy=-6 (комната выше на блок)
                boxes.add(new int[]{-4, 4, -6, 2, -4, 4});
            }
        }
        Set<Block> legacy = legacyBlocks();
        for (int[] box : boxes) {
            for (int dx = box[0]; dx <= box[1]; dx++) {
                for (int dy = box[2]; dy <= box[3]; dy++) {
                    for (int dz = box[4]; dz <= box[5]; dz++) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (legacy.contains(level.getBlockState(pos).getBlock())) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
        // У старой маскировки бункера (2.5) на крыше оставались трава и папоротник, которые
        // не входят в список блоков лагеря; убираем их в пределах новой площадки, чтобы над
        // новой крышей не висели растения со старых кочек.
        if (type == CampType.BUNKER) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        BlockState state = level.getBlockState(pos);
                        if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
        // Засыпаем подземные пустоты старых построек (например, пол камуфляжной палатки или
        // подземелье бункера), иначе после установки нового лагеря остались бы ямы.
        for (int[] box : boxes) {
            for (int dx = box[0]; dx <= box[1]; dx++) {
                for (int dy = box[2]; dy <= Math.min(box[3], -1); dy++) {
                    for (int dz = box[4]; dz <= box[5]; dz++) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, (dy == -1 ? Blocks.GRASS_BLOCK : Blocks.DIRT)
                                    .defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
    }

    /** Сколько блоков ещё предстоит поставить (для аудита). */
    public static int pending(ServerLevel level) {
        int left = 0;
        for (Job job : JOBS) {
            if (job.level == level) {
                left += job.queue.size() - job.index;
            }
        }
        return left;
    }

    /** Один серверный тик разворачивания для указанного мира. */
    public static void tickLevel(ServerLevel level) {
        if (JOBS.isEmpty()) {
            return;
        }
        Iterator<Job> it = JOBS.iterator();
        while (it.hasNext()) {
            Job job = it.next();
            if (job.level != level) {
                continue;
            }
            int budget = job.type.blocksPerTick();
            while (budget-- > 0 && job.index < job.queue.size()) {
                CampStructures.Placement p = job.queue.get(job.index++);
                level.setBlock(p.pos(job.origin), p.state(), Block.UPDATE_CLIENTS);
            }
            if (job.index >= job.queue.size()) {
                if (!job.looted) {
                    CampStructures.fillLoot(level, job.origin, job.type, job.color);
                }
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (JOBS.isEmpty()) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            tickLevel(level);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        JOBS.clear();
    }

    /**
     * Shift+ПКМ с пустыми руками по блоку оболочки развёрнутого лагеря: сворачиваем.
     * Событие отменяется, чтобы клик не открыл дверь/не поставил блок.
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Player player = event.getEntity();
        if (!player.isSecondaryUseActive()) {
            return;
        }
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
            return;
        }
        CampData.Camp camp = findFoldTarget(level, event.getPos());
        if (camp == null) {
            return;
        }
        event.setCanceled(true);
        fold(level, camp, player, event.getPos());
    }

    /** Лагерь, которому принадлежит кликнутый блок оболочки (по состоянию и координате), или null. */
    static CampData.Camp findFoldTarget(ServerLevel level, BlockPos clicked) {
        CampData data = CampData.get(level);
        for (CampData.Camp camp : new ArrayList<>(data.camps())) {
            List<CampStructures.Placement> layout = CampStructures.build(camp.type(), camp.color(), camp.layout());
            boolean hit = false;
            for (CampStructures.Placement p : layout) {
                if (p.decor()) {
                    continue;
                }
                if (p.state().isAir() || !p.pos(camp.origin()).equals(clicked)) {
                    continue;
                }
                if (!CampStructures.isFoldableShell(p.state())) {
                    return null;
                }
                if (!matches(level.getBlockState(clicked), p.state())) {
                    return null;
                }
                hit = true;
                break;
            }
            if (!hit) {
                continue;
            }
            // Заброшенный лагерь (почти все блоки уже разобраны) не должен мешать свернуть
            // новый лагерь на том же месте: вычищаем устаревшую запись.
            int total = 0;
            int matches = 0;
            for (CampStructures.Placement p : layout) {
                if (p.state().isAir() || p.decor()) {
                    continue;
                }
                total++;
                if (matches(level.getBlockState(p.pos(camp.origin())), p.state())) {
                    matches++;
                }
            }
            if (matches * 4 < total) {
                data.remove(camp);
                continue;
            }
            return camp;
        }
        return null;
    }

    /** Цел ли лагерь: каждый не-воздушный блок раскладки стоит на своём месте. */
    public static boolean isIntact(ServerLevel level, BlockPos origin, CampType type, int color) {
        return isIntact(level, origin, type, color, CampStructures.Layout.FIELD);
    }

    public static boolean isIntact(ServerLevel level, BlockPos origin, CampType type, int color,
            CampStructures.Layout layout) {
        return matchesPlan(level, origin, CampStructures.build(type, color, layout));
    }

    public static boolean isGeneratedIntact(ServerLevel level, BlockPos origin, int color, CampStructures.Layout layout) {
        return matchesPlan(level, origin, CampStructures.bunker(color, layout, true));
    }

    private static boolean matchesPlan(ServerLevel level, BlockPos origin, List<CampStructures.Placement> plan) {
        for (CampStructures.Placement p : plan) {
            if (p.state().isAir() || p.decor()) {
                continue;
            }
            if (!matches(level.getBlockState(p.pos(origin)), p.state())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Совпадает ли блок с ожидаемым. Для люка бункера открытое/закрытое состояние не важно:
     * игрок может открыть люк, спуститься и свернуть лагерь изнутри, либо свернуть снаружи
     * при открытом люке.
     */
    private static boolean matches(BlockState actual, BlockState expected) {
        if (expected.getBlock() instanceof CampHatchBlock) {
            return actual.is(expected.getBlock());
        }
        if (actual.is(expected.getBlock())) {
            if (expected.getBlock() instanceof BarrelBlock) {
                actual = actual.setValue(BarrelBlock.OPEN, expected.getValue(BarrelBlock.OPEN));
            } else if (expected.getBlock() instanceof FurnaceBlock) {
                actual = actual.setValue(BlockStateProperties.LIT, expected.getValue(BlockStateProperties.LIT));
            } else if (expected.getBlock() instanceof BedBlock) {
                actual = actual.setValue(BlockStateProperties.OCCUPIED, expected.getValue(BlockStateProperties.OCCUPIED));
            }
        }
        return actual.equals(expected);
    }

    /**
     * Сворачивает лагерь. Возвращает true, если лагерь был цел и свёрнут; при повреждении
     * показывает сообщение и ничего не трогает.
     */
    public static boolean fold(ServerLevel level, CampData.Camp camp, Player player, BlockPos dropPos) {
        BlockPos origin = camp.origin();
        if (!isIntact(level, origin, camp.type(), camp.color(), camp.layout())) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.warstuff.camp_damaged"), true);
            }
            return false;
        }
        List<CampStructures.Placement> layout = CampStructures.build(camp.type(), camp.color(), camp.layout());

        // Если игрок (или кто-то ещё) находится внутри лагеря, например спустился в бункер,
        // перед сворачиванием выносим его на поверхность с южной стороны: иначе засыпка
        // грунтом замурует его в земле. Снаружи это никого не трогает.
        evacuate(level, origin, layout);

        // Содержимое мебели выпадает у места клика. Вынимаем его до удаления:
        // ванильные сундуки, бочки и печи сами роняют оставшиеся предметы при onRemove.
        for (CampStructures.Placement p : layout) {
            if (p.state().isAir() || p.decor()) {
                continue;
            }
            if (level.getBlockEntity(p.pos(origin)) instanceof Container container) {
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    ItemStack stack = container.removeItemNoUpdate(slot);
                    if (!stack.isEmpty()) {
                        Block.popResource(level, dropPos, stack);
                    }
                }
                container.setChanged();
            }
        }

        // Убираем постройку целиком до обновления соседних блоков, чтобы мебель
        // не выпадала предметами при исчезновении её опор.
        List<BlockPos> changed = new ArrayList<>();
        int foldFlags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (CampStructures.Placement p : layout) {
            if (p.state().isAir()) {
                continue;
            }
            if (p.decor()) {
                // Декорацию убираем только там, где она ещё стоит на своём месте: если игрок
                // сломал траву или поставил в эту клетку свой блок, ничего не трогаем.
                if (!matches(level.getBlockState(p.pos(origin)), p.state())) {
                    continue;
                }
            }
            BlockPos pos = p.pos(origin);
            if (level.setBlock(pos, Blocks.AIR.defaultBlockState(), foldFlags)) {
                changed.add(pos);
            }
        }
        // Возвращаем грунт на место: подземные клетки (и пол палаток) засыпаем землёй,
        // верхний слой - травой, чтобы после сворачивания не оставалось ямы на месте лагеря.
        // Чужие блоки, поставленные игроком внутрь, не трогаем.
        for (CampStructures.Placement p : layout) {
            if (p.dy() >= 0 || p.decor()) {
                continue;
            }
            BlockPos pos = p.pos(origin);
            if (level.getBlockState(pos).isAir()) {
                if (level.setBlock(pos, (p.dy() == -1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(),
                        foldFlags)) {
                    changed.add(pos);
                }
            }
        }
        // Только теперь пересчитываем опоры у соседних блоков, оставленных игроком.
        for (BlockPos pos : changed) {
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
        }
        CampData.get(level).remove(camp);
        if (player instanceof ServerPlayer serverPlayer) {
            WTriggers.fire(serverPlayer, "camp_folded", camp.type().name().toLowerCase(Locale.ROOT));
        }

        level.playSound(null, dropPos.getX() + 0.5, dropPos.getY() + 0.5, dropPos.getZ() + 0.5,
                WSounds.CAMP_FOLD.get(), SoundSource.BLOCKS, camp.type().foldVolume(), camp.type().foldPitch());

        // Возвращаем ящик-предмет игроку (или роняем, если инвентарь полон).
        // Ящик возвращается с меткой «сундук уже использован»: повторная установка даст пустой
        // сундук, иначе лут можно было бы фармить бесконечно (свернуть - снова развернуть).
        ItemStack foldStack = CampItems.create(camp.type(), camp.color(), true);
        if (player != null) {
            if (!player.getInventory().add(foldStack)) {
                player.drop(foldStack, false);
            }
        } else {
            Block.popResource(level, dropPos, foldStack);
        }
        return true;
    }

    // ------------------------------------------------------------------ достижения: поиск лагерей

    /**
     * Если сундук в этой точке принадлежит развёрнутому лагерю, возвращает его тип; иначе null.
     * Нужно достижениям, чтобы отличить сундук лагеря от сундука сгенерированного бункера.
     */
    public static CampType campTypeAtChest(ServerLevel level, BlockPos pos) {
        for (CampData.Camp camp : CampData.get(level).camps()) {
            BlockPos origin = camp.origin();
            boolean match = switch (camp.type()) {
                case SMALL_TENT -> pos.equals(origin.offset(1, 0, -2));
                case BIG_TENT -> pos.equals(origin.offset(-2, 0, -4)) || pos.equals(origin.offset(-1, 0, -4));
                case BUNKER -> pos.equals(origin.offset(1, -5, -3));
            };
            if (match) {
                return camp.type();
            }
        }
        return null;
    }

    /** Сундук сгенерированного бункера (не из CampData): над ним на dy=-1 лежит люк. */
    public static boolean isGeneratedBunkerChest(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        boolean reserve = state.is(WBlocks.WSUPPLYCRATE.get())
                && state.getValue(wSupplyCrateBlock.STYLE) == wSupplyCrateBlock.Style.BUNKER;
        if (!reserve && !state.is(Blocks.CHEST)) {
            return false;
        }
        BlockPos origin = pos.offset(-1, reserve ? 4 : 5, 3);
        if (!(level.getBlockState(origin.offset(0, -1, 0)).getBlock() instanceof CampHatchBlock)) {
            return false;
        }
        return findCampAt(level, origin) == null;
    }

    /** Люк сгенерированного бункера (лагеря в CampData нет - значит, постройка из мира). */
    public static boolean isGeneratedBunkerHatch(ServerLevel level, BlockPos hatchPos) {
        if (!(level.getBlockState(hatchPos).getBlock() instanceof CampHatchBlock)) {
            return false;
        }
        return findCampAt(level, hatchPos.above()) == null;
    }

    private static CampData.Camp findCampAt(ServerLevel level, BlockPos origin) {
        for (CampData.Camp camp : CampData.get(level).camps()) {
            if (camp.origin().equals(origin)) {
                return camp;
            }
        }
        return null;
    }

    /** Выносит существ, оказавшихся внутри объёма лагеря, на поверхность к югу от него. */
    private static void evacuate(ServerLevel level, BlockPos origin, List<CampStructures.Placement> layout) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (CampStructures.Placement p : layout) {
            if (p.decor()) {
                continue;
            }
            minX = Math.min(minX, p.dx());
            maxX = Math.max(maxX, p.dx());
            minY = Math.min(minY, p.dy());
            maxY = Math.max(maxY, p.dy());
            minZ = Math.min(minZ, p.dz());
            maxZ = Math.max(maxZ, p.dz());
        }
        AABB box = new AABB(
                origin.getX() + minX, origin.getY() + minY, origin.getZ() + minZ,
                origin.getX() + maxX + 1, origin.getY() + maxY + 1, origin.getZ() + maxZ + 1);
        List<Entity> inside = level.getEntities((Entity) null, box);
        if (inside.isEmpty()) {
            return;
        }
        double safeX = origin.getX() + 0.5;
        double safeZ = origin.getZ() + maxZ + 2.5;
        double safeY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (int) Math.floor(safeX), (int) Math.floor(safeZ));
        int i = 0;
        for (Entity entity : inside) {
            double dx = (i++ % 3 - 1) * 0.35;
            entity.teleportTo(safeX + dx, safeY, safeZ);
        }
    }

    /** Порядок постановки: слои снизу вверх, в каждом слое сначала воздух, потом блоки. */
    private static List<CampStructures.Placement> orderForDeploy(List<CampStructures.Placement> layout) {
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (CampStructures.Placement p : layout) {
            minY = Math.min(minY, p.dy());
            maxY = Math.max(maxY, p.dy());
        }
        Comparator<CampStructures.Placement> byPlace = Comparator
                .comparingInt(CampStructures.Placement::dz)
                .thenComparingInt(CampStructures.Placement::dx);
        List<CampStructures.Placement> result = new ArrayList<>(layout.size());
        for (int y = minY; y <= maxY; y++) {
            final int layer = y;
            layout.stream().filter(p -> p.dy() == layer && p.state().isAir())
                    .sorted(byPlace).forEach(result::add);
            layout.stream().filter(p -> p.dy() == layer && !p.state().isAir())
                    .sorted(byPlace).forEach(result::add);
        }
        return result;
    }
}
