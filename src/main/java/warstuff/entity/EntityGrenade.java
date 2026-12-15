package warstuff.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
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
        // Видимые мелкие осколки: кусочки железа разлетаются и падают.
        BlockParticleOption fragment = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.IRON_BLOCK.defaultBlockState());
        for (int i = 0; i < 60; i++) {
            Vec3 dir = randomDir();
            level.sendParticles(fragment, this.getX(), this.getY(), this.getZ(), 0, dir.x, dir.y, dir.z, 0.6);
        }
        // Искры-блики и немного дыма поверх осколков.
        burst(level, ParticleTypes.CRIT, 30, 1.0);
        burst(level, ParticleTypes.SMOKE, 10, 0.4);
        fragmentDamage(level, 6.0, 6.0F);
    }
}
