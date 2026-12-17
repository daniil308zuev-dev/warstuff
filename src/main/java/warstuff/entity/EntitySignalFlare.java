package warstuff.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;

/**
 * Сигнальная ракета (3.1, выстрел ракетницы): взлетает вверх с огненным следом, на зените
 * вспыхивает, ставит временный источник света ({@code minecraft:light} на время горения),
 * вызывает в небе тень самолёта с гулом двигателей ({@link EntityPlaneShadow}) и сброс
 * припасов ({@link EntitySupplyDrop}). Через {@link #LINGER_TICKS} тиков после вспышки
 * гаснет и убирает свет. Рендерится текстурой предмета через {@code ThrownItemRenderer}.
 */
public class EntitySignalFlare extends Entity implements ItemSupplier {
    /** Сколько тиков ракета поднимается (0.85 блока/тик, около 18 блоков). */
    public static final int RISE_TICKS = 20;
    /** Сколько тиков горит в зените после вспышки. */
    public static final int LINGER_TICKS = 30;
    private static final double RISE_SPEED = 0.85;

    private int age;
    @Nullable
    private BlockPos lightPos;

    public EntitySignalFlare(EntityType<? extends EntitySignalFlare> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public EntitySignalFlare(Level level, Player thrower) {
        this(WEntities.SIGNAL_FLARE.get(), level);
        this.setPos(thrower.getX(), thrower.getEyeY() + 0.2, thrower.getZ());
        this.setDeltaMovement(0.0, RISE_SPEED, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(WItems.FLARE_GUN.get());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 4096.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.age <= RISE_TICKS) {
            this.setDeltaMovement(0.0, RISE_SPEED, 0.0);
            this.move(MoverType.SELF, this.getDeltaMovement());
            if (this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.FLAME,
                        this.getX(), this.getY() - 0.2, this.getZ(), 2, 0.06, 0.06, 0.06, 0.01);
                serverLevel.sendParticles(ParticleTypes.SMOKE,
                        this.getX(), this.getY(), this.getZ(), 2, 0.05, 0.05, 0.05, 0.01);
                serverLevel.sendParticles(ParticleTypes.END_ROD,
                        this.getX(), this.getY() - 0.3, this.getZ(), 1, 0.04, 0.04, 0.04, 0.005);
            }
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            if (this.age == RISE_TICKS + 1) {
                Vec3 center = this.position();
                serverLevel.sendParticles(ParticleTypes.FLASH, center.x, center.y, center.z, 2, 0.1, 0.1, 0.1, 0.0);
                serverLevel.sendParticles(ParticleTypes.FIREWORK, center.x, center.y, center.z, 48, 0.45, 0.45, 0.45, 0.65);
                serverLevel.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 28, 0.35, 0.35, 0.35, 0.35);
                serverLevel.playSound(null, center.x, center.y, center.z,
                        SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.5F, 1.0F);
                BlockPos candidate = BlockPos.containing(center);
                if (serverLevel.isInWorldBounds(candidate) && serverLevel.getBlockState(candidate).isAir()) {
                    serverLevel.setBlock(candidate, Blocks.LIGHT.defaultBlockState(), Block.UPDATE_CLIENTS);
                    this.lightPos = candidate;
                }
                EntitySupplyDrop.spawn(serverLevel, center.x, center.z);
                EntityPlaneShadow.spawn(serverLevel, center);
            } else if (this.age > RISE_TICKS + 1) {
                Vec3 center = this.position();
                serverLevel.sendParticles(ParticleTypes.END_ROD,
                        center.x, center.y - 0.2, center.z, 2, 0.4, 0.35, 0.4, 0.02);
                serverLevel.sendParticles(ParticleTypes.FIREWORK,
                        center.x, center.y - 0.2, center.z, 2, 0.4, 0.35, 0.4, 0.05);
            }
        }
        this.age++;
        if (this.age > RISE_TICKS + 1 + LINGER_TICKS) {
            this.discard();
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
        if (this.lightPos != null) {
            tag.putLong("Light", this.lightPos.asLong());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.age = tag.getInt("Age");
        if (tag.contains("Light")) {
            this.lightPos = BlockPos.of(tag.getLong("Light"));
        }
    }
}
