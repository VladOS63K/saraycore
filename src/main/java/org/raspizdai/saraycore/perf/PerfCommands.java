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
 * {@code /saraycore profiler start|stop|status} — the server-side entry point
 * of the profiler.
 *
 * <p>The command only exists on servers that run SarayCore. Starting a session
 * also asks every connected client to start its own client-side recording, so
 * one command captures both halves of a lag report.</p>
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
        return literal("saraycore")
                .then(literal("profiler")
                        .requires(source -> source.hasPermission(2))
                        .then(literal("start")
                                .executes(ctx -> start(ctx.getSource(), ServerPerf.DEFAULT_SECONDS))
                                .then(argument("seconds", IntegerArgumentType.integer(1, ServerPerf.MAX_SECONDS))
                                        .executes(ctx -> start(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(literal("stop").executes(ctx -> stop(ctx.getSource())))
                        .then(literal("status").executes(ctx -> status(ctx.getSource()))));
    }

    private static int start(CommandSourceStack source, int seconds) {
        MinecraftServer server = source.getServer();
        ServerPlayer player = source.getPlayer();
        ServerPerf session = ServerPerf.start(server, seconds, player);
        if (session == null) {
            source.sendFailure(Component.translatable("command.saraycore.profiler.already_running"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.started",
                session.limitSeconds()), false);
        // The client half records FPS/frame times and its own render-thread
        // samples. It cannot start itself while the server owns the
        // /saraycore command, so the server tells it to.
        SarayCorePackets.sendPerfToggle(server, true, session.limitSeconds());
        return 1;
    }

    private static int stop(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        if (!ServerPerf.running()) {
            source.sendFailure(Component.translatable("command.saraycore.profiler.not_running"));
            return 0;
        }
        Path out = ServerPerf.stopAndReport();
        SarayCorePackets.sendPerfToggle(server, false, 0);
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.stopped",
                out == null ? "?" : out.toAbsolutePath().toString()), false);
        return 1;
    }

    private static int status(CommandSourceStack source) {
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
}
