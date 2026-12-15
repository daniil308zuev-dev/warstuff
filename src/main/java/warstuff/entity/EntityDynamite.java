package warstuff.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;
import warstuff.registry.WSounds;

/** Динамит 1.7.10: та же физика, взрыв на 2.5 (связка - 10.5). Эффект - сильный выброс пыли и искры. */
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

    @Override
    protected Item getDefaultItem() {
        return WItems.DYNAMITE.get();
    }

    /** Динамит: глубокий фугас с длинным гулом. */
    @Override
    protected Holder<SoundEvent> explosionSound() {
        return WSounds.EXPLOSION_DYNAMITE;
    }

    /** Динамит - фугас: много пыли/обломков и искры, но без осколочного урона. */
    @Override
    protected void explodeEffect(ServerLevel level) {
        burst(level, ParticleTypes.ASH, 60, 1.6);
        burst(level, ParticleTypes.SMOKE, 30, 0.8);
    }
}
