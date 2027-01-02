package warstuff.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import warstuff.block.wMineBlock;
import warstuff.network.ShakePayload;

/** Общий взрыв гранат, динамита и мин: настройка разрушения блоков и тряска камеры. */
public final class WBlast {
    private WBlast() {
    }

    public static void explode(Level level, @Nullable ExplosionDamageCalculator calculator, Vec3 center,
            float radius, boolean breakBlocks, Holder<SoundEvent> sound) {
        var explosion = level.explode(null, null, calculator, center.x, center.y, center.z, radius, false,
                breakBlocks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE,
                ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, sound);
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        ShakePayload.send(server, center, 8 + radius * 5, Math.min(1, 0.25F + radius * 0.13F));
        if (!breakBlocks) {
            // Без разрушения блоков ванильный взрыв не трогает мины, а цепная реакция нужна.
            for (BlockPos pos : explosion.getToBlow()) {
                var state = server.getBlockState(pos);
                if (state.getBlock() instanceof wMineBlock mine) {
                    mine.trigger(server, pos, state, null);
                }
            }
        }
    }
}
