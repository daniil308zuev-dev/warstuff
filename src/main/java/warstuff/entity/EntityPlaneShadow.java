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
 * высоте около 150 блоков над игроком (на 30 выше зенита ракеты 3.3, чтобы тень была
 * видна и в обычном мире, и в суперфлэте с землёй на y=-60) поперёк точки сброса; рендерер рисует
 * её как тёмный силуэт военно-транспортного самолёта на фоне облачной подложки, а при
 * появлении играет гул двигателей {@link WSounds#PLANE_FLYBY}. Живёт {@link #DURATION}
 * тиков, за это время пролетает ~60 блоков через центр вызова ракеты (над точкой сброса
 * примерно через 2.9 секунды после вспышки, в такт звуку).
 */
public class EntityPlaneShadow extends Entity {
    public static final int DURATION = 110;
    public static final double SPEED = 0.55;
    public static final double START_OFFSET = 32.0;
    /** Тик от взрыва ракеты до сброса припасов: round(START_OFFSET / SPEED) = 58. */
    public static final int DROP_DELAY_TICKS = (int) Math.round(START_OFFSET / SPEED);
    /** Высота тени относительно зенита ракеты (зенит 3.3 - примерно 120 блоков над игроком). */
    public static final double ALTITUDE_ABOVE_APEX = 30.0;
    /** Громкость гула: при высоте ~150 блоков обычные 4.0 (радиус 64) не слышны. */
    private static final float PLANE_SOUND_VOLUME = 12.0F;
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
        if (!level.dimensionType().hasSkyLight()) {
            // В Незере (и других мирах без неба) тень самолёта показать негде: играет только
            // гул, а сброс припасов всё равно приходит.
            level.playSound(null, center.x, center.y + 20.0, center.z,
                    WSounds.PLANE_FLYBY.get(), SoundSource.AMBIENT, PLANE_SOUND_VOLUME, 1.0F);
            return;
        }
        // Высота привязана к зениту ракеты, а не к абсолютному y: в классическом суперфлэте
        // (земля на -60) облака на y=192 находятся в 250 блоках от игрока, и абсолютная
        // высота делала тень невидимой. Относительная высота ~100 блоков над игроком
        // работает в любом мире; облачную подложку рисует рендерер.
        double planeY = Math.min(level.getMaxBuildHeight() - 14.0, center.y + ALTITUDE_ABOVE_APEX);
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
                WSounds.PLANE_FLYBY.get(), SoundSource.AMBIENT, PLANE_SOUND_VOLUME, 1.0F);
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
        if (this.level() instanceof ServerLevel serverLevel && this.age % 4 == 0) {
            // Лёгкие облачные клочья вокруг тени; основную облачную подложку рисует рендерер.
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    nextX + (serverLevel.random.nextDouble() - 0.5) * 12.0,
                    this.startY + 0.6,
                    this.startZ + (serverLevel.random.nextDouble() - 0.5) * 8.0,
                    2, 0.5, 0.1, 0.5, 0.01);
        }
        if (this.age >= this.duration) {
            this.discard();
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 100000.0;
    }

    /** Тень самолёта эфемерна: не сохраняется в чанке, если игрок ушёл и чанк выгрузился. */
    @Override
    public boolean shouldBeSaved() {
        return false;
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
