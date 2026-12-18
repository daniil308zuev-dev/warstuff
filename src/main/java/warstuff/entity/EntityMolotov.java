package warstuff.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import warstuff.registry.WEffects;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;

/**
 * Коктейль Молотова: разбивается при первом попадании.
 *
 * <p>Своя механика, которой не было в 1.7.10: при ударе о блок или сущность разливает пятно
 * огня, поджигает и ранит живых в радиусе, накладывает собственный эффект {@code warstuff:burning}
 * (огненный урон раз в секунду), звенит стеклом и сыплет искры.</p>
 */
public class EntityMolotov extends ThrowableItemProjectile {
    /** Радиус поражения и горения. */
    public static final double RADIUS = 3.5;
    /** Сколько тиков держится поджог (200 = 10 с). */
    public static final int BURN_TICKS = 200;
    /** Максимальный урон вплотную (вдали меньше). */
    public static final float MAX_DAMAGE = 6.0F;
    private static final float BASE_DAMAGE = 3.0F;
    private static final float BONUS_DAMAGE = MAX_DAMAGE - BASE_DAMAGE;

    public EntityMolotov(EntityType<? extends EntityMolotov> type, Level level) {
        super(type, level);
    }

    public EntityMolotov(Level level, Player thrower) {
        this(WEntities.MOLOTOV.get(), level);
        this.setOwner(thrower);
        this.setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
    }

    @Override
    protected Item getDefaultItem() {
        return WItems.MOLOTOV.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && !isRemoved()) {
            level().addParticle(ParticleTypes.SMALL_FLAME, getX(), getY() + .18, getZ(), 0, .012, 0);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level() instanceof ServerLevel serverLevel) {
            Vec3 hit = result.getLocation();
            if (result instanceof net.minecraft.world.phys.BlockHitResult block) {
                hit = hit.relative(block.getDirection(), .08);
            }
            this.setPos(hit);
            this.shatter(serverLevel);
            if (this.getOwner() instanceof ServerPlayer player) {
                WTriggers.fire(player, "molotov");
            }
        }
        this.discard();
    }

    private void shatter(ServerLevel level) {
        Vec3 center = this.position();
        BlockPos origin = BlockPos.containing(center);

        // 1. Пятно огня на земле.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx * dx + dz * dz > 6 || this.random.nextFloat() > 0.55F) {
                        continue;
                    }
                    BlockPos pos = origin.offset(dx, dy, dz);
                    BlockState fire = Blocks.FIRE.defaultBlockState();
                    if (level.getBlockState(pos).isAir() && fire.canSurvive(level, pos)
                            && Cover.clear(this, Vec3.atCenterOf(pos))) {
                        level.setBlockAndUpdate(pos, fire);
                    }
                }
            }
        }

        // 2. Урон, поджог и свой эффект горения.
        AABB box = new AABB(center.x - RADIUS, center.y - RADIUS, center.z - RADIUS,
                center.x + RADIUS, center.y + RADIUS, center.z + RADIUS);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box)) {
            double distance = victim.position().distanceTo(center);
            if (distance > RADIUS || !Cover.exposed(this, victim)) {
                continue;
            }
            float factor = (float) (1.0 - distance / RADIUS);
            victim.setRemainingFireTicks(BURN_TICKS);
            victim.hurt(level.damageSources().onFire(), BASE_DAMAGE + BONUS_DAMAGE * factor);
            // ступень 0 при попадании вплотную, длительность падает с расстоянием
            victim.addEffect(new MobEffectInstance(WEffects.BURNING, Math.max(40, (int) (BURN_TICKS * factor)), 0));
        }

        // 3. Визуал и звук.
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GREEN_STAINED_GLASS.defaultBlockState()),
                center.x, center.y + .15, center.z, 22, .18, .16, .18, .26);
        level.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z, 45, 1.2, 0.7, 1.2, 0.05);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z, 20, 1.0, 0.6, 1.0, 0.02);
        level.sendParticles(ParticleTypes.LAVA, center.x, center.y, center.z, 10, 0.7, 0.4, 0.7, 0.0);
        // Свои звуки: звон стекла и вспышка огня (вместо ванильных фаербола и стрелы).
        level.playSound(null, center.x, center.y, center.z, WSounds.MOLOTOV_BREAK.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, center.x, center.y, center.z, WSounds.MOLOTOV_IGNITE.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
    }
}
