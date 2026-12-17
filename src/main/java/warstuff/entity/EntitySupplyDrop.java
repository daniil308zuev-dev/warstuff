package warstuff.entity;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import warstuff.airdrop.AirdropLoot;
import warstuff.registry.WEntities;

/**
 * Ящик сброса припасов (2.14): медленно опускается с парашютом (дымный след) в точку,
 * выбранную при вызове ракеты, и приземляется в сундук с лутом {@link AirdropLoot}.
 * Сундук помечается в persistent data, чтобы достижение "airdrop_opened" отличало его от
 * обычных сундуков. Рендерится иконкой сундука как летящий предмет
 * ({@code ThrownItemRenderer}); если место приземления занято, лут выпадает предметами.
 */
public class EntitySupplyDrop extends Entity implements ItemSupplier {
    /** Высота появления над точкой приземления в блоках. */
    public static final int DROP_HEIGHT = 24;
    /** Скорость спуска в блоках за тик. */
    public static final double DESCENT_SPEED = 0.25;
    /** Страховочный таймаут: если за это время не сел, лут выпадает предметами. */
    public static final int MAX_AGE = 400;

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
        drop.setPos(target.getX() + 0.5, target.getY() + DROP_HEIGHT, target.getZ() + 0.5);
        drop.setDeltaMovement(0.0, -DESCENT_SPEED, 0.0);
        level.addFreshEntity(drop);
        return drop;
    }

    /** Ищет в колонке свободную клетку с твёрдой опорой снизу (от высшей точки вниз). */
    private static BlockPos findLanding(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int bottom = Math.max(level.getMinBuildHeight() + 1, top - 8);
        for (int y = top; y >= bottom; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).canBeReplaced() && level.getBlockState(pos.below()).isSolid()) {
                return pos;
            }
        }
        return new BlockPos(x, top, z);
    }

    public BlockPos targetPos() {
        return this.targetPos;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(Items.CHEST);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 4096.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (!(this.level() instanceof ServerLevel serverLevel) || this.targetPos == null) {
            this.discard();
            return;
        }
        this.age++;
        if (this.getY() > this.targetPos.getY() + 0.05 && this.age <= MAX_AGE) {
            this.setDeltaMovement(0.0, -DESCENT_SPEED, 0.0);
            this.move(MoverType.SELF, this.getDeltaMovement());
            serverLevel.sendParticles(ParticleTypes.WHITE_SMOKE,
                    this.getX(), this.getY() + 0.9, this.getZ(), 2, 0.22, 0.08, 0.22, 0.01);
            if (this.age % 5 == 0) {
                serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        this.getX(), this.getY() + 1.0, this.getZ(), 1, 0.15, 0.05, 0.15, 0.005);
            }
        } else {
            this.land(serverLevel);
        }
    }

    private void land(ServerLevel level) {
        BlockPos pos = this.targetPos;
        BlockState state = level.getBlockState(pos);
        boolean canPlace = this.age <= MAX_AGE && state.canBeReplaced()
                && level.getBlockState(pos.below()).isSolid();
        if (canPlace) {
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof ChestBlockEntity chest) {
                AirdropLoot.fill(chest, level.random);
            }
            level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.9F, 0.7F);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 16, 0.45, 0.15, 0.45, 0.01);
            level.sendParticles(ParticleTypes.WHITE_SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 12, 0.4, 0.15, 0.4, 0.01);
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
