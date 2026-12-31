package warstuff.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.particles.SimpleParticleType;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Локальные жёлто-зелёные клубы токсичного газа (4.1.0).
 * Использует радиальное затухание по окружности без жёстких краёв спрайта.
 */
public class ToxicGasParticle extends TextureSheetParticle {
    private static final int SIDES = 10;
    private static final float[] X = new float[SIDES + 1];
    private static final float[] Y = new float[SIDES + 1];

    static {
        for (int i = 0; i <= SIDES; i++) {
            double angle = 2.0 * Math.PI * i / SIDES;
            X[i] = (float) Math.cos(angle);
            Y[i] = (float) Math.sin(angle);
        }
    }

    /** Полупрозрачный рендер без записи глубины — клубы мягко накладываются без «дыр» друг в друге. */
    private static final ParticleRenderType GAS_SHEET = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textureManager) {
            RenderSystem.depthMask(false);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }

        @Override
        public String toString() {
            return "WARSTUFF_TOXIC_GAS";
        }
    };

    private final Vector3f axisX = new Vector3f();
    private final Vector3f axisY = new Vector3f();

    protected ToxicGasParticle(ClientLevel level, double x, double y, double z,
            double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = 58 + this.random.nextInt(30);
        this.quadSize = 0.48F + this.random.nextFloat() * 0.34F;
        this.rCol = 0.44F + this.random.nextFloat() * 0.14F;
        this.gCol = 0.86F + this.random.nextFloat() * 0.14F;
        this.bCol = 0.10F + this.random.nextFloat() * 0.10F;
        this.alpha = 0.0F;
        this.roll = this.oRoll = this.random.nextFloat() * 6.283185F;
        this.pickSprite(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return GAS_SHEET;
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
        this.quadSize = Math.min(1.18F, this.quadSize + 0.011F);
        this.oRoll = this.roll;
        this.roll += 0.005F;
        this.xd *= 0.975;
        this.zd *= 0.975;
        this.yd = this.yd * 0.95 + 0.00035;
        if (this.onGround) {
            this.yd = Math.abs(this.yd) * 0.15 + 0.0025;
        }
        float progress = (float) this.age / (float) this.lifetime;
        this.setAlpha(0.42F * Math.min(1.0F, this.age / 8.0F) * (1.0F - progress * progress));
    }

    @Override
    protected int getLightColor(float partialTick) {
        int base = super.getLightColor(partialTick);
        int blockLight = Math.max((base >> 4) & 0xF, 12);
        int skyLight = (base >> 20) & 0xF;
        return (skyLight << 20) | (blockLight << 4);
    }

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
                .setUv((getU0() + getU1()) * 0.5F, (getV0() + getV1()) * 0.5F)
                .setColor(rCol, gCol, bCol, opacity).setLight(light);
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double vx, double vy, double vz) {
            return new ToxicGasParticle(level, x, y, z, vx, vy, vz, this.sprites);
        }
    }
}
