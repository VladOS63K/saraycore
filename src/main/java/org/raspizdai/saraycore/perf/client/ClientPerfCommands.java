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
        // The dispatcher handed to this event does NOT contain the server's
        // commands (NeoForge posts the event with a fresh, empty dispatcher and
        // merges those into the server tree afterwards), so checking for a
        // "saraycore" node always came back empty and the client command ended
        // up shadowing the server's. Ask the connection instead: a negotiated
        // SarayCore payload channel means the server runs the mod and owns the
        // command.
        if (serverRunsSarayCore()) {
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

    /** True when the server we are connected to negotiated SarayCore's channel. */
    private static boolean serverRunsSarayCore() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return false;
        }
        return NetworkRegistry.hasChannel(mc.getConnection(), SarayCorePackets.PerfToggle.TYPE.id());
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
