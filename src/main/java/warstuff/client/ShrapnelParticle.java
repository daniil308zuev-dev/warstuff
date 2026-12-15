package warstuff.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Видимый осколок гранаты: маленький металлический кусочек, разлетается со скоростью,
 * крутится и падает под гравитацией. В отличие от ванильного falling_dust, принимает скорость.
 */
public class ShrapnelParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    protected ShrapnelParticle(ClientLevel level, double x, double y, double z,
            double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.quadSize = 0.10F + this.random.nextFloat() * 0.08F;
        this.lifetime = 20 + this.random.nextInt(20);
        this.rCol = 0.62F;
        this.gCol = 0.62F;
        this.bCol = 0.66F;
        this.roll = this.random.nextFloat() * (float) (Math.PI * 2);
        this.setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_LIT;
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
        this.roll += 0.2F;
        this.move(this.xd, this.yd, this.zd);
        this.yd -= 0.04;
        this.xd *= 0.96;
        this.zd *= 0.96;
        if (this.onGround) {
            this.xd *= 0.5;
            this.zd *= 0.5;
            this.yd = 0;
        }
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprite;

        public Provider(SpriteSet sprite) {
            this.sprite = sprite;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double vx, double vy, double vz) {
            return new ShrapnelParticle(level, x, y, z, vx, vy, vz, this.sprite);
        }
    }
}
