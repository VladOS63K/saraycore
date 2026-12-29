package org.raspizdai.saraycore.perf.client;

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
            ClientPerf.start(seconds);
        } else {
            ClientPerf.stopAndReport();
        }
    }
}
