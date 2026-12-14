package warstuff.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import warstuff.registry.WEntities;

/** Бомба 1.7.10: фитиль 50 тиков, взрыв на 1.5. */
public class EntityBomb extends wFuseProjectile {
    public EntityBomb(EntityType<? extends EntityBomb> type, Level level) {
        super(type, level);
    }

    public EntityBomb(Level level, Player thrower, float damage) {
        this(WEntities.BOMB.get(), level, thrower, damage);
    }

    private EntityBomb(EntityType<? extends EntityBomb> type, Level level, Player thrower, float damage) {
        super(type, level, thrower, damage);
    }
}
