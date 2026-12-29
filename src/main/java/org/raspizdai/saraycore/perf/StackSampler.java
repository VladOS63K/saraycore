package org.raspizdai.saraycore.perf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.LockSupport;

/**
 * Cheap sampling profiler: a background thread grabs the target thread's stack
 * every {@code intervalNanos} and folds it into a handful of counters.
 *
 * <p>Samples are attributed in four ways:</p>
 * <ul>
 *   <li><b>self</b> — the topmost frame that is not JVM code, i.e. the method
 *       actually executing on the last supported call;</li>
 *   <li><b>per-mod self</b> — the same frame folded to its owning mod;</li>
 *   <li><b>per-mod inclusive</b> — every mod that appears anywhere in the
 *       stack of a sample, counted once per sample, so a vanilla method called
 *       from a mod still credits the mod;</li>
 *   <li><b>paths</b> — the first few non-JVM frames joined together, which
 *       recovers the call tree for the hot spots in a flat profile.</li>
 * </ul>
 *
 * <p>Samples taken while the thread is parked (server idling until the next
 * tick, client blocked in buffer swap) are counted separately and left out of
 * the percentages.</p>
 */
public final class StackSampler {
    /** Methods that mean "this thread is waiting", not "this thread is working". */
    private static final Set<String> IDLE_METHODS = Set.of(
            "managedBlock", "waitUntilNextTick", "sleep", "sleepNanos", "park", "parkNanos",
            "parkUntil", "await", "awaitNanos", "wait", "glfwSwapBuffers", "glfwPollEvents",
            "runAllTasks", "pollTask");

    private final String label;
    private final Thread target;
    private final long intervalNanos;
    private final Thread worker;

    private volatile boolean running = true;
    private long samples;
    private long idleSamples;

    private final Map<String, Integer> self = new HashMap<>();
    private final Map<String, Integer> selfByOwner = new HashMap<>();
    private final Map<String, Integer> inclusiveByOwner = new HashMap<>();
    private final Map<String, Integer> paths = new HashMap<>();

    public StackSampler(String label, Thread target, long intervalNanos) {
        this.label = label;
        this.target = target;
        this.intervalNanos = Math.max(intervalNanos, 1_000_000L);
        this.worker = new Thread(this::loop, "saraycore-profiler-sampler");
        this.worker.setDaemon(true);
        this.worker.setPriority(Thread.MIN_PRIORITY);
        this.worker.start();
    }

    private void loop() {
        while (running) {
            long started = System.nanoTime();
            StackTraceElement[] stack = target.getStackTrace();
            if (stack.length > 0) {
                record(stack);
            }
            long spent = System.nanoTime() - started;
            long park = intervalNanos - spent;
            if (park > 0L) {
                LockSupport.parkNanos(park);
            }
        }
    }

    private void record(StackTraceElement[] stack) {
        samples++;
        if (isIdle(stack)) {
            idleSamples++;
            return;
        }
        int leaf = -1;
        for (int i = 0; i < stack.length; i++) {
            if (!isJvm(stack[i].getClassName())) {
                leaf = i;
                break;
            }
        }
        if (leaf < 0) {
            idleSamples++;
            return;
        }

        StackTraceElement top = stack[leaf];
        String owner = PerfModIndex.ownerOf(top.getClassName());
        self.merge(top.getClassName() + "#" + top.getMethodName(), 1, Integer::sum);
        selfByOwner.merge(owner, 1, Integer::sum);

        // Inclusive per mod: one count per mod per sample no matter how deeply
        // it recurses, so recursion cannot inflate a share.
        Map<String, Boolean> seenOwners = new HashMap<>(4);
        StringBuilder path = new StringBuilder();
        int frames = 0;
        for (int i = leaf; i < stack.length; i++) {
            String className = stack[i].getClassName();
            if (isJvm(className)) {
                continue;
            }
            String frameOwner = PerfModIndex.ownerOf(className);
            if (seenOwners.putIfAbsent(frameOwner, Boolean.TRUE) == null) {
                inclusiveByOwner.merge(frameOwner, 1, Integer::sum);
            }
            if (frames < 6) {
                if (frames > 0) {
                    path.append(" <- ");
                }
                path.append(simpleName(className)).append('#').append(stack[i].getMethodName());
                frames++;
            }
        }
        paths.merge(path.toString(), 1, Integer::sum);
    }

    private static boolean isIdle(StackTraceElement[] stack) {
        int checked = 0;
        for (StackTraceElement element : stack) {
            if (checked++ > 6) {
                break;
            }
            String method = element.getMethodName();
            if (IDLE_METHODS.contains(method)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isJvm(String className) {
        return className.startsWith("java.") || className.startsWith("javax.")
                || className.startsWith("jdk.") || className.startsWith("sun.")
                || className.startsWith("com.sun.") || className.startsWith("it.unimi.");
    }

    private static String simpleName(String className) {
        int dot = className.lastIndexOf('.');
        return dot < 0 ? className : className.substring(dot + 1);
    }

    /** Stops sampling and waits for the worker to finish the current sample. */
    public void close() {
        running = false;
        try {
            worker.join(2000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public String label() {
        return label;
    }

    public long samples() {
        return samples;
    }

    public long idleSamples() {
        return idleSamples;
    }

    /** Busy (non-idle) samples — the denominator of every share. */
    public long busySamples() {
        return Math.max(0L, samples - idleSamples);
    }

    public List<Map.Entry<String, Integer>> topSelf(int limit) {
        return top(self, limit);
    }

    public List<Map.Entry<String, Integer>> topSelfByOwner(int limit) {
        return top(selfByOwner, limit);
    }

    public List<Map.Entry<String, Integer>> topInclusiveByOwner(int limit) {
        return top(inclusiveByOwner, limit);
    }

    public List<Map.Entry<String, Integer>> topPaths(int limit) {
        return top(paths, limit);
    }

    private static List<Map.Entry<String, Integer>> top(Map<String, Integer> map, int limit) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(map.entrySet());
        list.sort(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed());
        return list.size() > limit ? list.subList(0, limit) : list;
    }
}
