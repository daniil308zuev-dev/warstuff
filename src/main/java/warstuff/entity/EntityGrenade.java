package warstuff.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import warstuff.registry.WEntities;

/** Граната 1.7.10: та же физика, взрыв на 3.5 (M67 — 4.0). */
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
}
