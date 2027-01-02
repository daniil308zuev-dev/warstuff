package warstuff.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import warstuff.registry.WEffects;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;
import warstuff.registry.WParticles;
import warstuff.registry.WSounds;
import warstuff.registry.WTriggers;
import warstuff.item.wGasMaskItem;

/**
 * Дымовая граната (новинка 2.1): не взрывается, а после фитиля выпускает облако дыма.
 *
 * <p>Снаряд остаётся лежать на земле якорем облака и дымит {@value #SMOKE_TICKS} тиков
 * (12 секунд). Внутри радиуса {@value #RADIUS} блоков живые получают слепоту и собственный
 * эффект {@code warstuff:smoked} (чуть медленнее двигаются, иконка в HUD). Мобы не видят
 * сквозь облако и теряют цель ({@link MobSenses}). Урона нет - граната тактическая.</p>
 */
public class EntitySmokeGrenade extends wFuseProjectile {
    /** Сколько тиков держится облако (240 = 12 с). */
    public static final int SMOKE_TICKS = 240;
    /** Радиус зоны задымления. */
    public static final double RADIUS = 5.5;
    private static final int EFFECT_REFRESH = 10;

    // Один маркер начала вместо тысяч частиц с сервера. Поздно вошедший
    // клиент тоже видит правильную стадию облака.
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(EntitySmokeGrenade.class, EntityDataSerializers.LONG);

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(START, -1L);
    }

    private int smokeTicks;
    private int smokeAge;

    public EntitySmokeGrenade(EntityType<? extends EntitySmokeGrenade> type, Level level) {
        super(type, level);
    }

    public EntitySmokeGrenade(Level level, Player thrower, ThrowStats stats) {
        super(WEntities.SMOKE_GRENADE.get(), level, thrower, 0.0F, stats.fuseTicks());
    }

    @Override
    protected Item getDefaultItem() {
        return WItems.SMOKE_GRENADE.get();
    }

    /** Дымит ли снаряд прямо сейчас (используется в аудите). */
    public boolean isSmoking() {
        return this.smokeTicks > 0 || this.entityData.get(START) >= 0 && this.level().isClientSide;
    }

    @Override
    protected void onFuseEnd() {
        // Вместо взрыва начинаем дымить на месте.
        this.setDeltaMovement(Vec3.ZERO);
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(START, this.level().getGameTime());
        this.smokeTicks = SMOKE_TICKS;
        this.smokeAge = 0;
        if (this.getOwner() instanceof ServerPlayer player) {
            WTriggers.fire(player, "smoke_grenade");
        }
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                WSounds.SMOKE_HISS.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
    }

    @Override
    public void tick() {
        long start = this.entityData.get(START);
        if (this.level().isClientSide && start >= 0) {
            this.setDeltaMovement(Vec3.ZERO);
            int age = (int) Math.max(0, this.level().getGameTime() - start);
            if (age < SMOKE_TICKS && this.level().getNearestPlayer(this, 40) != null) {
                this.emitSmoke(age);
            }
            return;
        }
        if (this.smokeTicks > 0) {
            this.tickSmoke();
            return;
        }

        super.tick();
    }

    private void tickSmoke() {
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        if (this.level() instanceof ServerLevel serverLevel) {
            if (this.smokeAge % EFFECT_REFRESH == 0) {
                applySmoke(serverLevel);
                MobSenses.breakSight(serverLevel, this);
            }
        }

        this.smokeAge++;
        if (--this.smokeTicks <= 0) {
            this.discard();
        }
    }

    private static double radius(int age) {
        return Math.min(RADIUS, 1.1 + age * .11);
    }

    /** Пересекает ли взгляд облако. Дым поднимается выше головы, но не закрывает вид сверху. */
    boolean blocks(Vec3 from, Vec3 to) {
        Vec3 ray = to.subtract(from);
        double extent = radius(this.smokeAge);
        double flat = ray.x * ray.x + ray.z * ray.z;
        double t = flat < 1.0E-6 ? 0
                : Math.clamp(((getX() - from.x) * ray.x + (getZ() - from.z) * ray.z) / flat, 0, 1);
        Vec3 near = from.add(ray.scale(t));
        double dx = near.x - getX();
        double dz = near.z - getZ();
        return dx * dx + dz * dz <= extent * extent && near.y > getY() - 2 && near.y < getY() + 3.2;
    }

    private void emitSmoke(int age) {
        // Медленное рассеивание у земли. Густота уменьшается к внешнему краю.
        double extent = radius(age);
        int count = age < 15 ? 4 : age > SMOKE_TICKS - 35 ? 3 : 8;
        for (int i = 0; i < count; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2;
            double distance = extent * this.random.nextDouble();
            Vec3 p = this.position().add(Math.cos(angle) * distance,
                    .18 + this.random.nextDouble() * 1.45, Math.sin(angle) * distance);
            if (Cover.clear(this, p)) {
                this.level().addParticle(WParticles.SMOKE.get(), p.x, p.y, p.z,
                        .009 + Math.cos(angle) * .012, .004, Math.sin(angle) * .012);
            }
        }
    }

    /** Слепота и собственный эффект «в дыму» всем живым в облаке. */
    private void applySmoke(ServerLevel level) {
        AABB box = new AABB(
                this.getX() - RADIUS, this.getY() - 2.0, this.getZ() - RADIUS,
                this.getX() + RADIUS, this.getY() + 2.5, this.getZ() + RADIUS);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box)) {
            Vec3 offset = entity.position().subtract(this.position());
            double extent = radius(this.smokeAge);
            if (offset.horizontalDistanceSqr() > extent * extent
                    || wGasMaskItem.isWornBy(entity) || !Cover.exposed(this, entity)) {
                continue;
            }
            entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, true));
            entity.addEffect(new MobEffectInstance((Holder<MobEffect>) WEffects.SMOKED, 80, 0, false, false, true));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Smoke", this.smokeTicks);
        tag.putInt("SmokeAge", this.smokeAge);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.smokeTicks = tag.getInt("Smoke");
        this.smokeAge = tag.getInt("SmokeAge");
        if (this.smokeTicks > 0) {
            this.entityData.set(START, Math.max(0, this.level().getGameTime() - this.smokeAge));
        }
    }
}
