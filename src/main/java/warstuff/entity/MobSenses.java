package warstuff.entity;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import warstuff.WarStuff;

/**
 * Что дым и вспышка делают с мобами.
 *
 * <p>Дым: моб теряет цель, если между ними облако, и не берёт её снова, пока дым не рассеется.
 * В упор ({@link #TOUCH} блока) дым не спасает. Вспышка: моб на пару секунд замирает, роняет
 * цель и не атакует. Боссы и Страж (он слышит, а не видит) не поддаются.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class MobSenses {
    /** Ближе этого расстояния моб находит цель и в дыму. */
    public static final double TOUCH = 2.5;
    /** Дальность, на которой облако сбивает уже выбранную цель. */
    private static final double SMOKE_REACH = 48;
    private static final ResourceLocation STUN =
            ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, "flash_stun");

    private static final Map<Mob, Long> STUNNED = new WeakHashMap<>();

    private MobSenses() {
    }

    private static boolean immune(Mob mob) {
        return mob instanceof Warden || mob.getType().is(Tags.EntityTypes.BOSSES);
    }

    /** Закрыта ли цель дымом для этого моба. */
    public static boolean hidden(Mob mob, LivingEntity target) {
        if (immune(mob) || mob.distanceToSqr(target) < TOUCH * TOUCH) {
            return false;
        }
        Vec3 from = mob.getEyePosition();
        Vec3 to = target.getEyePosition();
        AABB line = new AABB(from, to).inflate(EntitySmokeGrenade.RADIUS);
        for (var smoke : mob.level().getEntitiesOfClass(EntitySmokeGrenade.class, line, EntitySmokeGrenade::isSmoking)) {
            if (smoke.blocks(from, to)) {
                return true;
            }
        }
        return false;
    }

    /** Вызывается облаком: мобы вокруг, которые целились сквозь него, теряют цель. */
    static void breakSight(ServerLevel level, EntitySmokeGrenade smoke) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, smoke.getBoundingBox().inflate(SMOKE_REACH, 16, SMOKE_REACH))) {
            LivingEntity target = target(mob);
            if (target != null && !immune(mob) && mob.distanceToSqr(target) >= TOUCH * TOUCH
                    && smoke.blocks(mob.getEyePosition(), target.getEyePosition())) {
                forget(mob);
            }
        }
    }

    private static LivingEntity target(Mob mob) {
        LivingEntity target = mob.getTarget();
        if (target == null && mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
            target = mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        }
        return target;
    }

    private static void forget(Mob mob) {
        mob.setTarget(null);
        mob.setLastHurtByMob(null);
        // Пиглины, хоглины и другие мобы с «мозгом» хранят цель отдельно.
        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        mob.getNavigation().stop();
    }

    /** Останавливает моба на указанное число тиков. */
    public static void stun(Mob mob, int ticks) {
        if (immune(mob) || ticks <= 0) {
            return;
        }
        STUNNED.merge(mob, mob.level().getGameTime() + ticks, Math::max);
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(STUN)) {
            speed.addTransientModifier(new AttributeModifier(STUN, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        hold(mob);
    }

    public static boolean stunned(Mob mob) {
        Long until = STUNNED.get(mob);
        return until != null && mob.level().getGameTime() < until;
    }

    private static void hold(Mob mob) {
        forget(mob);
        // Mob возвращает флаги раз в пять тиков, поэтому снимаем их перед каждым тиком.
        for (Goal.Flag flag : Goal.Flag.values()) {
            mob.goalSelector.disableControlFlag(flag);
            mob.targetSelector.disableControlFlag(flag);
        }
        if (mob instanceof Creeper creeper) {
            creeper.setSwellDir(-1);
        }
    }

    private static void release(Mob mob) {
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(STUN);
        }
        for (Goal.Flag flag : Goal.Flag.values()) {
            mob.goalSelector.enableControlFlag(flag);
            mob.targetSelector.enableControlFlag(flag);
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || STUNNED.isEmpty()) {
            return;
        }
        for (Iterator<Map.Entry<Mob, Long>> it = STUNNED.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            Mob mob = entry.getKey();
            if (mob.level() != level) {
                continue;
            }
            if (mob.isRemoved() || level.getGameTime() >= entry.getValue()) {
                release(mob);
                it.remove();
                continue;
            }
            hold(mob);
            if (level.getGameTime() % 6 == 0) {
                double angle = level.getGameTime() * 0.35;
                double radius = mob.getBbWidth() * 0.6;
                level.sendParticles(ParticleTypes.CRIT, mob.getX() + Math.cos(angle) * radius,
                        mob.getEyeY() + 0.45, mob.getZ() + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
            }
        }
    }

    @SubscribeEvent
    public static void changeTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (target == null || !(event.getEntity() instanceof Mob mob) || mob.level().isClientSide) {
            return;
        }
        if (stunned(mob) || hidden(mob, target)) {
            event.setCanceled(true);
        }
    }
}
