package warstuff.coop;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import warstuff.WarStuff;

/** Команда управления радиоканалом отряда и фильтром входящих сигналов: {@code /wssquad}. */
@EventBusSubscriber(modid = WarStuff.MOD_ID)
public final class SquadRadioCommand {
    private SquadRadioCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("wssquad")
                .then(Commands.literal("join")
                        .then(Commands.argument("channel", IntegerArgumentType.integer(1, SquadRadioState.MAX_CHANNEL))
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    int ch = IntegerArgumentType.getInteger(ctx, "channel");
                                    SquadRadioState.get(sp.serverLevel()).joinChannel(sp.serverLevel(), sp, ch);
                                    return 1;
                                })))
                .then(Commands.literal("leave")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            SquadRadioState.get(sp.serverLevel()).leaveChannel(sp.serverLevel(), sp);
                            return 1;
                        }))
                .then(Commands.literal("sos")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            return SquadRadioState.get(sp.serverLevel()).sendDistressSos(sp.serverLevel(), sp) ? 1 : 0;
                        }))
                .then(Commands.literal("receive")
                        .then(Commands.literal("on").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            SquadRadioState.get(sp.serverLevel()).setAcceptSignals(sp.serverLevel(), sp, true);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            SquadRadioState.get(sp.serverLevel()).setAcceptSignals(sp.serverLevel(), sp, false);
                            return 1;
                        })))
                .then(Commands.literal("mute")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    SquadRadioState.get(sp.serverLevel()).setMuted(
                                            sp.serverLevel(), sp, target.getUUID(), target.getGameProfile().getName(), true);
                                    return 1;
                                })))
                .then(Commands.literal("unmute")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    SquadRadioState.get(sp.serverLevel()).setMuted(
                                            sp.serverLevel(), sp, target.getUUID(), target.getGameProfile().getName(), false);
                                    return 1;
                                })))
                .then(Commands.literal("accept")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            return SquadRadioState.get(sp.serverLevel()).respondOffer(sp.serverLevel(), sp, null, true) ? 1 : 0;
                        }))
                .then(Commands.literal("decline")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            return SquadRadioState.get(sp.serverLevel()).respondOffer(sp.serverLevel(), sp, null, false) ? 1 : 0;
                        }))
        );
    }
}
