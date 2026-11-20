package com.arcanecore.compat.startup;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Preserves earlier snapshots without retaining their JSON on the client thread. */
public final class StellarModelCacheWrites {
    private static final Logger LOGGER = LogManager.getLogger("Arcane Core Startup");
    private static final Object WRITE_LOCK = new Object();
    private static final String FORMAT_PACKAGE =
            "github.kasuminova.stellarcore.client.model.vanillacache.";

    private StellarModelCacheWrites() {
    }

    public static Thread serializedWriter(Runnable write, String name) {
        return new Thread(() -> {
            // StellarCore uses the same temporary filename for every save.
            // Cover read, merge, atomic replacement and capture cleanup together.
            synchronized (WRITE_LOCK) {
                write.run();
            }
        }, name);
    }

    @SuppressWarnings("unchecked")
    public static <K, V> Map<K, V> merge(File configDir, long seed, Map<K, V> captures,
                                        ClassLoader loader, boolean blockstates) throws IOException {
        String prefix = blockstates ? "stellarcore_blockstate_cache_" : "stellarcore_vanilla_model_cache_";
        File file = new File(configDir, prefix + Long.toHexString(seed) + ".dat");
        if (!file.isFile()) {
            return captures;
        }
        String formatName = blockstates ? "BlockstateDiskCacheFile" : "VanillaModelDiskCacheFile";
        try (DataInputStream input = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(new FileInputStream(file))))) {
            // Use StellarCore's reader so format versions, environment checks,
            // corruption limits and snapshot types stay identical to its loader.
            Class<?> format = Class.forName(FORMAT_PACKAGE + formatName, true, loader);
            Object decoded = format.getMethod("read", DataInputStream.class, long.class)
                    .invoke(null, input, seed);
            if (decoded == null) {
                return captures;
            }
            Map<K, V> complete = (Map<K, V>) decoded.getClass().getField("entries").get(decoded);
            // A newly captured value repairs/replaces an older cached value.
            complete.putAll(captures);
            return complete;
        } catch (InvocationTargetException failure) {
            if (failure.getCause() instanceof IOException) {
                LOGGER.warn("Ignoring corrupt model cache {} while rebuilding it", file, failure.getCause());
                return captures;
            }
            throw new IOException("Unable to merge StellarCore cache " + file, failure.getCause());
        } catch (ReflectiveOperationException failure) {
            // Let StellarCore's writer report the failure and retain captures;
            // never replace an unreadable complete cache with a small delta.
            throw new IOException("Unsupported StellarCore cache reader " + formatName, failure);
        } catch (IOException failure) {
            LOGGER.warn("Ignoring unreadable model cache {} while rebuilding it", file, failure);
            return captures;
        }
    }
}
