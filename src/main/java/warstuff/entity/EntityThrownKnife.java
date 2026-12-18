package warstuff.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import warstuff.registry.WEntities;
import warstuff.registry.WItems;
import warstuff.registry.WTriggers;

/** Нож застревает в твёрдой поверхности и возвращается предметом через 10 секунд. */
public class EntityThrownKnife extends ThrowableItemProjectile {
    private static final int MAX_FLIGHT_TICKS = 200;
    private static final EntityDataAccessor<Integer> FACE =
            SynchedEntityData.defineId(EntityThrownKnife.class, EntityDataSerializers.INT);
    private float damage = 6.0F;
    private BlockPos anchor;
    private int embeddedTicks;

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACE, -1);
    }

    public boolean isEmbedded() {
        return this.entityData.get(FACE) >= 0;
    }

    public Direction face() {
        return Direction.from3DDataValue(this.entityData.get(FACE));
    }

    public EntityThrownKnife(EntityType<? extends EntityThrownKnife> type, Level level) {
        super(type, level);
    }

    public EntityThrownKnife(Level level, LivingEntity owner, ItemStack stack, float damage) {
        super(WEntities.THROWN_KNIFE.get(), owner, level);
        this.setItem(stack);
        this.damage = damage;
    }

    public float damage() {
        return this.damage;
    }

    @Override
    protected Item getDefaultItem() {
        return WItems.KNIFE.get();
    }

    @Override
    public void tick() {
        if (isEmbedded()) {
            this.setDeltaMovement(Vec3.ZERO);
            if (this.level() instanceof ServerLevel server && (++embeddedTicks >= MAX_FLIGHT_TICKS
                    || server.getBlockState(anchor).getCollisionShape(server, anchor).isEmpty())) {
                dropKnife(server);
                discard();
            }
            return;
        }
        super.tick();
        if (!this.level().isClientSide && !this.isRemoved() && this.tickCount > MAX_FLIGHT_TICKS) {
            if (this.level() instanceof ServerLevel serverLevel) {
                this.dropKnife(serverLevel);
            }
            this.discard();
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel serverLevel) || this.isRemoved()) {
            return;
        }
        if (result instanceof BlockHitResult block && result.getType() == HitResult.Type.BLOCK) {
            anchor = block.getBlockPos().immutable();
            var state = serverLevel.getBlockState(anchor);
            if (!state.getCollisionShape(serverLevel, anchor).isEmpty()) {
                this.entityData.set(FACE, block.getDirection().get3DDataValue());
                this.setPos(block.getLocation().relative(block.getDirection(), .055));
                this.setDeltaMovement(Vec3.ZERO);
                this.setNoGravity(true);
                this.hasImpulse = true;
                serverLevel.playSound(null, anchor, state.getSoundType(serverLevel, anchor, this).getHitSound(),
                        SoundSource.PLAYERS, .85F, 1.18F);
                return;
            }
        }
        Entity owner = this.getOwner();
        if (result instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
            boolean hurt = living.hurt(serverLevel.damageSources().thrown(this, owner), this.damage);
            if (hurt && owner instanceof ServerPlayer player && living.isDeadOrDying()) {
                WTriggers.fire(player, "knife_thrown_kill");
            }
        }
        this.dropKnife(serverLevel);
        this.discard();
    }

    /** Оставляет нож на земле в точке попадания (один раз: после выпадения стак очищается). */
    private void dropKnife(ServerLevel level) {
        ItemStack stack = this.getItem();
        if (stack.isEmpty()) {
            return;
        }
        ItemStack dropStack = stack.copy();
        this.setItem(ItemStack.EMPTY);
        ItemEntity drop = new ItemEntity(level, this.getX(), this.getY(), this.getZ(), dropStack);
        drop.setPickUpDelay(10);
        level.addFreshEntity(drop);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", this.damage);
        if (isEmbedded()) {
            tag.putLong("Anchor", anchor.asLong());
            tag.putInt("EmbeddedTicks", embeddedTicks);
            tag.putInt("Face", this.entityData.get(FACE));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.damage = tag.getFloat("Damage");
        if (tag.contains("Anchor")) {
            anchor = BlockPos.of(tag.getLong("Anchor"));
            embeddedTicks = tag.getInt("EmbeddedTicks");
            this.entityData.set(FACE, tag.getInt("Face"));
            this.setNoGravity(true);
        }
    }
}
