package org.raspizdai.saraycore.oc.audio;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.server.PacketSender;

/**
 * Server-side DFPWM streaming session for a single tape drive.
 *
 * <p>OpenComputers' tape drive sends the entire remaining tape to the client
 * in one burst when playback starts. That makes pause/stop/rewind lag behind
 * the sound because the client already has every byte queued. This class ports
 * AudioPerf's approach: send a small pre-buffer, mark the stream as playing,
 * then keep roughly {@link #LOOKAHEAD} encoded bytes queued as the tape cursor
 * advances (about 1500 bytes, i.e. 250 ms of audio, per send).</p>
 *
 * <p>Handles are allocated from a negative range so they never collide with the
 * positive handles that OpenComputers' audio card allocator hands out.</p>
 */
public final class TapeAudioStream {
    /** 6000 encoded bytes per second / 4 = 250 ms of audio. */
    private static final int CHUNK_SIZE = 1500;
    /** 8192 bytes is roughly 1.37 s of pre-buffered audio at 1x speed. */
    private static final int LOOKAHEAD = 8192;
    private static final AtomicInteger NEXT_HANDLE = new AtomicInteger(-1_000_000);

    private final List<Output> outputs = new ArrayList<>();
    private byte[] bytes;
    private int sentCursor;
    private boolean active;
    private static boolean saraycore$loggedStreamStart;

    /**
     * Starts a new stream. Any previous stream belonging to this drive is
     * stopped first. Returns {@code true} when at least one output was opened.
     */
    public boolean start(List<EnvironmentHost> hosts, byte[] bytes, int cursor, int sampleRate, float volume) {
        stop();
        if (bytes == null || cursor < 0 || cursor >= bytes.length) {
            return false;
        }

        this.bytes = bytes;
        this.sentCursor = cursor;
        this.active = true;

        int rate = Math.max(1, Math.min(96000, sampleRate));
        float gain = Math.max(0.0f, Math.min(1.0f, volume));

        for (EnvironmentHost host : hosts) {
            int handle = NEXT_HANDLE.getAndDecrement();
            outputs.add(new Output(host, handle));
            PacketSender.sendTapeAudioStart(host, handle, rate, gain);
        }

        // Prime the client with enough audio to survive the first few ticks.
        sendUpTo(Math.min(bytes.length, cursor + LOOKAHEAD));
        for (Output output : outputs) {
            PacketSender.sendAudioPlay(output.host, output.handle);
        }
        return !outputs.isEmpty();
    }

    /**
     * Called once per server tick while the drive is playing. Keeps the client
     * buffer topped up based on the authoritative tape cursor.
     */
    public void tick(int cursor) {
        if (!active) {
            return;
        }
        if (cursor >= bytes.length) {
            // Everything has already been sent; let the client drain its
            // queue and drop our references without sending a hard stop.
            active = false;
            outputs.clear();
            bytes = null;
            return;
        }

        int target = Math.min(bytes.length, cursor + LOOKAHEAD);
        if (target - sentCursor >= CHUNK_SIZE || (target == bytes.length && sentCursor < target)) {
            if (!saraycore$loggedStreamStart) {
                saraycore$loggedStreamStart = true;
                org.raspizdai.saraycore.SarayCore.LOGGER.info(
                        "[SarayCore] TapeAudioStream ticking: cursor={}, sentCursor={}, target={}, bytesLen={}",
                        cursor, sentCursor, target, bytes.length);
            }
            sendUpTo(target);
        }
    }

    private void sendUpTo(int target) {
        while (sentCursor < target) {
            int length = Math.min(CHUNK_SIZE, target - sentCursor);
            byte[] chunk = new byte[length];
            System.arraycopy(bytes, sentCursor, chunk, 0, length);
            sentCursor += length;
            for (Output output : outputs) {
                PacketSender.sendAudioChunk(output.host, output.handle, chunk);
            }
        }
    }

    /**
     * Releases the session once every byte has been handed to the client.
     * Unlike {@link #stop()} this does not send an AudioStop packet, so the
     * client can finish playing out its queued buffers.
     */
    public void discardIfComplete() {
        if (active && bytes != null && sentCursor >= bytes.length) {
            active = false;
            outputs.clear();
            bytes = null;
        }
    }

    /** Sends a hard stop to every open output and clears the session. */
    public void stop() {
        for (Output output : outputs) {
            PacketSender.sendAudioStop(output.host, output.handle);
        }
        outputs.clear();
        bytes = null;
        sentCursor = 0;
        active = false;
    }

    private record Output(EnvironmentHost host, int handle) {
    }
}
