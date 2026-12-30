package org.raspizdai.saraycore.perf.client;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import java.nio.file.Path;
import java.util.Locale;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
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
 * Client-local fallback for {@code /saraycore client profiler start|stop|status}.
 *
 * <p>Only registered when the server does <em>not</em> run SarayCore: there the
 * client is the only side that can record anything, so this command drives the
 * client-side profiler directly and never talks to the server. When the server
 * does run SarayCore it owns the whole {@code /saraycore} tree (and forwards
 * {@code client} requests with a payload), so this class stays out of the way
 * and the {@code server} branch just explains why it cannot do anything.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT)
public final class ClientPerfCommands {
    private ClientPerfCommands() {
    }

    @SubscribeEvent
    static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        // The dispatcher handed to this event is empty — NeoForge merges client
        // commands into the server's tree afterwards — so the server's own
        // commands cannot be seen here. A negotiated SarayCore payload channel
        // is the reliable sign that the server runs the mod and owns the tree.
        if (serverRunsSarayCore()) {
            return;
        }
        LiteralArgumentBuilder<CommandSourceStack> serverUnavailable = literal("server")
                .then(literal("profiler")
                        .executes(ctx -> serverUnavailable(ctx.getSource()))
                        .then(literal("start").executes(ctx -> serverUnavailable(ctx.getSource())))
                        .then(literal("stop").executes(ctx -> serverUnavailable(ctx.getSource())))
                        .then(literal("status").executes(ctx -> serverUnavailable(ctx.getSource()))));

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
                .then(serverUnavailable));
    }

    /** True when the server we are connected to negotiated SarayCore's channel. */
    private static boolean serverRunsSarayCore() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return false;
        }
        return NetworkRegistry.hasChannel(mc.getConnection(), SarayCorePackets.PerfToggle.TYPE.id());
    }

    private static int serverUnavailable(CommandSourceStack source) {
        source.sendFailure(Component.translatable("command.saraycore.profiler.server_unavailable"));
        return 0;
    }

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
}
