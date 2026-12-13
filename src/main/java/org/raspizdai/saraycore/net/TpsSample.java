package org.raspizdai.saraycore.net;

/**
 * Last TPS sample received from the server, for the FPS/TPS HUD overlay.
 *
 * <p>Lives on the common side on purpose: the payload handler that fills it in
 * ({@link SarayCorePayloads}) must stay loadable on a dedicated server, where
 * the payload codec has to be registered even though the handler only ever
 * runs on clients. The client overlay reads it without needing a per-side
 * bridge.</p>
 */
public final class TpsSample {
    /** Sentinel for "no sample received yet" (e.g. a server without SarayCore). */
    public static final float UNKNOWN = Float.NaN;

    private static volatile float value = UNKNOWN;

    private TpsSample() {
    }

    public static float get() {
        return value;
    }

    public static void set(float tps) {
        value = tps;
    }

    public static void reset() {
        value = UNKNOWN;
    }
}