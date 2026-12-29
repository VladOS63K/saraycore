package org.raspizdai.saraycore.perf.gametest;

import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import org.raspizdai.saraycore.perf.ServerPerf;

/**
 * Headless check that a profiler session actually records and reports.
 *
 * <p>Runs a session for 40 game ticks, stops it and asserts the written report
 * contains the tick, entity and sampling sections. The file is removed again
 * so repeated test runs do not pile up reports in the dev {@code run/logs}.</p>
 */
@GameTestHolder("saraycore")
public class PerfGameTest {

    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 300, batch = "perf")
    public static void profilerWritesReport(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerPerf session = ServerPerf.start(server, 3600, null);
        if (session == null) {
            helper.fail("profiler session did not start (one was already running?)");
            return;
        }
        if (!ServerPerf.running()) {
            helper.fail("ServerPerf.running() is false right after start");
            return;
        }

        helper.runAfterDelay(40, () -> {
            Path out = ServerPerf.stopAndReport();
            if (out == null) {
                helper.fail("profiler did not write a report");
                return;
            }
            try {
                String text = Files.readString(out);
                if (!text.contains("server tick timing")) {
                    helper.fail("report has no tick section");
                    return;
                }
                if (!text.contains("sampling profile")) {
                    helper.fail("report has no sampling section");
                    return;
                }
                if (!text.contains("entity tick per type")) {
                    helper.fail("report has no entity tick section");
                    return;
                }
            } catch (Exception e) {
                helper.fail("report could not be read: " + e);
                return;
            } finally {
                try {
                    Files.deleteIfExists(out);
                } catch (Exception ignored) {
                    // leave the file behind; harmless
                }
            }
            if (ServerPerf.running()) {
                helper.fail("session is still marked running after stop");
                return;
            }
            helper.succeed();
        });
    }
}
