package warstuff.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;
import warstuff.registry.WParticles;
import warstuff.registry.WSounds;

/** Граната 1.7.10: та же физика, взрыв на 3.5 (M67 - 4.0). Эффект - осколки + урон осколками. */
public class EntityGrenade extends wFuseProjectile {
    /** Значения осколков по умолчанию (M67); конкретные цифры приходят из {@link ThrowStats}. */
    public static final double FRAGMENT_RADIUS = 6.0;
    public static final float FRAGMENT_DAMAGE = 6.0F;

    private float fragmentDamage = FRAGMENT_DAMAGE;
    private double fragmentRadius = FRAGMENT_RADIUS;

    public EntityGrenade(EntityType<? extends EntityGrenade> type, Level level) {
        super(type, level);
    }

    public EntityGrenade(Level level, Player thrower, ThrowStats stats) {
        super(WEntities.GRENADE.get(), level, thrower, stats.blastRadius(), stats.fuseTicks());
        this.fragmentDamage = stats.fragmentDamage();
        this.fragmentRadius = stats.fragmentRadius();
    }

    @Override
    protected Item getDefaultItem() {
        return WItems.GRENADE.get();
    }

    @Override
    protected String explosiveDetail() {
        return "grenade";
    }

    /** Граната: резкий хлопок со звоном осколков. */
    @Override
    protected Holder<SoundEvent> explosionSound() {
        return WSounds.EXPLOSION_GRENADE;
    }

    /** Граната - осколочная: разброс мелких осколков плюс урон осколками в радиусе. */
    @Override
    protected void explodeEffect(ServerLevel level) {
        // Видимые осколки: собственная частица принимает скорость и разлетается.
        for (int i = 0; i < 70; i++) {
            Vec3 dir = randomDir();
            level.sendParticles(WParticles.SHRAPNEL.get(), this.getX(), this.getY(), this.getZ(), 0, dir.x, dir.y, dir.z, 0.5);
        }
        burst(level, ParticleTypes.SMOKE, 10, 0.4);
    }

    /** Урон осколками: живые сущности в радиусе получают урон, спадающий с расстоянием. */
    @Override
    protected java.util.Map<LivingEntity, Float> fragmentTargets(ServerLevel level) {
        double radius = this.fragmentRadius;
        var targets = new java.util.LinkedHashMap<LivingEntity, Float>();
        AABB box = new AABB(this.getX() - radius, this.getY() - radius, this.getZ() - radius,
                this.getX() + radius, this.getY() + radius, this.getZ() + radius);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box)) {
            double dist = entity.distanceTo(this);
            if (dist > radius || !Cover.exposed(this, entity)) {
                continue;
            }
            float amount = (float) (this.fragmentDamage * (1.0 - dist / radius));
            if (amount > 0.0F) {
                targets.put(entity, amount);
            }
        }
        return targets;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("FragDamage", this.fragmentDamage);
        tag.putDouble("FragRadius", this.fragmentRadius);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("FragDamage")) {
            this.fragmentDamage = tag.getFloat("FragDamage");
            this.fragmentRadius = tag.getDouble("FragRadius");
        }
    }
}
