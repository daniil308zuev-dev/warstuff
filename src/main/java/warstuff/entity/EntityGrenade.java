package warstuff.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;

/** Граната 1.7.10: та же физика, взрыв на 3.5 (M67 - 4.0). Эффект - осколки + урон осколками. */
public class EntityGrenade extends wFuseProjectile {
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

    /** Граната - осколочная: разброс мелких осколков плюс урон осколками в радиусе. */
    @Override
    protected void explodeEffect(ServerLevel level) {
        burst(level, ParticleTypes.CRIT, 60, 2.0);
        burst(level, ParticleTypes.SMOKE, 15, 0.5);
        fragmentDamage(level, 6.0, 6.0F);
    }
}
