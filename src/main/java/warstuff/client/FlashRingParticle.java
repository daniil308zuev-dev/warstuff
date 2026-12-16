package warstuff.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Световое кольцо флешбанга: быстро расходится от центра вспышки и гаснет.
 *
 * <p>В отличие от дыма не движется, не поднимается и не оставляет клуб - это мгновенная
 * вспышка света, поэтому визуально флешбанг не похож на дымовую гранату.</p>
 */
public class FlashRingParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    protected FlashRingParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.lifetime = 10 + this.random.nextInt(3);
        this.quadSize = 1.6F;
        this.rCol = 1.0F;
        this.gCol = 0.96F;
        this.bCol = 0.82F;
        this.alpha = 0.95F;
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
        float progress = (float) this.age / (float) this.lifetime;
        // кольцо быстро расходится и резко гаснет
        this.quadSize = 1.6F + 12.4F * (float) Math.pow(progress, 0.55);
        this.setAlpha(0.95F * (1.0F - progress) * (1.0F - progress));
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprite;

        public Provider(SpriteSet sprite) {
            this.sprite = sprite;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double vx, double vy, double vz) {
            return new FlashRingParticle(level, x, y, z, this.sprite);
        }
    }
}
