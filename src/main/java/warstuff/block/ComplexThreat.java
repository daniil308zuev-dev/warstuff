package warstuff.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import warstuff.WConfig;
import warstuff.registry.WItems;

/**
 * Кто приходит на шум генератора и на тревогу. Своих врагов у мода нет, поэтому это зомби и
 * скелеты в форме гарнизона. Появляются внутри комплекса, вне поля зрения игроков и только
 * там, откуда до игрока есть дорога.
 */
public final class ComplexThreat {
    public static final String TAG = "warstuff_garrison";
    private static final int CLOSEST = 8;
    private static final int CAP = 6;
    private static final int ALARM_CAP = 10;

    private ComplexThreat() {
    }

    private static boolean allowed(ServerLevel level) {
        return WConfig.complexEnemies() && level.getDifficulty() != Difficulty.PEACEFUL
                && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
    }

    static List<Player> players(ServerLevel level, AABB area) {
        return level.getEntitiesOfClass(Player.class, area.inflate(6),
                player -> player.isAlive() && !player.isSpectator());
    }

    /** Монстры без цели идут к источнику шума. */
    static void lure(ServerLevel level, AABB area, BlockPos noise, double speed) {
        for (Monster mob : level.getEntitiesOfClass(Monster.class, area.inflate(16, 12, 16),
                mob -> mob.isAlive() && mob.getTarget() == null && mob.getNavigation().isDone())) {
            if (mob.distanceToSqr(Vec3.atCenterOf(noise)) > 16) {
                mob.getNavigation().moveTo(noise.getX() + 0.5, noise.getY(), noise.getZ() + 0.5, speed);
            }
        }
    }

    /** Выпускает до count мобов и возвращает, сколько нашли себе место. */
    static int wave(ServerLevel level, AABB area, BlockPos noise, int count, boolean alarm) {
        return allowed(level) ? release(level, area, noise, count, alarm, players(level, area)) : 0;
    }

    public static int release(ServerLevel level, AABB area, BlockPos noise, int count, boolean alarm,
            List<Player> players) {
        if (players.isEmpty()) return 0;
        int present = level.getEntitiesOfClass(Mob.class, area.inflate(8),
                mob -> mob.isAlive() && mob.getTags().contains(TAG)).size();
        int left = Math.min(count, (alarm ? ALARM_CAP : CAP) - present);
        int spawned = 0;
        RandomSource random = level.random;
        for (int tries = 0; tries < 160 && spawned < left; tries++) {
            BlockPos pos = BlockPos.containing(
                    area.minX + random.nextDouble() * (area.maxX - area.minX),
                    area.minY + random.nextDouble() * (area.maxY - area.minY),
                    area.minZ + random.nextDouble() * (area.maxZ - area.minZ));
            for (int drop = 0; drop < 4 && level.getBlockState(pos.below()).isAir(); drop++) pos = pos.below();
            if (!roomy(level, pos) || inView(level, players, pos)) continue;
            Mob mob = create(level, pos, random);
            if (mob == null) continue;
            // Моб ещё не в мире и «не стоит на земле», а без этого игра не строит путь.
            mob.setOnGround(true);
            Player target = nearest(players, mob);
            Path path = mob.getNavigation().createPath(target, 1);
            if (path == null || !path.canReach()) continue;
            level.addFreshEntityWithPassengers(mob);
            level.playSound(null, pos, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.HOSTILE, 0.5F,
                    0.6F + random.nextFloat() * 0.15F);
            if (alarm) {
                mob.setTarget(target);
            } else {
                mob.getNavigation().moveTo(noise.getX() + 0.5, noise.getY(), noise.getZ() + 0.5, 1.0);
            }
            spawned++;
        }
        return spawned;
    }

    private static boolean roomy(ServerLevel level, BlockPos pos) {
        return level.isPositionEntityTicking(pos) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                && level.getFluidState(pos).isEmpty()
                && level.noCollision(new AABB(pos).deflate(0.15, 0, 0.15).expandTowards(0, 1, 0));
    }

    private static boolean inView(ServerLevel level, List<Player> players, BlockPos pos) {
        Vec3 chest = Vec3.atBottomCenterOf(pos).add(0, 1.2, 0);
        for (Player player : players) {
            if (player.distanceToSqr(Vec3.atBottomCenterOf(pos)) < CLOSEST * CLOSEST) return true;
            if (level.clip(new ClipContext(player.getEyePosition(), chest, ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }

    private static Player nearest(List<Player> players, Mob mob) {
        Player best = players.getFirst();
        for (Player player : players) {
            if (player.distanceToSqr(mob) < best.distanceToSqr(mob)) best = player;
        }
        return best;
    }

    private static Mob create(ServerLevel level, BlockPos pos, RandomSource random) {
        Mob mob = random.nextInt(5) < 3 ? EntityType.ZOMBIE.create(level) : EntityType.SKELETON.create(level);
        if (mob == null) return null;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT,
                mob instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : null);
        if (mob instanceof Zombie zombie) zombie.setBaby(false);
        mob.stopRiding();
        mob.setCanPickUpLoot(false);
        mob.addTag(TAG);
        // Форма показывает, что это бывший гарнизон. С мобов она не падает, иначе её можно фармить.
        wear(mob, EquipmentSlot.HEAD, new ItemStack(WItems.WF_HELMET.get()));
        wear(mob, EquipmentSlot.CHEST, random.nextInt(3) > 0 ? new ItemStack(WItems.WF_BODY.get()) : ItemStack.EMPTY);
        wear(mob, EquipmentSlot.LEGS, random.nextInt(3) > 0 ? new ItemStack(WItems.WF_LEGS.get()) : ItemStack.EMPTY);
        wear(mob, EquipmentSlot.FEET, random.nextInt(3) > 0 ? new ItemStack(WItems.WF_BOOTS.get()) : ItemStack.EMPTY);
        return mob;
    }

    private static void wear(Mob mob, EquipmentSlot slot, ItemStack stack) {
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, 0);
    }
}
