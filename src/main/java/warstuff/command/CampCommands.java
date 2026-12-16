package warstuff.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import warstuff.WarStuff;
import warstuff.worldgen.BunkerLocator;

/**
 * Креативная команда поиска ближайшего бункера (2.7): {@code /warstuffbunker} и алиас
 * {@code /wsbunker}.
 *
 * <ul>
 *   <li>{@code /warstuffbunker [find] [радиус]} - найти ближайший бункер и показать координаты,
 *       расстояние, направление и цвет камуфляжа; радиус в чанках (по умолчанию 12, максимум 48);</li>
 *   <li>{@code /warstuffbunker tp [радиус]} - найти и сразу перенестись к бункеру.</li>
 * </ul>
 *
 * <p>Для игрока команда доступна только в креативном режиме (и требует прав команды: в
 * одиночной игре - включённых читов). Без читов в креативе можно пользоваться предметом
 * «Детектор бункеров» из вкладки WarStuff.</p>
 */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class CampCommands {
    private static final String[] NAMES = {"warstuffbunker", "wsbunker"};

    private CampCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        for (String name : NAMES) {
            dispatcher.register(Commands.literal(name)
                    .requires(source -> source.hasPermission(2))
                    .executes(ctx -> locate(ctx.getSource(), BunkerLocator.DEFAULT_RADIUS_CHUNKS, false))
                    .then(Commands.literal("find")
                            .executes(ctx -> locate(ctx.getSource(), BunkerLocator.DEFAULT_RADIUS_CHUNKS, false))
                            .then(Commands.argument("radius", IntegerArgumentType.integer(1, BunkerLocator.MAX_RADIUS_CHUNKS))
                                    .executes(ctx -> locate(ctx.getSource(),
                                            IntegerArgumentType.getInteger(ctx, "radius"), false))))
                    .then(Commands.literal("tp")
                            .executes(ctx -> locate(ctx.getSource(), BunkerLocator.DEFAULT_RADIUS_CHUNKS, true))
                            .then(Commands.argument("radius", IntegerArgumentType.integer(1, BunkerLocator.MAX_RADIUS_CHUNKS))
                                    .executes(ctx -> locate(ctx.getSource(),
                                            IntegerArgumentType.getInteger(ctx, "radius"), true)))));
        }
    }

    private static int locate(CommandSourceStack source, int radiusChunks, boolean teleport) {
        if (source.getEntity() instanceof Player player && !player.isCreative()) {
            source.sendFailure(Component.translatable("command.warstuff.bunker.only_creative"));
            return 0;
        }
        if (teleport && !(source.getEntity() instanceof ServerPlayer)) {
            source.sendFailure(Component.translatable("command.warstuff.bunker.only_player"));
            return 0;
        }

        ServerLevel level = source.getLevel();
        BlockPos center = BlockPos.containing(source.getPosition());
        BunkerLocator.Search search = BunkerLocator.findNearest(level, center, radiusChunks);
        if (search.found() == null) {
            source.sendFailure(Component.translatable("command.warstuff.bunker.not_found",
                    radiusChunks * 16, search.scannedChunks()));
            return 0;
        }

        BunkerLocator.Result result = search.found();
        BlockPos origin = result.origin();
        if (teleport) {
            ServerPlayer player = (ServerPlayer) source.getEntity();
            player.teleportTo(level, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5,
                    player.getYRot(), player.getXRot());
            source.sendSuccess(() -> Component.translatable("command.warstuff.bunker.tp",
                    origin.getX() + ", " + origin.getY() + ", " + origin.getZ()), true);
        } else {
            source.sendSuccess(() -> BunkerLocator.describe(result, center), false);
        }
        return 1;
    }
}
