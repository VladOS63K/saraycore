package org.raspizdai.saraycore.perf;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Text formatting shared by the server- and client-side profiler reports.
 *
 * <p>The report is written as plain UTF-8 text into {@code logs/} of the game
 * directory so it can be attached to a bug report or pasted into a chat
 * without any tooling.</p>
 */
public final class PerfReport {
    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter HUMAN_STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private PerfReport() {
    }

    /** Milliseconds with two decimals, for tables. */
    public static String ms(long nanos) {
        return String.format(Locale.ROOT, "%.2f", nanos / 1_000_000.0);
    }

    public static String pct(long part, long total) {
        if (total <= 0L) {
            return "  -  ";
        }
        return String.format(Locale.ROOT, "%5.1f%%", part * 100.0 / total);
    }

    public static List<String> header(String side, LocalDateTime start, double seconds) {
        List<String> lines = new ArrayList<>();
        Runtime rt = Runtime.getRuntime();
        lines.add("===============================================================================");
        lines.add(" SarayCore profiler report - " + side);
        lines.add("===============================================================================");
        lines.add("started  : " + HUMAN_STAMP.format(start));
        lines.add("duration : " + String.format(Locale.ROOT, "%.1f", seconds) + " s");
        lines.add("java     : " + System.getProperty("java.version") + " (" + System.getProperty("java.vm.name") + ")");
        lines.add("cores    : " + rt.availableProcessors());
        lines.add("heap     : " + (rt.maxMemory() / (1024 * 1024)) + " MB max, "
                + (rt.totalMemory() / (1024 * 1024)) + " MB allocated");
        lines.add("os       : " + System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        lines.add("");
        lines.add("--- mods (" + ModList.get().getMods().size() + ") ---");
        List<String> mods = new ArrayList<>();
        for (IModInfo info : ModList.get().getMods()) {
            mods.add(info.getModId() + "@" + info.getVersion());
        }
        mods.sort(String::compareTo);
        StringBuilder row = new StringBuilder();
        for (String mod : mods) {
            if (row.length() + mod.length() + 2 > 100) {
                lines.add("  " + row);
                row.setLength(0);
            }
            if (row.length() > 0) {
                row.append("  ");
            }
            row.append(mod);
        }
        if (row.length() > 0) {
            lines.add("  " + row);
        }
        lines.add("");
        return lines;
    }

    /**
     * Tick duration statistics. {@code tickNanos} holds one measurement per
     * server (or client) tick in order.
     */
    public static List<String> tickSection(String title, List<Long> tickNanos) {
        List<String> lines = new ArrayList<>();
        lines.add("--- " + title + " ---");
        if (tickNanos.isEmpty()) {
            lines.add("no ticks recorded");
            lines.add("");
            return lines;
        }
        int n = tickNanos.size();
        long[] sorted = new long[n];
        long total = 0L;
        int over50 = 0;
        int over100 = 0;
        for (int i = 0; i < n; i++) {
            long value = tickNanos.get(i);
            sorted[i] = value;
            total += value;
            if (value > 50_000_000L) {
                over50++;
            }
            if (value > 100_000_000L) {
                over100++;
            }
        }
        Arrays.sort(sorted);
        double avgMs = total / (double) n / 1_000_000.0;
        lines.add(String.format(Locale.ROOT,
                "ticks: %d   avg %.2f ms (%.1f TPS)   median %.2f   p95 %.2f   p99 %.2f   max %.2f",
                n, avgMs, avgMs >= 50.0 ? 1000.0 / avgMs : 20.0,
                sorted[n / 2] / 1_000_000.0,
                sorted[(int) Math.min(n - 1, Math.round(n * 0.95))] / 1_000_000.0,
                sorted[(int) Math.min(n - 1, Math.round(n * 0.99))] / 1_000_000.0,
                sorted[n - 1] / 1_000_000.0));
        lines.add("ticks over 50 ms: " + over50 + "   over 100 ms: " + over100);

        // Second-by-second average (20 ticks per second at full speed), so a
        // lag spike stands out from the session average.
        StringBuilder buckets = new StringBuilder("per-second avg ms: ");
        int perSecond = 20;
        for (int i = 0; i < n; i += perSecond) {
            int end = Math.min(n, i + perSecond);
            long sum = 0L;
            for (int j = i; j < end; j++) {
                sum += tickNanos.get(j);
            }
            buckets.append(String.format(Locale.ROOT, "%.0f ", sum / (double) (end - i) / 1_000_000.0));
        }
        lines.add(buckets.toString());

        // The five worst ticks with their position in the session.
        List<Map.Entry<Integer, Long>> worst = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            worst.add(Map.entry(i, tickNanos.get(i)));
        }
        worst.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        StringBuilder top = new StringBuilder("worst ticks (tick# = ms): ");
        for (int i = 0; i < Math.min(8, worst.size()); i++) {
            top.append(worst.get(i).getKey()).append(" = ")
                    .append(ms(worst.get(i).getValue())).append("  ");
        }
        lines.add(top.toString());
        lines.add("");
        return lines;
    }

