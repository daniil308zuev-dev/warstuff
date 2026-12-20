package warstuff.entity;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.phys.Vec3;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;

/** Общая физика и таймер метательных зарядов. */
public abstract class wFuseProjectile extends ThrowableItemProjectile {
    /** Фитиль по умолчанию (50 тиков = 2.5 с), как в 1.7.10. */
    public static final int FUSE_TICKS = 50;

    // Ограничиваем только собственные взрывы. До разрушения стены у полностью
    // закрытой цели не должно быть даже минимального ванильного урона.
    private static final ExplosionDamageCalculator BLAST = new ExplosionDamageCalculator() {
        @Override
        public boolean shouldDamageEntity(Explosion explosion, Entity target) {
            return Explosion.getSeenPercent(explosion.center(), target) > 0;
        }
    };

    private int fuse;
    private int fuseTicks = FUSE_TICKS;
    private float damage;

    protected wFuseProjectile(EntityType<? extends wFuseProjectile> type, Level level) {
        super(type, level);
    }

    protected wFuseProjectile(EntityType<? extends wFuseProjectile> type, Level level, Player thrower, float damage) {
        this(type, level, thrower, damage, FUSE_TICKS);
    }

    protected wFuseProjectile(EntityType<? extends wFuseProjectile> type, Level level, Player thrower,
            float damage, int fuseTicks) {
        this(type, level);
        this.setOwner(thrower);
        this.setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
        this.damage = damage;
        this.fuseTicks = fuseTicks;
    }

    private int lastImpact = -10;
    private float oldRoll;
    private float roll;
    private float heading;

    public float roll(float partial) {
        if (this instanceof EntitySmokeGrenade smoke && smoke.isSmoking()) return roll;
        return oldRoll + (roll - oldRoll) * partial;
    }

    public float heading() {
        return heading;
    }

    private void moveAndBounce() {
        Vec3 before = position();
        Vec3 incoming = getDeltaMovement().add(0, -.04, 0);
        setDeltaMovement(incoming);
        move(MoverType.SELF, incoming);
        // Движок уже обнулил скорость по заблокированным осям. Для отскока
        // нужна исходная скорость и фактическое смещение.
        Vec3 moved = position().subtract(before);
        boolean hitX = Math.abs(moved.x - incoming.x) > 1E-5;
        boolean hitZ = Math.abs(moved.z - incoming.z) > 1E-5;
        boolean hitY = Math.abs(moved.y - incoming.y) > 1E-5;
        boolean floor = hitY && incoming.y < 0;
        double drag = floor ? .81 : .98;
        double vx = hitX ? wallRebound(incoming.x) : incoming.x * drag * (hitZ ? .78 : 1);
        double vz = hitZ ? wallRebound(incoming.z) : incoming.z * drag * (hitX ? .78 : 1);
        double vy = hitY ? (Math.abs(incoming.y) > .115 ? -.43 * incoming.y : 0) : .98 * incoming.y;
        if (floor && vx * vx + vz * vz < .00024) {
            vx = vz = 0;
        }
        setDeltaMovement(vx, vy, vz);

        if (level().isClientSide) {
            oldRoll = roll;
            if (moved.horizontalDistanceSqr() > .0001) {
                heading = (float) Math.atan2(-moved.z, moved.x);
            }
            roll -= (float) Math.min(.72, moved.length() * (floor ? 6 : .48));
        } else if (tickCount - lastImpact >= 4) {
            double ix = hitX ? incoming.x : 0;
            double iy = hitY ? incoming.y : 0;
            double iz = hitZ ? incoming.z : 0;
            double speed = Math.max(Math.abs(ix), Math.max(Math.abs(iy), Math.abs(iz)));
            if (speed > .135) {
                var pos = net.minecraft.core.BlockPos.containing(getX() + Math.signum(ix) * (getBbWidth() / 2 + .02),
                        getY() + (iy < 0 ? -.02 : iy > 0 ? getBbHeight() + .02 : getBbHeight() / 2),
                        getZ() + Math.signum(iz) * (getBbWidth() / 2 + .02));
                var state = level().getBlockState(pos);
                if (!state.isAir()) {
                    level().playSound(null, pos, state.getSoundType(level(), pos, this).getHitSound(),
                            net.minecraft.sounds.SoundSource.PLAYERS, (float) Math.min(.8, speed), 1.16F);
                    lastImpact = tickCount;
                }
            }
        }
    }

