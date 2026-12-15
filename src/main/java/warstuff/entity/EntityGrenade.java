package warstuff.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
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
    /** Радиус и максимальный урон осколков (механика 2.1, в 1.7.10 её не было). */
    public static final double FRAGMENT_RADIUS = 6.0;
    public static final float FRAGMENT_DAMAGE = 6.0F;

    public EntityGrenade(EntityType<? extends EntityGrenade> type, Level level) {
        super(type, level);
    }

    public EntityGrenade(Level level, Player thrower, float damage) {
        this(WEntities.GRENADE.get(), level, thrower, damage);
    }

    private EntityGrenade(EntityType<? extends EntityGrenade> type, Level level, Player thrower, float damage) {
        super(type, level, thrower, damage);
    }

    @Override
    protected Item getDefaultItem() {
        return WItems.GRENADE.get();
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
        fragmentDamage(level, FRAGMENT_RADIUS, FRAGMENT_DAMAGE);
    }
}
