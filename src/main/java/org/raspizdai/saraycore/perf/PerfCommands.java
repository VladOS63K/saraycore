package org.raspizdai.saraycore.perf;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import java.nio.file.Path;
import java.util.Locale;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.net.SarayCorePackets;

/**
 * {@code /saraycore <client|server> profiler start|stop|status}.
 *
 * <p>The two sides are addressed separately: {@code server} drives the
 * server-side session that writes the tick/entity/sampling report, {@code
 * client} asks the connected client(s) to record frames, client ticks and
 * render-thread samples. {@code client} is resolved on the server and
 * forwarded with the {@code perf_toggle} payload, so one side can start the
 * other.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID)
public final class PerfCommands {
    private PerfCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(buildTree());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildTree() {
        LiteralArgumentBuilder<CommandSourceStack> serverProfiler = literal("profiler")
                .then(literal("start")
                        .executes(ctx -> startServer(ctx.getSource(), ServerPerf.DEFAULT_SECONDS))
                        .then(argument("seconds", IntegerArgumentType.integer(1, ServerPerf.MAX_SECONDS))
                                .executes(ctx -> startServer(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "seconds")))))
                .then(literal("stop").executes(ctx -> stopServer(ctx.getSource())))
                .then(literal("status").executes(ctx -> statusServer(ctx.getSource())));

        LiteralArgumentBuilder<CommandSourceStack> clientProfiler = literal("profiler")
                .then(literal("start")
                        .executes(ctx -> startClient(ctx.getSource(), ServerPerf.DEFAULT_SECONDS))
                        .then(argument("seconds", IntegerArgumentType.integer(1, ServerPerf.MAX_SECONDS))
                                .executes(ctx -> startClient(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "seconds")))))
                .then(literal("stop").executes(ctx -> stopClient(ctx.getSource())));

        return literal("saraycore")
                .then(literal("server")
                        .requires(source -> source.hasPermission(2))
                        .then(serverProfiler))
                .then(literal("client").then(clientProfiler));
    }

    // ---- server side -------------------------------------------------------

    private static int startServer(CommandSourceStack source, int seconds) {
        MinecraftServer server = source.getServer();
        ServerPerf session = ServerPerf.start(server, seconds, source.getPlayer());
        if (session == null) {
            source.sendFailure(Component.translatable("command.saraycore.profiler.already_running"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.started",
                session.limitSeconds()), false);
        return 1;
    }

    private static int stopServer(CommandSourceStack source) {
        if (!ServerPerf.running()) {
            source.sendFailure(Component.translatable("command.saraycore.profiler.not_running"));
            return 0;
        }
        Path out = ServerPerf.stopAndReport();
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.stopped",
                out == null ? "?" : out.toAbsolutePath().toString()), false);
        return 1;
    }

    private static int statusServer(CommandSourceStack source) {
        ServerPerf session = ServerPerf.current();
        if (session == null) {
            source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.not_running"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.status",
                String.format(Locale.ROOT, "%.1f", session.elapsedSeconds()),
                session.limitSeconds()), false);
        return 1;
    }

    // ---- client side -------------------------------------------------------

    private static int startClient(CommandSourceStack source, int seconds) {
        MinecraftServer server = source.getServer();
        ServerPlayer target = source.getPlayer();
        int sent = SarayCorePackets.sendPerfToggle(server, target, true, seconds);
        if (sent == 0) {
            source.sendFailure(Component.translatable("command.saraycore.profiler.no_client_saraycore"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.client_started",
                seconds), false);
        return 1;
    }

    private static int stopClient(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        ServerPlayer target = source.getPlayer();
        int sent = SarayCorePackets.sendPerfToggle(server, target, false, 0);
        if (sent == 0) {
            source.sendFailure(Component.translatable("command.saraycore.profiler.no_client_saraycore"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.client_stopped"), false);
        return 1;
    }
}
