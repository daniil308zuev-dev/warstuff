package warstuff.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import warstuff.WarStuff;

/**
 * Свои звуки мода (файлы в {@code assets/warstuff/sounds/*.ogg}, имена в {@code sounds.json}).
 */
public final class WSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, WarStuff.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> MOLOTOV_THROW = register("molotov.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOLOTOV_BREAK = register("molotov.break");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOLOTOV_IGNITE = register("molotov.ignite");

    /** Свои взрывы: граната (резкий с осколками), динамит (глубокий фугас), бомба (округлый). */
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_GRENADE = register("explosion.grenade");
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_DYNAMITE = register("explosion.dynamite");
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_BOMB = register("explosion.bomb");

    /** Шипение выпуска дыма у дымовой гранаты. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SMOKE_HISS = register("smoke.hiss");

    /** Разворот палатки: ткань, стойки, удар по земле. */
    public static final DeferredHolder<SoundEvent, SoundEvent> TENT_DEPLOY = register("tent.deploy");
    /** Разворот бункера: тяжёлый удар, укладка блоков, скрип. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BUNKER_DEPLOY = register("bunker.deploy");
    /** Бросок флешбанга: металлический звон чеки и свист. */
    public static final DeferredHolder<SoundEvent, SoundEvent> FLASHBANG_THROW = register("flashbang.throw");
    /** Подрыв флешбанга: резкий хлопок и звон в ушах. */
    public static final DeferredHolder<SoundEvent, SoundEvent> FLASHBANG_BANG = register("flashbang.bang");
    /** Сворачивание лагеря: ткань, щелчок пряжек, укладка. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CAMP_FOLD = register("camp.fold");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLARE_GUN_SHOT = register("flaregun.shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRENADE_THROW = register("grenade.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLARE_BURST = register("flare.burst");
    /** Пролёт военно-транспортного самолёта над точкой сброса (3.1). */
    public static final DeferredHolder<SoundEvent, SoundEvent> PLANE_FLYBY = register("airdrop.plane");
    public static final DeferredHolder<SoundEvent, SoundEvent> RADIO_STATIC = register("radio.static");
    public static final DeferredHolder<SoundEvent, SoundEvent> RADIO_PING = register("radio.ping");
    public static final DeferredHolder<SoundEvent, SoundEvent> BINOCULARS_ZOOM = register("binoculars.zoom");

    public static final DeferredHolder<SoundEvent, SoundEvent> NVG_ON = register("nvg.on");
    public static final DeferredHolder<SoundEvent, SoundEvent> NVG_OFF = register("nvg.off");

    public static final DeferredHolder<SoundEvent, SoundEvent> PENCIL = register("map.pencil");

    /** Работающий дизель-генератор: ровный гул, звучит по кругу. */
    public static final DeferredHolder<SoundEvent, SoundEvent> GENERATOR_LOOP = register("generator.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALARM_SIREN = register("alarm.siren");
    /** Фон комплекса: стойки, лампы, скрип металла в обесточенных отсеках. */
    public static final DeferredHolder<SoundEvent, SoundEvent> COMPLEX_SERVER = register("complex.server");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMPLEX_LAMP = register("complex.lamp");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMPLEX_CREAK = register("complex.creak");

    private WSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(WarStuff.MOD_ID, name)));
    }
}
