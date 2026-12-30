package org.raspizdai.saraycore.perf.client;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import java.nio.file.Path;
import java.util.Locale;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.net.SarayCorePackets;

/**
 * Client-local {@code /saraycore client|server profiler ...}.
 *
 * <p>Registered when the server could not be confirmed to run SarayCore. If it
 * turns out the server does run it after all (the payload channel is
 * negotiated), every branch forwards the command to the server instead, so a
 * wrong guess here can never hide the server-side profiler.</p>
 *
 * <p>When the server really has no SarayCore, {@code client} drives the
 * client-side profiler locally and {@code server} has nothing to do.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT)
public final class ClientPerfCommands {
    private ClientPerfCommands() {
    }

    @SubscribeEvent
    static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        // The dispatcher handed to this event is empty — NeoForge merges the
        // client commands into the server's tree afterwards — so the server's
        // own commands cannot be inspected here. The negotiated payload channel
        // is the only reliable signal, and even that is only trusted for the
        // registration decision: execution re-checks and forwards.
        boolean serverHasUs = serverRunsSarayCore();
        SarayCore.LOGGER.info("SarayCore profiler: server negotiated our channel = {}", serverHasUs);
        if (serverHasUs) {
            return;
        }

        event.getDispatcher().register(literal("saraycore")
                .then(literal("client")
                        .then(literal("profiler")
                                .then(literal("start")
                                        .executes(ctx -> start(ctx.getSource(), ClientPerf.DEFAULT_SECONDS))
                                        .then(argument("seconds",
                                                IntegerArgumentType.integer(1, ClientPerf.MAX_SECONDS))
                                                .executes(ctx -> start(ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "seconds")))))
                                .then(literal("stop").executes(ctx -> stop(ctx.getSource())))
                                .then(literal("status").executes(ctx -> status(ctx.getSource())))))
                .then(literal("server")
                        .then(literal("profiler")
                                .executes(ctx -> serverCommand(ctx.getSource(), "saraycore server profiler status"))
                                .then(literal("start")
                                        .executes(ctx -> serverCommand(ctx.getSource(),
                                                "saraycore server profiler start"))
                                        .then(argument("seconds",
                                                IntegerArgumentType.integer(1, ClientPerf.MAX_SECONDS))
                                                .executes(ctx -> serverCommand(ctx.getSource(),
                                                        "saraycore server profiler start "
                                                                + IntegerArgumentType.getInteger(ctx, "seconds")))))
                                .then(literal("stop").executes(ctx -> serverCommand(ctx.getSource(),
                                        "saraycore server profiler stop")))
                                .then(literal("status").executes(ctx -> serverCommand(ctx.getSource(),
                                        "saraycore server profiler status"))))));
    }

    /** True when the server we are connected to negotiated SarayCore's channel. */
    private static boolean serverRunsSarayCore() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return false;
        }
        return NetworkRegistry.hasChannel(mc.getConnection(), SarayCorePackets.PerfToggle.TYPE.id());
    }

    /** Hands a server-branch command back to the server it actually belongs to. */
    private static boolean forward(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return false;
        }
        mc.player.connection.sendCommand(command);
        return true;
    }

    // ---- client-local profiler ---------------------------------------------

    private static int start(CommandSourceStack source, int seconds) {
        ClientPerf session = ClientPerf.start(seconds);
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.client_started_local",
                session.limitSeconds()), false);
        return 1;
    }

    private static int stop(CommandSourceStack source) {
        if (!ClientPerf.running()) {
            source.sendFailure(Component.translatable("command.saraycore.profiler.not_running"));
            return 0;
        }
        Path out = ClientPerf.stopAndReport();
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.stopped",
                out == null ? "?" : out.toAbsolutePath().toString()), false);
        return 1;
    }

    private static int status(CommandSourceStack source) {
        ClientPerf session = ClientPerf.current();
        if (session == null) {
            source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.not_running"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.status",
                String.format(Locale.ROOT, "%.1f", session.elapsedSeconds()),
                session.limitSeconds()), false);
        return 1;
    }

    // ---- server branch ------------------------------------------------------

    private static int serverCommand(CommandSourceStack source, String command) {
        if (serverRunsSarayCore() && forward(command)) {
            return 1;
        }
        source.sendFailure(Component.translatable("command.saraycore.profiler.server_unavailable"));
        return 0;
    }
}
