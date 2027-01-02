package warstuff.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import warstuff.item.AntidoteItem;
import warstuff.item.HazmatArmorItem;
import warstuff.item.wGasMaskItem;
import warstuff.registry.WBlockEntities;
import warstuff.registry.WEffects;
import warstuff.registry.WParticles;
import warstuff.registry.WTriggers;

/**
 * Логика локального облака токсичного газа от повреждённой бочки (4.1.0).
 * Стены, стёкла химзащиты и закрытые гермодвери надёжно удерживают газ внутри отсека.
 */
public final class HazardBarrelBlockEntity extends BlockEntity {
    public static final double GAS_RADIUS = 4.5;
    public static final double PARTICLE_RADIUS = 3.6;
    private static final String DRAIN_TICK_TAG = "warstuff_gas_drain_tick";
    private static final String EMPTY_WARN_TAG = "warstuff_gas_empty_warn";

    public HazardBarrelBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.HAZARD_BARREL.get(), pos, state);
    }

    public static void tickServer(Level level, BlockPos pos, BlockState state, HazardBarrelBlockEntity barrel) {
        if (!(level instanceof ServerLevel server) || !state.getValue(HazardBarrelBlock.LEAKING)) {
            return;
        }
        long gameTime = server.getGameTime();
        if (Math.floorMod(gameTime + pos.asLong(), 10L) != 0L) {
            return;
        }
        exposeNearby(server, pos);
    }

    /** Применяет эффект облака ко всем незащищённым сущностям в зоне видимости бочки. */
    public static void exposeNearby(ServerLevel server, BlockPos pos) {
        BlockState state = server.getBlockState(pos);
        if (!(state.getBlock() instanceof HazardBarrelBlock) || !state.getValue(HazardBarrelBlock.LEAKING)) {
            return;
        }
        Vec3 vent = ventOrigin(server, pos);
        AABB box = new AABB(pos).inflate(GAS_RADIUS);
        for (LivingEntity entity : server.getEntitiesOfClass(LivingEntity.class, box)) {
            exposeEntity(server, pos, vent, entity);
        }
    }

    /** Проверяет дистанцию, видимость через стены и применяет воздействие бочки к конкретной сущности. */
    public static boolean exposeEntity(ServerLevel server, BlockPos pos, LivingEntity entity) {
        BlockState state = server.getBlockState(pos);
        if (!(state.getBlock() instanceof HazardBarrelBlock) || !state.getValue(HazardBarrelBlock.LEAKING)) {
            return false;
        }
        return exposeEntity(server, pos, ventOrigin(server, pos), entity);
    }

    private static boolean exposeEntity(ServerLevel server, BlockPos pos, Vec3 vent, LivingEntity entity) {
        if (!entity.isAlive() || entity.isSpectator() || entity instanceof ArmorStand) {
            return false;
        }
        if (entity instanceof Player player && player.isCreative()) {
            return false;
        }
        if (entity.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > GAS_RADIUS * GAS_RADIUS) {
            return false;
        }
        if (isBlockedByWall(server, pos, vent, entity)) {
            return false;
        }
        applyExposure(server, entity);
        return true;
    }

    private static Vec3 ventOrigin(Level level, BlockPos pos) {
        BlockPos above = pos.above();
        if (level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
            return new Vec3(pos.getX() + 0.5, pos.getY() + 1.06, pos.getZ() + 0.5);
        }
        return Vec3.atCenterOf(pos);
    }

    public static boolean isBlockedByWall(Level level, BlockPos barrelPos, Vec3 vent, LivingEntity entity) {
        Vec3 target = entity.getEyePosition();
        if (target.distanceToSqr(vent) < 0.25) {
            return false;
        }
        Vec3 start = vent;
        if (BlockPos.containing(start).equals(barrelPos)) {
            Vec3 delta = target.subtract(start);
            if (delta.lengthSqr() < 0.36) return false;
            start = start.add(delta.normalize().scale(0.55));
        }
        BlockHitResult hit = level.clip(new ClipContext(start, target,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        return hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(barrelPos);
    }

    private static void applyExposure(ServerLevel server, LivingEntity entity) {
        if (AntidoteItem.isImmune(entity)) {
            return;
        }
        long gameTime = server.getGameTime();
        boolean hasMask = wGasMaskItem.hasActiveFilter(entity);
        boolean wornEmptyMask = wGasMaskItem.isWornBy(entity) && !hasMask;
        boolean hasSuit = HazmatArmorItem.isFullSuit(entity);

        if (hasMask && hasSuit) {
            drainOncePerSecond(entity, gameTime);
            if (entity instanceof ServerPlayer sp) {
                WTriggers.fire(sp, "hazard_suited");
            }
            return;
        }
        if (hasMask) {
            drainOncePerSecond(entity, gameTime);
            // Противогаз защищает дыхание, но без защитного костюма кожа получает лёгкий химический ожог.
            if (!entity.hasEffect(WEffects.TOXIC_GAS)) {
                entity.addEffect(new MobEffectInstance(WEffects.TOXIC_GAS, 45, 0, false, true, true));
            }
            return;
        }
        if (hasSuit) {
            // Костюм закрывает тело, но без фильтра газ поражает дыхание и вызывает тошноту.
            entity.addEffect(new MobEffectInstance(WEffects.TOXIC_GAS, 50, 0, false, true, true));
            entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0, false, false, true));
            warnEmptyMask(entity, wornEmptyMask, gameTime);
            return;
        }
        // Без защиты или с пустым фильтром — тяжёлое химическое поражение.
        entity.addEffect(new MobEffectInstance(WEffects.TOXIC_GAS, 60, 1, false, true, true));
        entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 90, 0, false, false, true));
        warnEmptyMask(entity, wornEmptyMask, gameTime);
    }

    private static void drainOncePerSecond(LivingEntity entity, long gameTime) {
        long last = entity.getPersistentData().getLong(DRAIN_TICK_TAG);
        if (gameTime - last < 20L) {
            return;
        }
        entity.getPersistentData().putLong(DRAIN_TICK_TAG, gameTime);
        int left = wGasMaskItem.drainFilter(entity, 1);
        if (left == 0 && entity instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("message.warstuff.gasmask.filter_empty")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    private static void warnEmptyMask(LivingEntity entity, boolean wornEmptyMask, long gameTime) {
        if (!wornEmptyMask || !(entity instanceof ServerPlayer sp)) return;
        long last = sp.getPersistentData().getLong(EMPTY_WARN_TAG);
        if (gameTime - last >= 60L) {
            sp.getPersistentData().putLong(EMPTY_WARN_TAG, gameTime);
            sp.displayClientMessage(Component.translatable("message.warstuff.gasmask.filter_empty")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    public static void tickClient(Level level, BlockPos pos, BlockState state, HazardBarrelBlockEntity barrel) {
        if (!state.getValue(HazardBarrelBlock.LEAKING)) {
            return;
        }
        if ((level.getGameTime() + pos.asLong()) % 2L != 0L) {
            return;
        }
        RandomSource rand = level.random;
        // Струя газа прямо из пробоины в корпусе бочки.
        level.addParticle(WParticles.TOXIC_GAS.get(),
                pos.getX() + 0.5 + (rand.nextDouble() - 0.5) * 0.35,
                pos.getY() + 0.78 + rand.nextDouble() * 0.25,
                pos.getZ() + 0.5 + (rand.nextDouble() - 0.5) * 0.35,
                (rand.nextDouble() - 0.5) * 0.018,
                0.012 + rand.nextDouble() * 0.012,
                (rand.nextDouble() - 0.5) * 0.018);

        // Локальная стелющаяся завеса вокруг бочки (не проходит сквозь стены).
        Vec3 vent = ventOrigin(level, pos);
        for (int i = 0; i < 3; i++) {
            double angle = rand.nextDouble() * Math.PI * 2.0;
            double dist = 0.5 + rand.nextDouble() * (PARTICLE_RADIUS - 0.5);
            double px = pos.getX() + 0.5 + Math.cos(angle) * dist;
            double py = pos.getY() + 0.35 + rand.nextDouble() * 1.45;
            double pz = pos.getZ() + 0.5 + Math.sin(angle) * dist;
            BlockPos sample = BlockPos.containing(px, py, pz);
            if (!level.getBlockState(sample).getCollisionShape(level, sample).isEmpty()) {
                continue;
            }
            BlockHitResult hit = level.clip(new ClipContext(vent, new Vec3(px, py, pz),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(pos)) {
                continue;
            }
            level.addParticle(WParticles.TOXIC_GAS.get(), px, py, pz,
                    (rand.nextDouble() - 0.5) * 0.012,
                    0.004 + rand.nextDouble() * 0.008,
                    (rand.nextDouble() - 0.5) * 0.012);
        }
    }
}
