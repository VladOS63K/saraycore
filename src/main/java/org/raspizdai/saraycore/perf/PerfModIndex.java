package org.raspizdai.saraycore.perf;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;

/**
 * Maps a class name (as reported by a stack trace) back to the mod that ships
 * it, so profiler samples can be attributed per mod instead of per package.
 *
 * <p>The mapping is built once by walking every mod file's jar and recording
 * the packages it contains; a lookup then walks the class's package chain
 * upwards until it hits a known prefix. NeoForge itself and the JVM get their
 * own buckets so vanilla/loader cost does not drown the modded rows.</p>
 */
public final class PerfModIndex {
    private static final String VANILLA = "minecraft";
    private static final String NEOFORGE = "neoforge";
    private static final String JVM = "jvm";
    private static final String UNKNOWN = "unknown";

    private static volatile Map<String, String> packageOwners;

    private PerfModIndex() {
    }

    /** Mod id that owns {@code binaryClassName} (never null). */
    public static String ownerOf(String binaryClassName) {
        if (binaryClassName == null || binaryClassName.isEmpty()) {
            return UNKNOWN;
        }
        int lastDot = binaryClassName.lastIndexOf('.');
        if (lastDot < 0) {
            return UNKNOWN;
        }
        String pkg = binaryClassName.substring(0, lastDot);
        Map<String, String> owners = owners();
        String probe = pkg;
        while (true) {
            String owner = owners.get(probe);
            if (owner != null) {
                return owner;
            }
            int dot = probe.lastIndexOf('.');
            if (dot < 0) {
                break;
            }
            probe = probe.substring(0, dot);
        }
        if (pkg.startsWith("java.") || pkg.startsWith("javax.") || pkg.startsWith("jdk.")
                || pkg.startsWith("sun.") || pkg.startsWith("com.sun.")) {
            return JVM;
        }
        if (pkg.startsWith("net.minecraft") || pkg.startsWith("com.mojang")) {
            return VANILLA;
        }
        if (pkg.startsWith("net.neoforged") || pkg.startsWith("cpw.mods")) {
            return NEOFORGE;
        }
        return UNKNOWN;
    }

    private static Map<String, String> owners() {
        Map<String, String> built = packageOwners;
        if (built == null) {
            synchronized (PerfModIndex.class) {
                built = packageOwners;
                if (built == null) {
                    built = build();
                    packageOwners = built;
                }
            }
        }
        return built;
    }

    private static Map<String, String> build() {
        Map<String, String> map = new HashMap<>();
        try {
            for (IModFileInfo fileInfo : ModList.get().getModFiles()) {
                String modId = null;
                for (IModInfo info : fileInfo.getMods()) {
                    modId = info.getModId();
                    break;
                }
                if (modId == null) {
                    continue;
                }
                Path path = fileInfo.getFile().getFilePath();
                if (path == null) {
                    continue;
                }
                indexJar(path, modId, map);
            }
        } catch (Throwable t) {
            // Attribution is a convenience, never a requirement: a broken mod
            // file must not take the whole profiler down.
        }
        return map;
    }

    private static void indexJar(Path path, String modId, Map<String, String> map) {
        try (ZipFile zip = new ZipFile(path.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.endsWith(".class") || name.startsWith("META-INF/")) {
                    continue;
                }
                int slash = name.lastIndexOf('/');
                if (slash <= 0) {
                    continue;
                }
                String pkg = name.substring(0, slash).replace('/', '.');
                // A package that several mod files share keeps the first owner
                // that claimed it; the lookup walks up the tree anyway.
                map.putIfAbsent(pkg, modId);
            }
        } catch (IOException | RuntimeException ignored) {
            // Unreadable jar: skip it, its classes fall back to "unknown".
        }
    }
}