    private static double wallRebound(double speed) {
        return Math.abs(speed) <= .08 ? 0 : -Math.copySign(Math.min(Math.abs(speed) * .16, .19), speed);
    }

    @Override
    public void tick() {
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        this.moveAndBounce();

        if (++this.fuse >= this.fuseTicks) {
            this.onFuseEnd();
        } else if (this.level().isClientSide) {
            if (this instanceof EntityDynamite) {
                this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY() + .24, this.getZ(), 0, .012, 0);
            }
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.5, this.getZ(), 0.0, 0.0, 0.0);
        }
    }

    /**
     * Что делать, когда фитиль догорел: по умолчанию снаряд исчезает и взрывается.
     * Дымовая граната переопределяет это и переходит в режим дымления, не взрываясь.
     */
    protected void onFuseEnd() {
        this.discard();
        if (!this.level().isClientSide) {
            this.explode();
        }
    }

    private void explode() {
        Level lvl = this.level();
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();
        Entity owner = this.getOwner();
        double blastRadius = this.damage;
        // Без огня (fire=false) и со своим звуком взрыва вместо ванильного GENERIC_EXPLODE.
        // Обломки учитывают стену, даже если этот же взрыв её разрушит.
        var targets = fragmentTargets((ServerLevel) lvl);
        lvl.explode(null, null, BLAST,
                this.getX(), this.getY(), this.getZ(), this.damage, false,
                Level.ExplosionInteraction.TNT,
                ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER,
                explosionSound());
        if (lvl instanceof ServerLevel serverLevel) {
            if (owner instanceof ServerPlayer player) {
                WTriggers.fire(player, "explosive", this.explosiveDetail());
                double safe = blastRadius + 1.0;
                if (player.isAlive() && player.distanceToSqr(x, y, z) <= safe * safe) {
                    WTriggers.fire(player, "survived_blast");
                }
            }
            targets.forEach((entity, amount) ->
                    entity.hurt(serverLevel.damageSources().explosion(this, owner), amount));
            explodeEffect(serverLevel);
        }
    }

    /** Деталь события explosive для достижений: bomb / dynamite / grenade. */
    protected String explosiveDetail() {
        return "explosive";
    }

    /** Свой звук взрыва; подклассы подменяют его под свой характер. */
    protected Holder<SoundEvent> explosionSound() {
        return WSounds.EXPLOSION_BOMB;
    }

    /** Эффект взрыва по умолчанию (бомба): умеренная пыль и обломки, без осколков. */
    protected void explodeEffect(ServerLevel level) {
        burst(level, ParticleTypes.SMOKE, 20, 0.6);
        burst(level, ParticleTypes.ASH, 30, 1.2);
    }

    /** Разброс частиц во все стороны от точки взрыва. */
    protected void burst(ServerLevel level, ParticleOptions particle, int count, double speed) {
        for (int i = 0; i < count; i++) {
            Vec3 dir = randomDir();
            level.sendParticles(particle, this.getX(), this.getY(), this.getZ(), 0, dir.x, dir.y, dir.z, speed);
        }
    }

    /** Случайное направление на сфере. */
    protected Vec3 randomDir() {
        double theta = this.random.nextDouble() * Math.PI * 2.0;
        double z = this.random.nextDouble() * 2.0 - 1.0;
        double r = Math.sqrt(Math.max(0.0, 1.0 - z * z));
        return new Vec3(r * Math.cos(theta), z, r * Math.sin(theta));
    }

    protected java.util.Map<LivingEntity, Float> fragmentTargets(ServerLevel level) {
        return java.util.Map.of();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Fuse", this.fuse);
        tag.putInt("FuseTicks", this.fuseTicks);
        tag.putFloat("Damage", this.damage);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.fuse = tag.getInt("Fuse");
        int savedFuseTicks = tag.getInt("FuseTicks");
        this.fuseTicks = savedFuseTicks > 0 ? savedFuseTicks : FUSE_TICKS;
        this.damage = tag.getFloat("Damage");
    }
}
