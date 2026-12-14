package warstuff.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Общая физика бомбы, динамита и гранаты.
 *
 * <p>1.7.10 целиком перекрывал {@code onUpdate}: гравитация 0.04, трение 0.98, отскок от земли
 * 0.7/-0.5, фитиль 50 тиков и дымный след. Всё это перенесено без изменений; столкновения
 * обрабатываются обычным {@link #move}, как и в оригинале.</p>
 *
 * <p>Отличие: урон в 1.7.10 лежал в {@code public static float damage} трёх классов, то есть был
 * общим для всех сущностей сразу. Здесь он хранится в самой сущности — иначе брошенная бомба и
 * граната перетирали бы урон друг друга.</p>
 */
public abstract class wFuseProjectile extends ThrowableProjectile {
    private static final int FUSE_TICKS = 50;

    private int fuse;
    private float damage;

    protected wFuseProjectile(EntityType<? extends wFuseProjectile> type, Level level) {
        super(type, level);
    }

    protected wFuseProjectile(EntityType<? extends wFuseProjectile> type, Level level, Player thrower, float damage) {
        this(type, level);
        this.setOwner(thrower);
        this.setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        Vec3 motion = this.getDeltaMovement().add(0.0, -0.04, 0.0);
        this.setDeltaMovement(motion);
        this.move(MoverType.SELF, motion);

        motion = this.getDeltaMovement().multiply(0.98, 0.98, 0.98);
        if (this.onGround()) {
            motion = new Vec3(motion.x * 0.7, motion.y * -0.5, motion.z * 0.7);
        }

        this.setDeltaMovement(motion);

        if (this.fuse++ >= FUSE_TICKS) {
            this.discard();
            if (!this.level().isClientSide) {
                this.explode();
            }
        } else if (this.level().isClientSide) {
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.5, this.getZ(), 0.0, 0.0, 0.0);
        }
    }

    private void explode() {
        this.level().explode(null, this.getX(), this.getY(), this.getZ(), this.damage, true, Level.ExplosionInteraction.TNT);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Fuse", (byte) this.fuse);
        tag.putFloat("Damage", this.damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.fuse = tag.getByte("Fuse");
        this.damage = tag.getFloat("Damage");
    }
}
