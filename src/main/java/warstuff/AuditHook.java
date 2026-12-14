package warstuff;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import warstuff.entity.EntityGrenade;
import warstuff.registry.WBlocks;

/**
 * Приёмочная сверка мода против 1.7.10.
 *
 * <p>Включается только с {@code -Dwarstuff.audit=true} (Gradle: {@code ./gradlew runServer -PwarstuffAudit})
 * и сама останавливает сервер. Проверяет:</p>
 * <ul>
 *   <li>все id блоков и предметов совпадают с {@code .legacy/registry.csv};</li>
 *   <li>число загруженных рецептов мода равно 90;</li>
 *   <li>палатка по клику разворачивает структуру из камуфляжных блоков;</li>
 *   <li>углеродный светильник переключается в парный блок;</li>
 *   <li>граната с фитилём 50 тиков взрывается и оставляет воронку.</li>
 * </ul>
 *
 * <p>Всё это проверяется в живом сервере, без игрока и без ручных команд.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class AuditHook {
    private static final int SMOKE_TICKS = 80;
    private static final int TEST_Y = 150;

    private static ServerLevel level;
    private static BlockPos craterPos;
    private static int ticks;
    private static boolean awaitingExplosion;

    private AuditHook() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!Boolean.getBoolean("warstuff.audit")) {
            return;
        }

        MinecraftServer server = event.getServer();
        level = server.overworld();

        BuiltInRegistries.BLOCK.keySet().stream()
                .filter(id -> id.getNamespace().equals(WarStuff.MOD_ID))
                .map(ResourceLocation::getPath)
                .sorted()
                .forEach(path -> System.out.println("WARSTUFF-AUDIT block " + path));

        BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> id.getNamespace().equals(WarStuff.MOD_ID))
                .map(ResourceLocation::getPath)
                .sorted()
                .forEach(path -> System.out.println("WARSTUFF-AUDIT item " + path));

        long recipes = server.getRecipeManager().getRecipeIds()
                .filter(id -> id.getNamespace().equals(WarStuff.MOD_ID))
                .count();
        System.out.println("WARSTUFF-AUDIT recipes " + recipes);

        checkTent();
        checkLight();
        prepareExplosion();
    }

    private static BlockPos nearSpawn(int dx, int dz) {
        BlockPos spawn = level.getSharedSpawnPos();
        return new BlockPos(spawn.getX() + dx, TEST_Y, spawn.getZ() + dz);
    }

    private static FakePlayer fakePlayer() {
        return FakePlayerFactory.getMinecraft(level);
    }

    private static void rightClick(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        state.useWithoutItem(level, fakePlayer(),
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** Палатка: 1.7.10 ставила 143 блока, из них 102 камуфляжных. */
    private static void checkTent() {
        BlockPos pos = nearSpawn(8, 8);
        level.setBlock(pos, WBlocks.WFSMALLTENT.get().defaultBlockState(), Block.UPDATE_ALL);
        rightClick(pos);

        Block camo = WBlocks.FCAMO.get();
        int count = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -5; dz <= 3; dz++) {
                    if (level.getBlockState(pos.offset(dx, dy, dz)).is(camo)) {
                        count++;
                    }
                }
            }
        }

        System.out.println("WARSTUFF-AUDIT smoke tent_camo " + count);
    }

    /** Светильник: клик по включённому ставит выключенный. */
    private static void checkLight() {
        BlockPos pos = nearSpawn(16, 8);
        level.setBlock(pos, WBlocks.WCARBONLIGHTON.get().defaultBlockState(), Block.UPDATE_ALL);
        rightClick(pos);
        boolean toggled = level.getBlockState(pos).is(WBlocks.WCARBONLIGHTOFF.get());
        System.out.println("WARSTUFF-AUDIT smoke light_toggle " + toggled);
    }

    /** Граната: каменная площадка, бросок вниз, ожидание фитиля, проверка воронки. */
    private static void prepareExplosion() {
        BlockPos start = nearSpawn(-14, -14);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(start.offset(dx, 0, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        craterPos = start;
        EntityGrenade grenade = new EntityGrenade(level, fakePlayer(), 3.5F);
        grenade.setPos(start.getX() + 0.5, start.getY() + 2.0, start.getZ() + 0.5);
        grenade.setDeltaMovement(0.0, 0.0, 0.0);
        level.addFreshEntity(grenade);
        awaitingExplosion = true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!awaitingExplosion) {
            return;
        }

        if (++ticks < SMOKE_TICKS) {
            return;
        }

        awaitingExplosion = false;

        boolean grenadeGone = level.getEntitiesOfClass(EntityGrenade.class, new AABB(craterPos).inflate(8)).isEmpty();
        boolean cratered = !level.getBlockState(craterPos).is(Blocks.STONE);

        System.out.println("WARSTUFF-AUDIT smoke grenade_gone " + grenadeGone);
        System.out.println("WARSTUFF-AUDIT smoke crater " + cratered);
        System.out.println("WARSTUFF-AUDIT done");
        event.getServer().halt(false);
    }
}
