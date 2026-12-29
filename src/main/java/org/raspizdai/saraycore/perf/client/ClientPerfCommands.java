package org.raspizdai.saraycore.perf.client;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import java.nio.file.Path;
import java.util.Locale;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import org.raspizdai.saraycore.SarayCore;

/**
 * Client-local {@code /saraycore profiler start|stop|status}.
 *
 * <p>Only registered when the server does <em>not</em> provide
 * {@code /saraycore} itself — i.e. when you join a server that does not have
 * SarayCore installed. In that case the client is the only side that can
 * record anything, so this command drives the client-side profiler directly
 * and never touches the server.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT)
public final class ClientPerfCommands {
    private ClientPerfCommands() {
    }

    @SubscribeEvent
    static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        // Server commands are merged into the client dispatcher before this
        // event fires; if the server runs SarayCore it owns the command and we
        // must not shadow it.
        if (event.getDispatcher().getRoot().getChild("saraycore") != null) {
            return;
        }
        event.getDispatcher().register(literal("saraycore")
                .then(literal("profiler")
                        .then(literal("start")
                                .executes(ctx -> start(ctx.getSource(), ClientPerf.DEFAULT_SECONDS))
                                .then(argument("seconds", IntegerArgumentType.integer(1, ClientPerf.MAX_SECONDS))
                                        .executes(ctx -> start(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(literal("stop").executes(ctx -> stop(ctx.getSource())))
                        .then(literal("status").executes(ctx -> status(ctx.getSource())))));
    }

    private static int start(CommandSourceStack source, int seconds) {
        ClientPerf session = ClientPerf.start(seconds);
        source.sendSuccess(() -> Component.translatable("command.saraycore.profiler.started_client",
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
