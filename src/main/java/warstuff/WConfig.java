package warstuff;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Настройки мода. Правила мира лежат в серверном файле ({@code warstuff-server.toml}) и
 * действуют для всех игроков, тряска камеры - личная ({@code warstuff-client.toml}).
 * Обе страницы открываются из списка модов кнопкой «Настройки».
 */
public final class WConfig {
    public static final int DEFAULT_SPACING = 34;
    /** Меньше нельзя: соседние площадки начали бы перекрываться. */
    public static final int MIN_SPACING = 20;

    private static final ModConfigSpec SERVER;
    private static final ModConfigSpec CLIENT;

    private static final ModConfigSpec.BooleanValue GRENADE_BLOCK_DAMAGE;
    private static final ModConfigSpec.BooleanValue MINE_BLOCK_DAMAGE;
    private static final ModConfigSpec.IntValue SITE_SPACING;
    private static final ModConfigSpec.BooleanValue STARTER_CHAIN;
    private static final ModConfigSpec.IntValue FUEL_MINUTES;
    private static final ModConfigSpec.BooleanValue COMPLEX_ENEMIES;
    private static final ModConfigSpec.IntValue ALARM_SECONDS;
    private static final ModConfigSpec.BooleanValue GIVE_MANUAL;
    private static final ModConfigSpec.DoubleValue CAMERA_SHAKE;

    static {
        var server = new ModConfigSpec.Builder();
        server.push("explosions");
        GRENADE_BLOCK_DAMAGE = server.comment("Grenades, dynamite and bombs destroy blocks.")
                .translation("warstuff.configuration.grenade_block_damage")
                .define("grenade_block_damage", true);
        MINE_BLOCK_DAMAGE = server.comment("Mines destroy blocks.")
                .translation("warstuff.configuration.mine_block_damage")
                .define("mine_block_damage", true);
        server.pop().push("sites");
        SITE_SPACING = server.comment("Distance between neighbouring sites in chunks. Smaller means more sites.",
                        "Only affects chunks that have not been generated yet.")
                .translation("warstuff.configuration.site_spacing")
                .worldRestart()
                .defineInRange("site_spacing", DEFAULT_SPACING, MIN_SPACING, 200);
        STARTER_CHAIN = server.comment("Place a full keycard chain near the world spawn.",
                        "Only affects chunks that have not been generated yet.")
                .translation("warstuff.configuration.starter_chain")
                .worldRestart()
                .define("starter_chain", true);
        server.pop().push("complex");
        FUEL_MINUTES = server.comment("How many minutes one fuel canister runs the generator. 0 means it never runs out.")
                .translation("warstuff.configuration.fuel_minutes")
                .defineInRange("fuel_minutes", 12, 0, 240);
        COMPLEX_ENEMIES = server.comment("Generator noise and the safe alarm bring hostile mobs into the complex.")
                .translation("warstuff.configuration.complex_enemies")
                .define("complex_enemies", true);
        ALARM_SECONDS = server.comment("How many seconds the alarm lasts after a wrong safe code. 0 turns the alarm off.")
                .translation("warstuff.configuration.alarm_seconds")
                .defineInRange("alarm_seconds", 40, 0, 300);
        server.pop();
        GIVE_MANUAL = server.comment("Give every new player the field manual once.")
                .translation("warstuff.configuration.give_manual")
                .define("give_manual", true);
        SERVER = server.build();

        var client = new ModConfigSpec.Builder();
        CAMERA_SHAKE = client.comment("Camera shake from explosions. 0 turns it off.")
                .translation("warstuff.configuration.camera_shake")
                .defineInRange("camera_shake", 1.0, 0.0, 2.0);
        CLIENT = client.build();
    }

    private WConfig() {
    }

    static void register(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SERVER);
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT);
    }

    // До загрузки файла (раннее обращение при старте) действует значение по умолчанию.
    private static <T> T read(ModConfigSpec spec, ModConfigSpec.ConfigValue<T> value) {
        return spec.isLoaded() ? value.get() : value.getDefault();
    }

    public static boolean grenadeBlockDamage() {
        return read(SERVER, GRENADE_BLOCK_DAMAGE);
    }

    public static boolean mineBlockDamage() {
        return read(SERVER, MINE_BLOCK_DAMAGE);
    }

    public static int siteSpacing() {
        return read(SERVER, SITE_SPACING);
    }

    public static boolean starterChain() {
        return read(SERVER, STARTER_CHAIN);
    }

    /** Работа генератора на одной канистре в тиках; 0 - топливо не расходуется. */
    public static int fuelTicks() {
        return read(SERVER, FUEL_MINUTES) * 60 * 20;
    }

    public static boolean giveManual() {
        return read(SERVER, GIVE_MANUAL);
    }

    public static boolean complexEnemies() {
        return read(SERVER, COMPLEX_ENEMIES);
    }

    public static int alarmTicks() {
        return read(SERVER, ALARM_SECONDS) * 20;
    }

    public static float cameraShake() {
        return read(CLIENT, CAMERA_SHAKE).floatValue();
    }

    /** Включает и выключает разрушение блоков в самопроверке, не записывая файл. */
    static void setBlockDamageForAudit(boolean value) {
        GRENADE_BLOCK_DAMAGE.set(value);
        MINE_BLOCK_DAMAGE.set(value);
    }
}
