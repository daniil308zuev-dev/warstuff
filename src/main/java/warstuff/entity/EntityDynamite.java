package warstuff.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import warstuff.registry.WEntities;

/** Динамит 1.7.10: та же физика, взрыв на 2.5 (связка — 10.5). */
public class EntityDynamite extends wFuseProjectile {
    public EntityDynamite(EntityType<? extends EntityDynamite> type, Level level) {
        super(type, level);
    }

    public EntityDynamite(Level level, Player thrower, float damage) {
        this(WEntities.DYNAMITE.get(), level, thrower, damage);
    }

    private EntityDynamite(EntityType<? extends EntityDynamite> type, Level level, Player thrower, float damage) {
        super(type, level, thrower, damage);
    }
}
