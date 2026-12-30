package warstuff.item;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import warstuff.registry.WItems;

/** На предмете хранятся только записи. Рельеф хранится отдельно в сохранении мира. */
public final class ReconNotes {
    private static final String KEY_SITES = "ws_recon_marks";
    private static final String KEY_BEARING = "ws_recon_bearing";
    private static final int MAX_SITES = 96;
    public static final int MAX_MANUAL = 24;
    private static final int REMOVE_RADIUS = 6;

    public static final int ACTION_PIN = 0;
    public static final int ACTION_REMOVE = 1;
    public static final int ACTION_SIGHT = 2;

    private ReconNotes() {
    }

    public enum Kind {
        // Номера сохраняются на картах. Новые типы добавляем в конец.
        CAMP, BUNKER, MEDICAL, SUPPLY, WRECK, CHECKPOINT, BASE, TOWER, COMPLEX, PIN, SIGHT, DROP;

        public boolean countsForRecon() {
            return switch (this) {
                case CAMP, BUNKER, MEDICAL, SUPPLY, WRECK, CHECKPOINT, BASE, TOWER, COMPLEX -> true;
                default -> false;
            };
        }

        public boolean isManual() {
            return this == PIN || this == SIGHT;
        }

        public static Kind byOrdinal(int ord) {
            Kind[] vals = values();
            if (ord < 0 || ord >= vals.length) return null;
            return vals[ord];
        }
    }

    public record Mark(Kind kind, int x, int z) {
    }

    public record Bearing(int x, int z, int degrees, int strength) {
        /** Предельная длина пунктира в блоках. До открытия входа известна только градация сигнала. */
        public int range(List<Mark> marks) {
            int limit = switch (strength) {
                case 1 -> warstuff.worldgen.ComplexSignals.RANGE;
                case 2 -> 224;
                case 3 -> 112;
                case 4 -> 48;
                default -> 0;
            };
            if (limit == 0) return 0;
            var origin = new BlockPos(x, 0, z);
            for (var mark : marks) {
                if (mark.kind() != Kind.COMPLEX) continue;
                var measured = FieldRadioItem.measure(origin, new BlockPos(mark.x(), 0, mark.z()));
                if (measured.strength() == strength && measured.bearing() == degrees) {
                    limit = Math.min(limit, (int)Math.round(Math.hypot(mark.x()-x, mark.z()-z)));
                }
            }
            return limit;
        }
    }

    static CompoundTag getTag(ItemStack map) {
        return map.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static List<Mark> read(ItemStack map) {
        List<Mark> out = new ArrayList<>();
        long[] arr = getTag(map).getLongArray(KEY_SITES);
        int limit = Math.min(arr.length, MAX_SITES + MAX_MANUAL);
        for (int i = 0; i < limit; i++) {
            Kind kind = Kind.byOrdinal(BlockPos.getY(arr[i]));
            if (kind != null) out.add(new Mark(kind, BlockPos.getX(arr[i]), BlockPos.getZ(arr[i])));
        }
        return out;
    }

    public static boolean add(ItemStack map, Kind kind, int x, int z) {
        if (!map.is(WItems.RECON_MAP.get())) return false;
        List<Mark> marks = read(map);
        int count = 0;
        for (Mark m : marks) {
            if (m.kind().isManual() != kind.isManual()) continue;
            count++;
            if (kind != m.kind() && !kind.isManual()) continue;
            int radius = kind.isManual() ? 5 : 3;
            if (Math.abs(m.x() - x) <= radius && Math.abs(m.z() - z) <= radius) return false;
        }
        if (count >= (kind.isManual() ? MAX_MANUAL : MAX_SITES)) return false;
        marks.add(new Mark(kind, x, z));
        writeMarks(map, marks);
        return true;
    }

    private static void writeMarks(ItemStack map, List<Mark> marks) {
        var arr = marks.stream().mapToLong(m -> BlockPos.asLong(m.x(), m.kind().ordinal(), m.z())).toArray();
        CustomData.update(DataComponents.CUSTOM_DATA, map, tag -> tag.putLongArray(KEY_SITES, arr));
    }

    public static boolean remove(ItemStack map, int x, int z) {
        if (!map.is(WItems.RECON_MAP.get())) return false;
        List<Mark> marks = read(map);

        int bestIdx = -1;
        int bestDistSq = REMOVE_RADIUS * REMOVE_RADIUS + 1;
        for (int i = 0; i < marks.size(); i++) {
            Mark m = marks.get(i);
            if (!m.kind().isManual()) continue;
            int dx = m.x() - x;
            int dz = m.z() - z;
            if (Math.abs(dx) > REMOVE_RADIUS || Math.abs(dz) > REMOVE_RADIUS) continue;
            int distSq = dx * dx + dz * dz;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                bestIdx = i;
            }
        }
        if (bestIdx < 0) return false;
        marks.remove(bestIdx);
        writeMarks(map, marks);
        return true;
    }

