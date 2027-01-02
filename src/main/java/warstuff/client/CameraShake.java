package warstuff.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import warstuff.WConfig;
import warstuff.WarStuff;

/** Тряска камеры от взрывов. Прицел и управление не сдвигаются, меняется только вид. */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class CameraShake {
    private static final float DECAY = 0.86F;
    private static final float MAX_ANGLE = 5.0F;

    private static float previous;
    private static float trauma;

    private CameraShake() {
    }

    public static void add(float strength) {
        trauma = Math.min(1, trauma + Math.max(0, strength));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) {
            previous = trauma = 0;
        } else if (!mc.isPaused()) {
            previous = trauma;
            trauma = trauma < 0.01F ? 0 : trauma * DECAY;
        }
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles event) {
        float power = Mth.lerp((float) event.getPartialTick(), previous, trauma) * WConfig.cameraShake();
        if (power <= 0.005F) {
            return;
        }
        // Три несовпадающие частоты не дают заметного повторения.
        double time = Minecraft.getInstance().level.getGameTime() % 24000 + event.getPartialTick();
        float angle = power * MAX_ANGLE;
        event.setPitch(event.getPitch() + angle * (float) (Math.sin(time * 2.9) * 0.7 + Math.sin(time * 5.3) * 0.3));
        event.setYaw(event.getYaw() + angle * 0.6F * (float) Math.sin(time * 3.7 + 1.3));
        event.setRoll(event.getRoll() + angle * 0.8F * (float) Math.sin(time * 2.3 + 2.1));
    }
}
