package warstuff.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import warstuff.registry.WEntities;
import warstuff.registry.WSounds;

/**
 * Тень самолёта-сбросчика (3.1): невидимая сущность без модели мира, которая летит на
 * высоте облаков (около y=196) поперёк точки сброса; рендерер рисует её как тёмный силуэт
 * военно-транспортного самолёта на фоне неба и облаков, а при появлении играет гул
 * двигателей {@link WSounds#PLANE_FLYBY}. Живёт {@link #DURATION} тиков, за это время
 * пролетает ~76 блоков через центр вызова ракеты.
 */
public class EntityPlaneShadow extends Entity {
    public static final int DURATION = 84;
    public static final double SPEED = 0.9;
    public static final double START_OFFSET = 38.0;
    private static int spawned;

    private int age;
    private double startX;
    private double startY;
    private double startZ;
    private double speed = SPEED;
    private int duration = DURATION;

    public EntityPlaneShadow(EntityType<? extends EntityPlaneShadow> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Сколько теней самолёта было создано (для аудита). */
    public static int spawnCount() {
        return spawned;
    }

    /** Запускает пролёт самолёта над точкой вызова ракеты (центр по X/Z, высота облаков). */
    public static void spawn(ServerLevel level, Vec3 center) {
        double planeY = Math.min(level.getMaxBuildHeight() - 16.0, Math.max(196.0, center.y + 48.0));
        double startX = center.x - START_OFFSET;
        double startZ = center.z + (level.random.nextDouble() - 0.5) * 6.0;
        EntityPlaneShadow plane = new EntityPlaneShadow(WEntities.PLANE_SHADOW.get(), level);
        plane.startX = startX;
        plane.startY = planeY;
        plane.startZ = startZ;
        plane.speed = SPEED;
        plane.duration = DURATION;
        plane.setPos(startX, planeY, startZ);
        plane.setYRot(-90.0F);
        level.addFreshEntity(plane);
        spawned++;
        level.playSound(null, center.x, center.y + 20.0, center.z,
                WSounds.PLANE_FLYBY.get(), SoundSource.AMBIENT, 7.0F, 1.0F);
    }

    public int age() {
        return this.age;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        this.age++;
        double nextX = this.startX + this.speed * this.age;
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.setPos(nextX, this.startY, this.startZ);
        if (this.level() instanceof ServerLevel serverLevel && this.age % 6 == 0) {
            // Лёгкие облачные клочья вокруг тени, чтобы силуэт читался как тень в облаках.
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    nextX + (serverLevel.random.nextDouble() - 0.5) * 12.0,
                    this.startY + 0.6,
                    this.startZ + (serverLevel.random.nextDouble() - 0.5) * 8.0,
                    2, 0.4, 0.1, 0.4, 0.01);
        }
        if (this.age >= this.duration) {
            this.discard();
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64000.0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", this.age);
        tag.putDouble("StartX", this.startX);
        tag.putDouble("StartY", this.startY);
        tag.putDouble("StartZ", this.startZ);
        tag.putDouble("Speed", this.speed);
        tag.putInt("Duration", this.duration);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.age = tag.getInt("Age");
        this.startX = tag.getDouble("StartX");
        this.startY = tag.getDouble("StartY");
        this.startZ = tag.getDouble("StartZ");
        this.speed = tag.contains("Speed") ? tag.getDouble("Speed") : SPEED;
        this.duration = tag.contains("Duration") ? tag.getInt("Duration") : DURATION;
    }
}