    @Nullable
    public static Bearing bearing(ItemStack map) {
        int[] b = getTag(map).getIntArray(KEY_BEARING);
        return b.length == 4 && b[3] >= 1 && b[3] <= 5 ? new Bearing(b[0], b[1], b[2], b[3]) : null;
    }

    public static void bearing(ItemStack map, @Nullable Bearing b) {
        if (!map.is(WItems.RECON_MAP.get())) return;
        CustomData.update(DataComponents.CUSTOM_DATA, map, tag -> {
            if (b == null) tag.remove(KEY_BEARING);
            else tag.putIntArray(KEY_BEARING, new int[]{b.x(), b.z(), b.degrees(), b.strength()});
        });
    }

    public static ItemStack find(Player player) {
        var item = WItems.RECON_MAP.get();
        if (player.getMainHandItem().is(item)) return player.getMainHandItem();
        if (player.getOffhandItem().is(item)) return player.getOffhandItem();
        for (ItemStack stack : player.getInventory().items) if (stack.is(item)) return stack;
        return ItemStack.EMPTY;
    }

    public static void handle(ServerPlayer player, int action, int x, int z) {
        var level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD || !player.isAlive() || player.isSpectator()
                || action < ACTION_PIN || action > ACTION_SIGHT) return;
        ItemStack map = find(player);
        boolean sight = action == ACTION_SIGHT;
        if (sight) {
            if (!(player.getUseItem().getItem() instanceof BinocularsItem)) return;
        } else if (map.isEmpty() || (map != player.getMainHandItem() && map != player.getOffhandItem())) return;
        var cd = player.getCooldowns();
        if (cd.isOnCooldown(WItems.RECON_MAP.get())) return;
        cd.addCooldown(WItems.RECON_MAP.get(), 5);
        if (map.isEmpty()) {
            message(player, "no_map");
            return;
        }
        if (sight) {
            // Проверяем каждый пересечённый блок, включая углы чанков, до трассировки.
            var from = player.getEyePosition();
            var to = from.add(player.getLookAngle().scale(256));
            BlockPos end = BlockGetter.traverseBlocks(from, to, level, (world, pos) ->
                    world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                            ? pos.immutable() : null, world -> null);
            if (end != null) {
                var box = new net.minecraft.world.phys.AABB(end);
                to = box.clip(from, to).orElse(from).subtract(player.getLookAngle().scale(.001));
            }
            var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, player));
            if (hit.getType() != HitResult.Type.BLOCK) {
                message(player, "miss");
                return;
            }
            if (warstuff.worldgen.ReconSites.observe(player, map, hit.getBlockPos())) {
                message(player, "lead");
                return;
            }
            x = hit.getBlockPos().getX();
            z = hit.getBlockPos().getZ();
        }
        if (Math.abs((long)x - player.getBlockX()) > 256 || Math.abs((long)z - player.getBlockZ()) > 256
                || !level.getWorldBorder().isWithinBounds(new BlockPos(x, 0, z))) return;
        boolean erase = action == ACTION_REMOVE;
        boolean ok = erase ? remove(map, x, z) : add(map, sight ? Kind.SIGHT : Kind.PIN, x, z);
        if (ok) {
            message(player, erase ? "removed" : sight ? "sighted" : "pinned");
            warstuff.worldgen.ReconSites.pencil(player);
        } else {
            message(player, erase ? "empty" : "duplicate");
        }
    }

    private static void message(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.warstuff.map." + key), true);
    }
}
