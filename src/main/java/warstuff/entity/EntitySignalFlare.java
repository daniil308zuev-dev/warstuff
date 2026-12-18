package warstuff.entity;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import warstuff.registry.WEntities;

/**
 * Сигнальная ракета (3.3): красная ракета, выпущенная из ракетницы, за 3.5 секунды
 * поднимается на {@link #RISE_HEIGHT} блоков в небо (до ~120 блоков над игроком, с
 * плавным замедлением к зениту), оставляя красный искристый след и дым. На зените
 * взрывается большим красным залпом: облако красно-оранжевых искр, белые
 * вспышки, дым и громкий хлопок; ещё {@link #LINGER_TICKS} тиков осыпаются падающие
 * красные угольки. Вспышка вызывает самолёт-сбросчик ({@link EntityPlaneShadow}) и
 * сброс припасов на парашюте ({@link EntitySupplyDrop}) и ставит временный источник
 * света ({@code minecraft:light} на время горения).
 *
 * <p>Частицы рассылаются всем игрокам измерения с флагом longDistance: обычный
 * {@code ServerLevel.sendParticles} доставляет частицы только в радиусе 32 блоков, а
 * ракета взрывается на высоте более 100 блоков над игроком.</p>
 */
public class EntitySignalFlare extends Entity {
    /** Сколько тиков ракета поднимается к зениту (3.5 секунды). */
    public static final int RISE_TICKS = 70;
    /** На сколько блоков над точкой выстрела поднимается ракета (ограничено высотой мира). */
    public static final double RISE_HEIGHT = 120.0;
    /** Сколько тиков после взрыва ещё осыпаются красные угольки. */
    public static final int LINGER_TICKS = 70;
    /** Ограничение сверху: зенит не выше этого расстояния от потолка мира. */
    private static final double TOP_MARGIN = 12.0;

    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(EntitySignalFlare.class, EntityDataSerializers.INT);

    private static final Vector3f COL_RED = new Vector3f(1.0F, 0.08F, 0.05F);
    private static final Vector3f COL_ORANGE = new Vector3f(1.0F, 0.42F, 0.08F);
    private static final Vector3f COL_WHITE = new Vector3f(1.0F, 0.90F, 0.72F);

    /** Счётчики для аудита: сколько было взрывов и на какой высоте последний. */
    private static int bursts;
    private static double lastBurstY;

    private int age;
    private boolean burst;
    private double startX;
    private double startY;
    private double startZ;
    private double apexY;
    @Nullable
    private BlockPos lightPos;
    /** Сброс припасов отложен на DROP_DELAY_TICKS тиков после взрыва (переживает сохранение). */
    private boolean dropPending;

    public EntitySignalFlare(EntityType<? extends EntitySignalFlare> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public EntitySignalFlare(Level level, net.minecraft.world.entity.player.Player thrower) {
        this(WEntities.SIGNAL_FLARE.get(), level);
        this.startX = thrower.getX();
        this.startY = thrower.getEyeY() + 0.2;
        this.startZ = thrower.getZ();
        this.apexY = Math.min(level.getMaxBuildHeight() - TOP_MARGIN, this.startY + RISE_HEIGHT);
        this.setPos(this.startX, this.startY, this.startZ);
    }

    public static int burstCount() {
        return bursts;
    }

    public static double lastBurstY() {
        return lastBurstY;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_AGE, 0);
    }

    /** Возраст в тиках (синхронизируется, чтобы рендерер скрыл ракету после взрыва). */
    public int age() {
        return this.entityData.get(DATA_AGE);
    }

    public boolean isBurst() {
        return this.age() > RISE_TICKS;
    }

