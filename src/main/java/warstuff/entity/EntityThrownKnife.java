package warstuff.entity;

import net.minecraft.nbt.CompoundTag;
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

/**
 * Брошенный нож (2.13). Летит как снежок (рендерится текстурой предмета через
 * {@code ThrownItemRenderer}), при попадании в живое существо наносит урон ножа, при
 * попадании в блок или существо оставляет на земле предмет-нож, который можно подобрать.
 * Если нож убил моба, владельцу-игроку шлётся событие достижения "knife_thrown_kill".
 * Если нож так и не попал (долетел/завис), через 200 тиков он тоже падает предметом.
 */
public class EntityThrownKnife extends ThrowableItemProjectile {
    private static final int MAX_FLIGHT_TICKS = 200;
    private float damage = 6.0F;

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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.damage = tag.getFloat("Damage");
    }
}
