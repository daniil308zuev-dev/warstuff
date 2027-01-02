package warstuff.block;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WSounds;
import warstuff.worldgen.BunkerLocator;
import warstuff.worldgen.ReconSites;

/** Логика штабного радиопередатчика: сканирование зацепок и рассылка цели с настенной карты. */
public final class FieldTransmitterBlockEntity extends BlockEntity {
    public static final int SCAN_COOLDOWN_TICKS = 1200;
    public static final int MAP_LINK_RADIUS = 8;
    public static final double BROADCAST_RADIUS = 256.0;

    private long lastScanTick = -SCAN_COOLDOWN_TICKS;

    public FieldTransmitterBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.FIELD_TRANSMITTER.get(), pos, state);
    }

    /** Ищет ближайшую неизвестную цель в зарегистрированной базе мира для разведкарты. */
    public boolean scanForMap(ServerLevel server, ServerPlayer player, ItemStack map) {
        long now = server.getGameTime();
        long elapsed = now - lastScanTick;
        if (elapsed < SCAN_COOLDOWN_TICKS) {
            int remSec = (int) Math.ceil((SCAN_COOLDOWN_TICKS - elapsed) / 20.0);
            player.displayClientMessage(Component.translatable("message.warstuff.transmitter.cooldown", remSec)
                    .withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        // Используем уникальный ключ по времени скана, чтобы штабная рация была многоразовой.
        BlockPos virtualStation = worldPosition.offset((int) (now & 7), 0, (int) ((now >> 3) & 7));
        var lead = ReconSites.intercept(player, map, virtualStation);
        lastScanTick = now;
        setChanged();
        if (lead == null) {
            server.playSound(null, worldPosition, WSounds.RADIO_STATIC.get(), SoundSource.BLOCKS, 0.55F, 1.0F);
            player.displayClientMessage(Component.translatable("message.warstuff.station.silent")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.65F, 1.25F);
        Component label = Component.translatable("gui.warstuff.map." + lead.kind().name().toLowerCase(Locale.ROOT));
        BlockPos center = new BlockPos(lead.x(), worldPosition.getY(), lead.z());
        double dist = Math.hypot(center.getX() - worldPosition.getX(), center.getZ() - worldPosition.getZ());
        if (dist < 50) {
            player.displayClientMessage(Component.translatable("message.warstuff.station.nearby", label)
                    .withStyle(ChatFormatting.GREEN), true);
        } else {
            Component dir = Component.translatable("command.warstuff.bunker.dir." + BunkerLocator.directionKey(worldPosition, center));
            player.displayClientMessage(Component.translatable("message.warstuff.station.found",
                    label, dir, 50 * Math.round(dist / 50.0)).withStyle(ChatFormatting.GREEN), true);
        }
        return true;
    }

    /** Находит ближайшую настенную разведкарту и транслирует её цель игрокам в радиусе связи. */
    public boolean broadcastObjective(ServerLevel server, ServerPlayer operator) {
        WallReconMapBlockEntity map = findNearbyWallMap(server);
        if (map == null || !map.hasTarget()) {
            operator.displayClientMessage(Component.translatable("message.warstuff.transmitter.no_target")
                    .withStyle(ChatFormatting.YELLOW), true);
            server.playSound(null, worldPosition, WSounds.RADIO_STATIC.get(), SoundSource.BLOCKS, 0.45F, 1.0F);
            return false;
        }
        Component label = map.targetLabelComponent();
        Component msg = Component.translatable("message.warstuff.transmitter.broadcast",
                label, map.targetX(), map.targetZ()).withStyle(ChatFormatting.AQUA);
        server.playSound(null, worldPosition, WSounds.RADIO_PING.get(), SoundSource.BLOCKS, 0.7F, 1.1F);
        operator.displayClientMessage(msg, false);
        double maxSq = BROADCAST_RADIUS * BROADCAST_RADIUS;
        for (ServerPlayer sp : server.players()) {
            if (sp != operator && sp.blockPosition().distSqr(worldPosition) <= maxSq) {
                sp.displayClientMessage(msg, false);
                sp.playNotifySound(WSounds.RADIO_PING.get(), SoundSource.PLAYERS, 0.55F, 1.15F);
            }
        }
        return true;
    }

    @Nullable
    public WallReconMapBlockEntity findNearbyWallMap(ServerLevel server) {
        WallReconMapBlockEntity best = null;
        double bestSq = MAP_LINK_RADIUS * MAP_LINK_RADIUS + 1.0;
        for (int dx = -MAP_LINK_RADIUS; dx <= MAP_LINK_RADIUS; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -MAP_LINK_RADIUS; dz <= MAP_LINK_RADIUS; dz++) {
                    BlockPos p = worldPosition.offset(dx, dy, dz);
                    if (!server.isLoaded(p)) continue;
                    if (server.getBlockEntity(p) instanceof WallReconMapBlockEntity wm) {
                        double dSq = p.distSqr(worldPosition);
                        if (dSq < bestSq) {
                            bestSq = dSq;
                            best = wm;
                        }
                    }
                }
            }
        }
        return best;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("LastScanTick", lastScanTick);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        lastScanTick = tag.getLong("LastScanTick");
    }
}
