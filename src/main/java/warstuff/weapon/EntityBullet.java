package warstuff.weapon;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import warstuff.registry.WEntities;

/**
 * Пуля M32.
 *
 * <p>1.7.10: попадание в блок или сущность даёт взрыв радиусом 2.0 с атрибуцией самой пули
 * ({@code explosionRadius = 2.0}).</p>
 */
public class EntityBullet extends ThrowableProjectile {
    private static final float EXPLOSION_RADIUS = 2.0F;

    public EntityBullet(EntityType<? extends EntityBullet> type, Level level) {
        super(type, level);
    }

    public EntityBullet(Level level, Player thrower) {
        this(WEntities.BULLET.get(), level);
        this.setOwner(thrower);
        this.setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void onHit(HitResult result) {
        if (!this.level().isClientSide) {
            this.level().explode(this, this.getX(), this.getY(), this.getZ(), EXPLOSION_RADIUS, true,
                    Level.ExplosionInteraction.TNT);
        }

        this.discard();
    }
}
