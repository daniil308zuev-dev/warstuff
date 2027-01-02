package warstuff.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import warstuff.WarStuff;

/** Облетает постройки первой цепочки на сиде 350 и сохраняет кадры в screenshots. Только для разработки. */
@EventBusSubscriber(modid = WarStuff.MOD_ID, value = Dist.CLIENT)
public final class VisualTour {
    private record Shot(String name, int delay, Runnable setup) {}

    private static final List<Shot> shots = new ArrayList<>();
    private static int index = -1;
    private static int timer;

    private static void run(String command) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), command));
    }

    /** Камера на расстоянии dx, dz от точки и на up выше земли под ней, взгляд на look выше земли в самой точке. */
    private static void look(int x, int z, double dx, double dz, double up, double look) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> {
            ServerLevel level = server.overworld();
            level.getChunk(x >> 4, z >> 4);
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    String.format(java.util.Locale.ROOT, "tp @a %.1f %.1f %.1f facing %d %.1f %d",
                            x + dx, y + up, z + dz, x, y + look, z));
        });
    }

    private static void around(String name, int x, int z, double far, double up) {
        shots.add(new Shot(name + "_1", 160, () -> look(x, z, far, far, up, 1)));
        shots.add(new Shot(name + "_2", 60, () -> look(x, z, -far, far * 0.6, up * 0.6, 1)));
        shots.add(new Shot(name + "_3", 60, () -> look(x, z, -far * 0.7, -far, up * 0.8, 1)));
        shots.add(new Shot(name + "_top", 60, () -> look(x, z, 1, 1, far * 2, 0)));
    }

    /** Нажимает первую доступную кнопку экрана, в том числе внутри списка. */
    private static boolean press(net.minecraft.client.gui.components.events.ContainerEventHandler box) {
        for (var child : box.children()) {
            if (child instanceof net.minecraft.client.gui.components.Button b && b.active) {
                b.onPress();
                return true;
            }
            if (child instanceof net.minecraft.client.gui.components.events.ContainerEventHandler inner && press(inner)) return true;
        }
        return false;
    }

    private static void plan() {
        shots.add(new Shot(null, 60, () -> {
            run("gamerule doDaylightCycle false");
            run("gamerule doWeatherCycle false");
            run("gamerule doMobSpawning false");
            run("weather clear");
            run("time set 4000");
            run("gamemode spectator @a");
        }));
        around("heli", -33, 360, 12, 9);
        around("base", -264, 200, 22, 16);
        around("checkpoint", 63, -61, 13, 9);
        around("tower", -160, 205, 16, 12);
        // Стенд с блоками висит над базой: стены из разных блоков и ряд мелких предметов.
        shots.add(new Shot("blocks", 120, () -> {
            String[] walls = {"fcamo", "dcamo", "scamo", "wreinforcediron", "wreinforcedstone", "wcarbonwallinggreen", "rusty_plating"};
            for (int i = 0; i < walls.length; i++) {
                run("fill " + (-280 + i * 6) + " 150 200 " + (-275 + i * 6) + " 155 200 warstuff:" + walls[i]);
            }
            run("tp @a -259 153 222 facing -259 153 200");
        }));
        shots.add(new Shot("camo_close", 40, () -> run("tp @a -274 153 209 facing -274 153 200")));
        shots.add(new Shot("cases", 60, () -> {
            run("fill -280 149 180 -262 149 186 minecraft:smooth_stone");
            String[] styles = {"medical", "rescue", "command", "camp", "cargo", "signals", "barracks", "armory", "storage"};
            for (int i = 0; i < styles.length; i++) {
                run("setblock " + (-280 + 2 * i) + " 150 183 warstuff:wsupplycrate[facing=south,style=" + styles[i] + "]");
            }
            run("tp @a -271.5 152 191 facing -271.5 150 183");
        }));
        shots.add(new Shot("medical", 30, () -> run("tp @a -278.2 151.2 185.4 facing -279.5 150.4 183.5")));
        shots.add(new Shot("medical_far", 30, () -> run("tp @a -276 153 195 facing -279.5 150.4 183.5")));
        shots.add(new Shot("lamps", 60, () -> {
            run("fill -280 149 160 -268 155 168 minecraft:polished_deepslate hollow");
            run("fill -279 150 167 -269 154 168 minecraft:air");
            for (int i = 0; i < 3; i++) {
                run("setblock " + (-278 + i * 4) + " 152 161 warstuff:complex_lamp[facing=south,lit="
                        + (i > 0) + ",alarm=" + (i == 2) + ",section=1]");
            }
            run("setblock -276 150 161 warstuff:complex_generator[facing=south,stage=3]");
            run("tp @a -273.5 151 172 facing -273.5 151 161");
        }));
        shots.add(new Shot("icons", 60, () -> {
            run("gamemode creative @a");
            String[] items = {"camo_net_small", "camo_net_medium", "camo_net_large", "wgrenade", "wgrenadem67",
                    "wgrenadem67gold", "wflashbang", "wsmokegrenade", "field_manual"};
            for (int i = 0; i < items.length; i++) run("item replace entity @a hotbar." + i + " with warstuff:" + items[i]);
            String[] more = {"wknife", "wknife2", "wknife3", "fcamonet", "dcamonet", "scamonet", "fcamo", "dcamo", "scamo"};
            for (int i = 0; i < more.length; i++) run("item replace entity @a inventory." + i + " with warstuff:" + more[i]);
        }));
        shots.add(new Shot("inventory", 20, () -> {
            var mc = Minecraft.getInstance();
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            run("gamemode survival @a");
        }));
        shots.add(new Shot("manual", 20, ManualScreen::open));
        shots.add(new Shot("manual_2", 20, () -> {
            if (Minecraft.getInstance().screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen book) book.setPage(4);
        }));
        shots.add(new Shot("config", 20, () -> Minecraft.getInstance().setScreen(new ConfigurationScreen(
                ModList.get().getModContainerById(WarStuff.MOD_ID).orElseThrow(), null))));
        shots.add(new Shot("config_2", 20, () -> {
            press(Minecraft.getInstance().screen);
        }));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!Boolean.getBoolean("warstuff.visual") || mc.player == null || mc.getSingleplayerServer() == null) return;
        if (index < 0) {
            plan();
            index = 0;
            shots.getFirst().setup().run();
            timer = shots.getFirst().delay();
            return;
        }
        if (--timer > 0) return;
        Shot done = shots.get(index);
        if (done.name() != null) {
            mc.options.hideGui = false;
            Screenshot.grab(mc.gameDirectory, done.name() + ".png", mc.getMainRenderTarget(), text -> {});
            if (done.name().startsWith("heli")) {
                for (BlockPos p : BlockPos.betweenClosed(-48, 80, 345, -18, 130, 375)) {
                    if (mc.level.getBlockState(p).is(warstuff.registry.WBlocks.HELICOPTER_ENGINE.get())) {
                        System.out.println("VISUAL engine " + p + " entity=" + mc.level.getBlockEntity(p)
                                + " particles=" + mc.particleEngine.countParticles());
                    }
                }
            }
            System.out.println("VISUAL " + done.name() + " " + BlockPos.containing(mc.player.position()));
        }
        if (++index >= shots.size()) {
            index = 0;
            System.out.println("VISUAL done");
            mc.stop();
            return;
        }
        shots.get(index).setup().run();
        timer = shots.get(index).delay();
    }
}
