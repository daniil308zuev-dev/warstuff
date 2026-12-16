package warstuff.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Звезда вспышки флешбанга: яркий блик-звезда в центре подрыва, живёт меньше полусекунды
 * и чуть поворачивается, пока гаснет. Дополняет кольцо и ванильную частицу FLASH.
 */
public class FlashStarParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    protected FlashStarParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.lifetime = 7 + this.random.nextInt(2);
        this.quadSize = 2.8F;
        this.rCol = 1.0F;
        this.gCol = 0.98F;
        this.bCol = 0.86F;
        this.alpha = 1.0F;
        this.roll = this.random.nextFloat() * (float) (Math.PI * 2);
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
        this.oRoll = this.roll;
        this.roll += 0.08F;
        float progress = (float) this.age / (float) this.lifetime;
        this.quadSize = 2.8F + 4.2F * progress;
        this.setAlpha(1.0F - progress * progress);
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprite;

        public Provider(SpriteSet sprite) {
            this.sprite = sprite;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double vx, double vy, double vz) {
            return new FlashStarParticle(level, x, y, z, this.sprite);
        }
    }
}