    /** Stack-sampling section: per-mod shares, hot methods and hot call paths. */
    public static List<String> samplerSection(StackSampler sampler) {
        List<String> lines = new ArrayList<>();
        long total = sampler.samples();
        long busy = sampler.busySamples();
        lines.add("--- sampling profile (" + sampler.label() + ") ---");
        lines.add(String.format(Locale.ROOT, "samples: %d   idle: %d (%s)   busy: %d",
                total, sampler.idleSamples(), pct(sampler.idleSamples(), total), busy));
        if (busy == 0L) {
            lines.add("no busy samples recorded");
            lines.add("");
            return lines;
        }

        lines.add("");
        lines.add("by mod (self time, topmost frame of the sample):");
        for (Map.Entry<String, Integer> entry : sampler.topSelfByOwner(25)) {
            lines.add(String.format(Locale.ROOT, "  %s  %7d  %s",
                    pct(entry.getValue(), busy), entry.getValue(), entry.getKey()));
        }

        lines.add("");
        lines.add("by mod (inclusive, appears anywhere in the stack):");
        for (Map.Entry<String, Integer> entry : sampler.topInclusiveByOwner(25)) {
            lines.add(String.format(Locale.ROOT, "  %s  %7d  %s",
                    pct(entry.getValue(), busy), entry.getValue(), entry.getKey()));
        }

        lines.add("");
        lines.add("hot methods (self time):");
        for (Map.Entry<String, Integer> entry : sampler.topSelf(40)) {
            lines.add(String.format(Locale.ROOT, "  %s  %7d  %s",
                    pct(entry.getValue(), busy), entry.getValue(), entry.getKey()));
        }

        lines.add("");
        lines.add("hot call paths (leaf <- caller <- ...):");
        for (Map.Entry<String, Integer> entry : sampler.topPaths(25)) {
            lines.add(String.format(Locale.ROOT, "  %s  %7d  %s",
                    pct(entry.getValue(), busy), entry.getValue(), entry.getKey()));
        }
        lines.add("");
        return lines;
    }

    /** Accumulator for "name -> total nanos + call count" rows. */
    public static final class Totals {
        private final java.util.HashMap<String, long[]> map = new java.util.HashMap<>();

        public void add(String key, long nanos) {
            long[] slot = map.computeIfAbsent(key, k -> new long[2]);
            slot[0] += nanos;
            slot[1]++;
        }

        public List<String> rows(String title, int limit, boolean showPerTick) {
            List<String> lines = new ArrayList<>();
            lines.add("--- " + title + " ---");
            if (map.isEmpty()) {
                lines.add("nothing recorded");
                lines.add("");
                return lines;
            }
            long grand = 0L;
            long calls = 0L;
            for (long[] slot : map.values()) {
                grand += slot[0];
                calls += slot[1];
            }
            List<Map.Entry<String, long[]>> list = new ArrayList<>(map.entrySet());
            list.sort((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0]));
            for (int i = 0; i < Math.min(limit, list.size()); i++) {
                Map.Entry<String, long[]> entry = list.get(i);
                long[] slot = entry.getValue();
                StringBuilder line = new StringBuilder(String.format(Locale.ROOT,
                        "  %s  total %8s ms  calls %8d  avg %8s ms",
                        pct(slot[0], grand), ms(slot[0]), slot[1],
                        ms(slot[0] / Math.max(1L, slot[1]))));
                if (showPerTick) {
                    line.append(String.format(Locale.ROOT, "  per-tick %8s ms", ms(slot[0])));
                }
                line.append("  ").append(entry.getKey());
                lines.add(line.toString());
            }
            lines.add(String.format(Locale.ROOT, "  (rows sum to %s ms over %d calls; %d distinct keys)",
                    ms(grand), calls, map.size()));
            lines.add("");
            return lines;
        }
    }

    /** Writes {@code lines} into {@code logs/<prefix>-<timestamp>.txt}. */
    public static Path write(String prefix, List<String> lines) throws IOException {
        Path dir = FMLPaths.GAMEDIR.get().resolve("logs");
        Files.createDirectories(dir);
        Path out = dir.resolve(prefix + "-" + FILE_STAMP.format(LocalDateTime.now()) + ".txt");
        Files.write(out, lines, StandardCharsets.UTF_8);
        return out;
    }

    /** One {@code key count} line per map row, most common first. */
    public static List<String> countRows(String title, Map<String, Integer> counts, int limit) {
        List<String> lines = new ArrayList<>();
        lines.add("--- " + title + " ---");
        List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        long total = 0L;
        for (Map.Entry<String, Integer> entry : list) {
            total += entry.getValue();
        }
        lines.add("total: " + total);
        for (int i = 0; i < Math.min(limit, list.size()); i++) {
            Map.Entry<String, Integer> entry = list.get(i);
            lines.add(String.format(Locale.ROOT, "  %6d  %s  %s",
                    entry.getValue(), pct(entry.getValue(), total), entry.getKey()));
        }
        lines.add("");
        return lines;
    }
}
