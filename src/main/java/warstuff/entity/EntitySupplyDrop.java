package warstuff.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import warstuff.airdrop.AirdropLoot;
import warstuff.block.wSupplyCrateBlock;
import warstuff.block.wSupplyCrateBlockEntity;
import warstuff.registry.WBlocks;
import warstuff.registry.WEntities;

/**
 * Ящик сброса припасов (3.1, 3.3): появляется на {@link #DROP_HEIGHT} блоков выше точки
 * приземления (на высоте, с которой его сбрасывает самолёт), медленно опускается на
 * большом парашюте (рендерер {@code SupplyDropRenderer} рисует военный ящик с 5-блочным
 * куполом и стропами), слегка покачиваясь, и приземляется в блок {@code wsupplycrate} с
 * лутом {@link AirdropLoot}.
 * Ящик помечается в persistent data, чтобы достижение "airdrop_opened" отличало его от
 * обычных контейнеров; если место занято или ящик не сел за {@link #MAX_AGE} тиков, лут
 * выпадает предметами.
 */
public class EntitySupplyDrop extends Entity {
    /** Высота появления над точкой приземления в блоках (сброс с самолёта; ограничена сверху высотой мира). */
    public static final int DROP_HEIGHT = 105;
    /** Скорость спуска в блоках за тик (~12 секунд с 105 блоков под куполом). */
    public static final double DESCENT_SPEED = 0.45;
    /** Страховочный таймаут: если за это время не сел, лут выпадает предметами. */
    public static final int MAX_AGE = 1200;
    /** Амплитуда покачивания под парашютом в блоках. */
    private static final double SWAY = 0.35;

    private int age;
    private BlockPos targetPos;

    public EntitySupplyDrop(EntityType<? extends EntitySupplyDrop> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Создаёт и добавляет в мир ящик, нацеленный в случайную точку рядом с (sourceX, sourceZ). */
    public static EntitySupplyDrop spawn(ServerLevel level, double sourceX, double sourceZ) {
        RandomSource random = level.random;
        int tx = Mth.floor(sourceX) + random.nextInt(9) - 4;
        int tz = Mth.floor(sourceZ) + random.nextInt(9) - 4;
        BlockPos target = findLanding(level, tx, tz);
        EntitySupplyDrop drop = new EntitySupplyDrop(WEntities.SUPPLY_DROP.get(), level);
        drop.targetPos = target;
        double spawnY = Math.min(level.getMaxBuildHeight() - 8.0, target.getY() + DROP_HEIGHT);
        drop.setPos(target.getX() + 0.5, spawnY, target.getZ() + 0.5);
        level.addFreshEntity(drop);
        return drop;
    }

    /**
     * Ищет точку приземления: сначала в центральной колонке, затем в соседних колонках в
     * радиусе 3 блоков (по возрастанию расстояния). Так ящик не падает в воду или лаву,
     * если рядом есть твёрдая земля; если суши рядом нет, возвращается верх центральной
     * колонки (лут выпадет предметами).
     */
    private static BlockPos findLanding(ServerLevel level, int centerX, int centerZ) {
        for (int radius = 0; radius <= 3; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    BlockPos candidate = findLandingInColumn(level, centerX + dx, centerZ + dz);
                    if (candidate != null) {
                        return candidate;
                    }
                }
            }
        }
        level.getChunk(centerX >> 4, centerZ >> 4);
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centerX, centerZ);
        return new BlockPos(centerX, Math.max(level.getMinBuildHeight() + 1, top), centerZ);
    }

    /** Свободная клетка с твёрдой опорой снизу в одной колонке (от высшей точки вниз). */
    private static BlockPos findLandingInColumn(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int bottom = Math.max(level.getMinBuildHeight() + 1, top - 8);
        for (int y = top; y >= bottom; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.getFluidState(pos).isEmpty()) {
                break;
            }
            if (isDryLanding(level, pos)) {
                return pos;
            }
        }
        return null;
    }

    private static boolean isDryLanding(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        return !level.isOutsideBuildHeight(pos)
                && level.getFluidState(pos).isEmpty()
                && level.getFluidState(below).isEmpty()
                && level.getBlockState(pos).canBeReplaced()
                && level.getBlockState(below).isSolid();
    }

    public BlockPos targetPos() {
        return this.targetPos;
    }

    /** Возраст в тиках (для покачивания в рендерере). */
    public int age() {
        return this.age;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 65536.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            // На клиенте ящик только рисуется: позицию и возраст присылает сервер. Раньше
            // здесь стоял discard() для не-ServerLevel, из-за чего сущность исчезала на
            // клиенте в первый же тик и парашют с ящиком вообще не рендерились (3.3).
            this.age++;
            return;
        }
        if (!(this.level() instanceof ServerLevel serverLevel) || this.targetPos == null) {
            this.discard();
            return;
        }
        this.age++;
        if (this.getY() > this.targetPos.getY() + 0.05 && this.age <= MAX_AGE) {
            this.xo = this.getX();
            this.yo = this.getY();
            this.zo = this.getZ();
            double x = this.targetPos.getX() + 0.5 + Math.sin(this.age * 0.07) * SWAY;
            double z = this.targetPos.getZ() + 0.5 + Math.cos(this.age * 0.055) * SWAY;
            double y = Math.max(this.targetPos.getY() + 0.05, this.getY() - DESCENT_SPEED);
            this.setPos(x, y, z);
            serverLevel.sendParticles(ParticleTypes.WHITE_SMOKE,
                    x, y + 3.4, z, 2, 0.6, 0.1, 0.6, 0.01);
            if (this.age % 5 == 0) {
                serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        x, y + 3.6, z, 2, 0.5, 0.08, 0.5, 0.006);
            }
        } else {
            this.land(serverLevel);
        }
    }

    private void land(ServerLevel level) {
        BlockPos pos = this.targetPos;
        boolean placed = false;
        if (this.age <= MAX_AGE && isDryLanding(level, pos)) {
            Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(level.random);
            BlockState crate = WBlocks.WSUPPLYCRATE.get().defaultBlockState()
                    .setValue(wSupplyCrateBlock.FACING, facing)
                    .setValue(wSupplyCrateBlock.OPEN, Boolean.FALSE);
            if (level.setBlock(pos, crate, Block.UPDATE_ALL)
                    && level.getBlockEntity(pos) instanceof wSupplyCrateBlockEntity supplyCrate) {
                AirdropLoot.fill(supplyCrate, level.random);
                placed = true;
            }
        }
        if (placed) {
            level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.9F, 0.65F);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 18, 1.1, 0.2, 1.1, 0.012);
            level.sendParticles(ParticleTypes.WHITE_SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 14, 1.0, 0.2, 1.0, 0.012);
        } else {
            AirdropLoot.dropChestItems(level,
                    new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), level.random);
        }
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", this.age);
        if (this.targetPos != null) {
            tag.putLong("Target", this.targetPos.asLong());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.age = tag.getInt("Age");
        if (tag.contains("Target")) {
            this.targetPos = BlockPos.of(tag.getLong("Target"));
        }
    }
}