    public double apexY() {
        return this.apexY;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 262144.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!this.burst) {
            if (this.age == 0) {
                serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.0F, 1.1F);
            }
            double t = Math.min(1.0, (double) this.age / RISE_TICKS);
            double ease = 1.0 - (1.0 - t) * (1.0 - t);
            double y = this.startY + (this.apexY - this.startY) * ease;
            double x = this.startX + Math.sin(this.age * 0.09) * 0.18 * ease;
            double z = this.startZ + Math.cos(this.age * 0.075) * 0.18 * ease;
            this.setPos(x, y, z);
            this.emitTrail(serverLevel);
            if (this.age >= RISE_TICKS) {
                this.burst = true;
                this.explode(serverLevel);
            }
        } else {
            this.emitLinger(serverLevel);
            // Задержку отсчитывает ракета, поскольку тень самолёта не сохраняется в чанке.
            if (this.dropPending && this.age - RISE_TICKS >= EntityPlaneShadow.DROP_DELAY_TICKS) {
                this.dropPending = false;
                EntitySupplyDrop.spawn(serverLevel, this.getX(), this.getZ());
            }
        }
        this.age++;
        this.entityData.set(DATA_AGE, this.age);
        if (this.age > RISE_TICKS + LINGER_TICKS) {
            this.discard();
        }
    }

    /** След ракеты при подъёме: красные и оранжевые искры, пламя, дым и белые искорки. */
    private void emitTrail(ServerLevel level) {
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();
        int a = this.age;
        // Первые тики ракета ещё рядом с камерой: крупные частицы в этот момент выглядели
        // бы гигантскими красными квадратами на полэкрана. Поэтому дым и пламя начинаем
        // с 8-10 тиков, а красно-оранжевую пыль - только когда ракета уже высоко (20+).
        if (a >= 8) {
            broadcast(level, ParticleTypes.FLAME, x, y - 0.5, z, 2, 0.10, 0.16, 0.10, 0.015);
        }
        if (a >= 10) {
            broadcast(level, ParticleTypes.SMOKE, x, y - 0.4, z, a >= 20 ? 2 : 1, 0.12, 0.16, 0.12, 0.008);
        }
        if (a >= 20) {
            float grow = 2.2F + 1.8F * (a - 20) / (float) (RISE_TICKS - 20);
            broadcast(level, new DustParticleOptions(COL_RED, grow), x, y - 0.3, z, 4, 0.16, 0.34, 0.16, 0.025);
            broadcast(level, new DustParticleOptions(COL_ORANGE, grow * 0.85F), x, y - 0.5, z, 3, 0.16, 0.32, 0.16, 0.02);
        }
        if ((a & 1) == 0 && a >= 6) {
            broadcast(level, ParticleTypes.END_ROD, x, y - 0.2, z, 2, 0.10, 0.14, 0.10, 0.0);
            broadcast(level, ParticleTypes.FIREWORK, x, y - 0.3, z, 2, 0.10, 0.16, 0.10, 0.02);
        }
    }

    /** Взрыв на зените: яркая вспышка, расходящийся красный залп, громкий хлопок. */
    private void explode(ServerLevel level) {
        Vec3 c = this.position();
        bursts++;
        lastBurstY = c.y;
        this.playBurst(level, c);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST,
                SoundSource.PLAYERS, 18.0F, 0.9F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_TWINKLE,
                SoundSource.PLAYERS, 8.0F, 1.0F);

        BlockPos candidate = BlockPos.containing(c);
        if (level.isInWorldBounds(candidate) && level.getBlockState(candidate).isAir()) {
            level.setBlock(candidate, Blocks.LIGHT.defaultBlockState(), Block.UPDATE_CLIENTS);
            this.lightPos = candidate;
        }
        // Сброс сработает и в измерении без неба, где нет тени самолёта.
        this.dropPending = true;
        EntityPlaneShadow.spawn(level, c);
    }

    private void playBurst(ServerLevel level, Vec3 c) {
        broadcast(level, ParticleTypes.FLASH, c.x, c.y, c.z, 3, 0.2, 0.2, 0.2, 0.0);
        broadcast(level, new DustParticleOptions(COL_WHITE, 4.5F), c.x, c.y, c.z,
                30, 2.4, 2.4, 2.4, 1.2);
        broadcast(level, new DustParticleOptions(COL_RED, 4.2F), c.x, c.y, c.z,
                70, 4.6, 4.6, 4.6, 1.05);
        broadcast(level, new DustParticleOptions(COL_ORANGE, 3.6F), c.x, c.y, c.z,
                55, 5.0, 5.0, 5.0, 0.85);
        broadcast(level, ParticleTypes.FIREWORK, c.x, c.y, c.z,
                55, 3.8, 3.8, 3.8, 1.15);
        broadcast(level, ParticleTypes.END_ROD, c.x, c.y, c.z,
                35, 3.2, 3.2, 3.2, 0.8);
        broadcast(level, ParticleTypes.FLAME, c.x, c.y, c.z,
                25, 2.6, 2.6, 2.6, 0.6);
        broadcast(level, ParticleTypes.SMOKE, c.x, c.y, c.z,
                20, 3.0, 3.0, 3.0, 0.2);
    }

    /** Осыпающиеся красные угольки после взрыва (пониженная нагрузка, вторую вспышку рисует клиент). */
    private void emitLinger(ServerLevel level) {
        int t = this.age - (RISE_TICKS + 1);
        if (t == 17) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_TWINKLE,
                    SoundSource.PLAYERS, 9.0F, 1.25F);
        }
        double k = Math.max(0.0, 1.0 - (double) t / LINGER_TICKS);
        double fall = 20.0 * ((double) t / LINGER_TICKS);
        double x = this.getX();
        double y = this.getY() - fall;
        double z = this.getZ();
        double spread = 2.8 + 5.0 * ((double) t / LINGER_TICKS);
        broadcast(level, new DustParticleOptions(COL_RED, 2.2F + 1.2F * (float) k), x, y, z,
                2, spread, spread * 0.75, spread, 0.07);
        broadcast(level, new DustParticleOptions(COL_ORANGE, 2.4F), x, y, z,
                2, spread * 0.85, spread * 0.65, spread * 0.85, 0.05);
        if (t % 2 == 0) {
            broadcast(level, ParticleTypes.SMOKE, x, y - 0.8, z,
                    1, spread * 0.8, spread * 0.5, spread * 0.8, 0.03);
        }
        if (t % 4 == 0) {
            broadcast(level, ParticleTypes.END_ROD, x, y, z,
                    1, spread * 0.7, spread * 0.6, spread * 0.7, 0.04);
            broadcast(level, ParticleTypes.FIREWORK, x, y, z,
                    1, spread * 0.8, spread * 0.7, spread * 0.8, 0.05);
        }
    }

    /**
     * Рассылает частицы всем игрокам измерения в дальнем режиме: на высоте 120+ блоков
     * обычный {@code sendParticles} (радиус 32) до игрока на земле не долетает.
     */
    private static void broadcast(ServerLevel level, ParticleOptions particle, double x, double y, double z,
            int count, double dx, double dy, double dz, double speed) {
        List<ServerPlayer> players = level.players();
        for (int i = 0; i < players.size(); i++) {
            level.sendParticles(players.get(i), particle, true, x, y, z, count, dx, dy, dz, speed);
        }
    }

    /** Гасит временный свет при исчезновении ракеты (в том числе при выгрузке/удалении). */
    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel serverLevel && this.lightPos != null) {
            if (serverLevel.getBlockState(this.lightPos).is(Blocks.LIGHT)) {
                serverLevel.setBlock(this.lightPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            this.lightPos = null;
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", this.age);
        tag.putDouble("StartX", this.startX);
        tag.putDouble("StartY", this.startY);
        tag.putDouble("StartZ", this.startZ);
        tag.putDouble("ApexY", this.apexY);
        tag.putBoolean("DropPending", this.dropPending);
        if (this.lightPos != null) {
            tag.putLong("Light", this.lightPos.asLong());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.age = tag.getInt("Age");
        this.startX = tag.getDouble("StartX");
        this.startY = tag.getDouble("StartY");
        this.startZ = tag.getDouble("StartZ");
        this.apexY = tag.contains("ApexY") ? tag.getDouble("ApexY") : this.startY + RISE_HEIGHT;
        this.burst = this.age > RISE_TICKS;
        this.entityData.set(DATA_AGE, this.age);
        // В 3.3.0 ящик уже появлялся при взрыве. Отсутствующий флаг означает, что повторять сброс нельзя.
        this.dropPending = tag.getBoolean("DropPending");
        if (tag.contains("Light")) {
            this.lightPos = BlockPos.of(tag.getLong("Light"));
        }
    }
}
