package warstuff.armor;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import warstuff.WarStuff;

/**
 * События бонусов комплектов брони (2.10): тик игрока для скорости и защиты от огня/мороза,
 * а также проверка видимости для маскировки лесного комплекта.
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class ArmorSetEvents {
    private ArmorSetEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity().level() instanceof ServerLevel) {
            WArmorSets.apply(event.getEntity());
        }
    }

    /**
     * Множитель видимости для мобов: лесной комплект уменьшает радиус обнаружения до 60%.
     * Игроков и существ без моба-наблюдателя не трогаем, чтобы не влиять на PvP и прочие
     * проверки видимости.
     */
    @SubscribeEvent
    public static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!(event.getLookingEntity() instanceof Mob)) {
            return;
        }
        if (WArmorSets.hidesFromMobs(player)) {
            event.modifyVisibility(WArmorSets.FOREST_VISIBILITY);
        }
    }
}
