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
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import warstuff.WarStuff;
import warstuff.registry.WSounds;

/**
 * Разворачивание и сворачивание лагерей (2.2).
 *
 * <p>Разворачивание идёт волной по серверным тикам: сначала пол, потом воздух и стены
 * снизу вверх, затем скат/крыша; ящик-маркер ставится последним. Скорость зависит от типа
 * постройки (малая - 5 блоков/тик, большая - 10, бункер - 8), поэтому палатка «вырастает»
 * за 1.5-2.5 секунды, а не появляется мгновенно.</p>
 *
 * <p>Сворачивание: ПКМ по ящику-маркеру в развёрнутом лагере. Сначала проверяется целостность
 * (все блоки раскладки на местах) - повреждённый лагерь свернуть нельзя, чтобы нельзя было
 * разобрать его на материалы и получить предмет обратно. Содержимое сундука при сворачивании
 * выпадает рядом с ящиком.</p>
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
    public static boolean start(ServerLevel level, BlockPos origin, CampType type, int color, Player player) {
        for (Job job : JOBS) {
            if (job.level == level && job.origin.equals(origin)) {
                return false;
            }
        }
        List<CampStructures.Placement> queue = orderForDeploy(CampStructures.build(type, color));
        // Исходный ящик убираем сразу, чтобы его нельзя было нажать повторно во время анимации.
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        JOBS.add(new Job(level, origin, type, color, queue));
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
     * Является ли кликнутый ящик маркером развёрнутого (возможно, повреждённого) лагеря.
     * Ориентир - пол в центре предполагаемой постройки: у только что поставленного ящика
     * его нет, а у развёрнутого лагеря пол на месте, даже если стены уже повреждены.
     */
    public static boolean isCampMarker(ServerLevel level, BlockPos pos, CampType type, int color) {
        BlockPos origin = pos.subtract(type.markerOffset());
        for (CampStructures.Placement p : CampStructures.build(type, color)) {
            if (p.dx() == 0 && p.dy() == -1 && p.dz() == 0) {
                return level.getBlockState(origin.offset(0, -1, 0)).equals(p.state());
            }
        }
        return false;
    }

    /**
     * Сворачивает лагерь. Возвращает true, если лагерь был цел и свёрнут; при повреждении
     * показывает сообщение и ничего не трогает.
     */
    public static boolean fold(ServerLevel level, BlockPos markerPos, CampType type, int color, Player player) {
        BlockPos origin = markerPos.subtract(type.markerOffset());
        if (!isIntact(level, origin, type, color)) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.warstuff.camp_damaged"), true);
            }
            return false;
        }
        List<CampStructures.Placement> layout = CampStructures.build(type, color);

        // Содержимое сундука выпадает у ящика-маркера.
        for (CampStructures.Placement p : layout) {
            if (!p.state().is(Blocks.CHEST)) {
                continue;
            }
            BlockPos chestPos = p.pos(origin);
            if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    ItemStack stack = chest.getItem(slot);
                    if (!stack.isEmpty()) {
                        Block.popResource(level, markerPos, stack);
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

        level.playSound(null, markerPos.getX() + 0.5, markerPos.getY() + 0.5, markerPos.getZ() + 0.5,
                WSounds.CAMP_FOLD.get(), SoundSource.BLOCKS, type.foldVolume(), type.foldPitch());

        // Возвращаем ящик-предмет игроку (или роняем, если инвентарь полон).
        ItemStack foldStack = new ItemStack(CampStructures.foldItem(type, color));
        if (player != null) {
            if (!player.getInventory().add(foldStack)) {
                player.drop(foldStack, false);
            }
        } else {
            Block.popResource(level, markerPos, foldStack);
        }
        return true;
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

    /** Порядок постановки: пол -> (воздух, затем блоки) по слоям снизу вверх -> маркер. */
    private static List<CampStructures.Placement> orderForDeploy(List<CampStructures.Placement> layout) {
        List<CampStructures.Placement> result = new ArrayList<>(layout.size());
        List<CampStructures.Placement> rest = new ArrayList<>();
        for (CampStructures.Placement p : layout) {
            if (p.dy() == -1 && !p.state().isAir()) {
                result.add(p);
            } else {
                rest.add(p);
            }
        }
        int maxY = 0;
        for (CampStructures.Placement p : rest) {
            maxY = Math.max(maxY, p.dy());
        }
        Comparator<CampStructures.Placement> byPlace = Comparator
                .comparingInt(CampStructures.Placement::dz)
                .thenComparingInt(CampStructures.Placement::dx);
        for (int y = 0; y <= maxY; y++) {
            final int layer = y;
            rest.stream().filter(p -> p.dy() == layer && p.state().isAir() && !p.marker())
                    .sorted(byPlace).forEach(result::add);
            rest.stream().filter(p -> p.dy() == layer && !p.state().isAir() && !p.marker())
                    .sorted(byPlace).forEach(result::add);
        }
        rest.stream().filter(CampStructures.Placement::marker).forEach(result::add);
        return result;
    }
}
