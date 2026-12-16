package warstuff.block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import warstuff.WarStuff;
import warstuff.registry.WSounds;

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
        final List<CampStructures.Placement> queue;
        int index;

        Job(ServerLevel level, BlockPos origin, CampType type, int color, List<CampStructures.Placement> queue) {
            this.level = level;
            this.origin = origin;
            this.type = type;
            this.color = color;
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
        List<CampStructures.Placement> queue = orderForDeploy(CampStructures.build(type, color));
        // Исходный ящик убираем сразу, чтобы его нельзя было нажать повторно во время анимации.
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        JOBS.add(new Job(level, origin, type, color, queue));
        CampData.get(level).add(new CampData.Camp(type, color, origin));
        level.playSound(null, origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5,
                type.deploySound().value(), SoundSource.BLOCKS, type.deployVolume(), type.deployPitch());
        return true;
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
                CampStructures.fillLoot(level, job.origin, job.type, job.color);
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
            List<CampStructures.Placement> layout = CampStructures.build(camp.type(), camp.color());
            boolean hit = false;
            for (CampStructures.Placement p : layout) {
                if (p.state().isAir() || !p.pos(camp.origin()).equals(clicked)) {
                    continue;
                }
                if (!CampStructures.isFoldableShell(p.state())) {
                    return null;
                }
                if (!level.getBlockState(clicked).equals(p.state())) {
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
                if (p.state().isAir()) {
                    continue;
                }
                total++;
                if (level.getBlockState(p.pos(camp.origin())).equals(p.state())) {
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
        for (CampStructures.Placement p : CampStructures.build(type, color)) {
            if (p.state().isAir()) {
                continue;
            }
            if (!level.getBlockState(p.pos(origin)).equals(p.state())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Сворачивает лагерь. Возвращает true, если лагерь был цел и свёрнут; при повреждении
     * показывает сообщение и ничего не трогает.
     */
    public static boolean fold(ServerLevel level, CampData.Camp camp, Player player, BlockPos dropPos) {
        BlockPos origin = camp.origin();
        if (!isIntact(level, origin, camp.type(), camp.color())) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.warstuff.camp_damaged"), true);
            }
            return false;
        }
        List<CampStructures.Placement> layout = CampStructures.build(camp.type(), camp.color());

        // Содержимое сундука выпадает у места клика.
        for (CampStructures.Placement p : layout) {
            if (!p.state().is(Blocks.CHEST)) {
                continue;
            }
            if (level.getBlockEntity(p.pos(origin)) instanceof ChestBlockEntity chest) {
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    ItemStack stack = chest.getItem(slot);
                    if (!stack.isEmpty()) {
                        Block.popResource(level, dropPos, stack);
                    }
                }
            }
        }

        // Убираем постройку (без соседних обновлений, чтобы кровати/двери не дропались).
        for (CampStructures.Placement p : layout) {
            if (!p.state().isAir()) {
                level.setBlock(p.pos(origin), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        CampData.get(level).remove(camp);

        level.playSound(null, dropPos.getX() + 0.5, dropPos.getY() + 0.5, dropPos.getZ() + 0.5,
                WSounds.CAMP_FOLD.get(), SoundSource.BLOCKS, camp.type().foldVolume(), camp.type().foldPitch());

        // Возвращаем ящик-предмет игроку (или роняем, если инвентарь полон).
        ItemStack foldStack = new ItemStack(CampStructures.foldItem(camp.type(), camp.color()));
        if (player != null) {
            if (!player.getInventory().add(foldStack)) {
                player.drop(foldStack, false);
            }
        } else {
            Block.popResource(level, dropPos, foldStack);
        }
        return true;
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
