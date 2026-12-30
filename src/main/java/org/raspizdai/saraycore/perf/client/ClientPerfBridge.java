package org.raspizdai.saraycore.perf.client;

import java.nio.file.Path;

import net.minecraft.network.chat.Component;

/**
 * Entry point the common-side payload handler uses to drive the client
 * profiler. Only ever invoked on a physical client, so a dedicated server
 * never loads this class.
 */
public final class ClientPerfBridge {
    private ClientPerfBridge() {
    }

    public static void toggle(boolean start, int seconds) {
        if (start) {
            ClientPerf session = ClientPerf.start(seconds);
            ClientPerf.notifyPlayer(Component.translatable("command.saraycore.profiler.client_started",
                    session.limitSeconds()));
        } else {
            Path out = ClientPerf.stopAndReport();
            ClientPerf.notifyPlayer(Component.translatable("command.saraycore.profiler.stopped",
                    out == null ? "?" : out.toAbsolutePath().toString()));
        }
    }
}
