package warstuff.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Мягкие клубы дыма с дрейфом, ростом и затуханием у края. */
public class SmokeCloudParticle extends TextureSheetParticle {
    private static final int SIDES = 10;
    private static final float[] X = new float[SIDES + 1], Y = new float[SIDES + 1];
    static {
        for (int i = 0; i <= SIDES; i++) {
            double angle = 2 * Math.PI * i / SIDES;
            X[i] = (float) Math.cos(angle);
            Y[i] = (float) Math.sin(angle);
        }
    }

    private final Vector3f axisX = new Vector3f();
    private final Vector3f axisY = new Vector3f();

    protected SmokeCloudParticle(ClientLevel level, double x, double y, double z,
            double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = 62 + this.random.nextInt(28);
        this.quadSize = .33F + this.random.nextFloat() * .36F;
        float grey = 0.66F + this.random.nextFloat() * 0.16F;
        this.rCol = grey;
        this.gCol = grey;
        this.bCol = Math.min(1.0F, grey * 1.02F);
        this.alpha = 0;
        this.roll = this.oRoll = this.random.nextFloat() * 6.283185F;
        this.pickSprite(sprites);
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

        this.move(this.xd, this.yd, this.zd);
        this.quadSize = Math.min(1.12F, this.quadSize + .012F);
        this.oRoll = this.roll;
        this.roll += .004F;
        this.xd *= .982;
        this.zd *= .982;
        this.yd = this.yd * .96 + .00075;
        if (this.onGround) {
            // стелется по земле
            this.yd = Math.abs(this.yd) * 0.2 + 0.004;
        }

        float progress = (float) this.age / (float) this.lifetime;
        // плотный клуб держится дольше и только к концу рассеивается
        this.setAlpha(.62F * Math.min(1, this.age / 6F) * (1.0F - progress * progress));
    }

    // Интерполируем прозрачность от центра к нулю по окружности. Вблизи
    // камеры края квадратного спрайта больше не попадают на экран.
    @Override
    protected void renderRotatedQuad(VertexConsumer out, Quaternionf rotation,
            float x, float y, float z, float partialTick) {
        float size = getQuadSize(partialTick);
        axisX.set(size, 0, 0).rotate(rotation);
        axisY.set(0, size, 0).rotate(rotation);
        int light = getLightColor(partialTick);
        for (int i = 0; i < SIDES; i++) {
            vertex(out, x, y, z, 0, 0, alpha, light);
            vertex(out, x, y, z, X[i], Y[i], 0, light);
            vertex(out, x, y, z, X[i + 1], Y[i + 1], 0, light);
            vertex(out, x, y, z, 0, 0, alpha, light);
        }
    }

    private void vertex(VertexConsumer out, float x, float y, float z, float dx, float dy, float opacity, int light) {
        out.addVertex(x + dx * axisX.x + dy * axisY.x, y + dx * axisX.y + dy * axisY.y,
                        z + dx * axisX.z + dy * axisY.z)
                .setUv((getU0() + getU1()) * .5F, (getV0() + getV1()) * .5F)
                .setColor(rCol, gCol, bCol, opacity).setLight(light);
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
