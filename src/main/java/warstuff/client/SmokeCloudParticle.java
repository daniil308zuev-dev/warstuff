package warstuff.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Своя частица дыма: крупный мягкий клуб, который растёт, поднимается и рассеивается.
 *
 * <p>4 кадра в {@code particles/smoke.json} проигрываются по возрасту частицы, поэтому клуб
 * сначала плотный, потом рыхлый. У земли частица стелется, а не проваливается.</p>
 */
public class SmokeCloudParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    protected SmokeCloudParticle(ClientLevel level, double x, double y, double z,
            double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = vx * 0.15;
        this.yd = vy * 0.1 + 0.012;
        this.zd = vz * 0.15;
        this.lifetime = 60 + this.random.nextInt(50);
        this.quadSize = 1.15F + this.random.nextFloat() * 1.05F;
        float grey = 0.66F + this.random.nextFloat() * 0.16F;
        this.rCol = grey;
        this.gCol = grey;
        this.bCol = Math.min(1.0F, grey * 1.02F);
        this.alpha = 0.88F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        this.setSpriteFromAge(this.sprites);
        this.move(this.xd, this.yd, this.zd);
        this.quadSize *= 1.012F;
        this.xd *= 0.95;
        this.zd *= 0.95;
        this.yd = this.yd * 0.97 + 0.003;
        if (this.onGround) {
            // стелется по земле
            this.yd = Math.abs(this.yd) * 0.2 + 0.004;
        }

        float progress = (float) this.age / (float) this.lifetime;
        // плотный клуб держится дольше и только к концу рассеивается
        this.setAlpha(0.88F * (1.0F - progress * progress));
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprite;

        public Provider(SpriteSet sprite) {
            this.sprite = sprite;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double vx, double vy, double vz) {
            return new SmokeCloudParticle(level, x, y, z, vx, vy, vz, this.sprite);
        }
    }
}
