package warstuff.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/** Чёрный столб дыма над сбитым вертолётом. */
public final class WreckSmoke {
    private WreckSmoke() {
    }

    public static void tick(Level level, BlockPos pos) {
        RandomSource random = level.random;
        // Над двигателем лежит ещё одна деталь корпуса: дым должен рождаться над ней, иначе он застревает внутри.
        BlockPos above = pos.above();
        double top = Math.max(0, level.getBlockState(above).getCollisionShape(level, above).max(Direction.Axis.Y));
        double x = pos.getX() + 0.5, y = above.getY() + top + 0.05, z = pos.getZ() + 0.5;
        if (random.nextInt(6) == 0) {
            Particle smoke = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                    x + (random.nextDouble() - 0.5) * 0.7, y, z + (random.nextDouble() - 0.5) * 0.7, 0, 0.06, 0);
            if (smoke != null) {
                float shade = 0.10F + random.nextFloat() * 0.12F;
                smoke.setColor(shade, shade, shade);
                smoke.scale(1.3F);
            }
        }
        if (random.nextInt(5) == 0) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, x + (random.nextDouble() - 0.5) * 0.8, y,
                    z + (random.nextDouble() - 0.5) * 0.8, 0, 0.03, 0);
        }
        if (random.nextInt(25) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME, x + (random.nextDouble() - 0.5) * 0.6, y,
                    z + (random.nextDouble() - 0.5) * 0.6, 0, 0.005, 0);
        }
    }
}
