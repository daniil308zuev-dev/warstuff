package warstuff.block;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.coop.SquadRadioState;
import warstuff.registry.WBlockEntities;

/** Хранит привязку переносного маячка к каналу и создаёт видимый импульс стробоскопа. */
public final class SquadBeaconBlockEntity extends BlockEntity {
    private int channel;
    private UUID owner = new UUID(0L, 0L);
    private String ownerName = "";

    public SquadBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.SQUAD_BEACON.get(), pos, state);
    }

    public int channel() {
        return channel;
    }

    public void bind(ServerLevel server, int channel, UUID owner, String ownerName) {
        this.channel = channel;
        this.owner = owner;
        this.ownerName = ownerName;
        setChanged();
        if (channel > 0 && getBlockState().getValue(SquadBeaconBlock.ACTIVE)) {
            SquadRadioState.get(server).registerBeacon(server, worldPosition, channel, owner, ownerName);
        }
    }

    public void reactivate(ServerLevel server) {
        if (channel > 0) {
            SquadRadioState.get(server).registerBeacon(server, worldPosition, channel, owner, ownerName);
        }
    }

    public static void tickClient(Level level, BlockPos pos, BlockState state, SquadBeaconBlockEntity beacon) {
        if (!state.getValue(SquadBeaconBlock.ACTIVE)) return;
        if (Math.floorMod(level.getGameTime() + pos.asLong(), 12L) == 0L) {
            level.addParticle(ParticleTypes.GLOW,
                    pos.getX() + 0.5, pos.getY() + 0.96, pos.getZ() + 0.5,
                    0.0, 0.08, 0.0);
            level.addParticle(ParticleTypes.END_ROD,
                    pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                    0.0, 0.14, 0.0);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Channel", channel);
        tag.putUUID("Owner", owner);
        tag.putString("OwnerName", ownerName);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        channel = tag.getInt("Channel");
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        ownerName = tag.getString("OwnerName");
    }
}
