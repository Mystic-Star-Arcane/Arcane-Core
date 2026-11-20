import com.arcanecore.compat.startup.StellarModelCacheWrites;
import github.kasuminova.stellarcore.client.model.vanillacache.BlockstateDiskCacheFile;
import github.kasuminova.stellarcore.client.model.vanillacache.BlockstateSnapshot;
import github.kasuminova.stellarcore.client.model.vanillacache.VanillaModelDiskCacheFile;
import github.kasuminova.stellarcore.client.model.vanillacache.VanillaModelSnapshot;
import net.minecraft.util.ResourceLocation;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Exercises the installed StellarCore JAR's real serializers, not copies of them. */
public final class StellarModelCacheWritesSmoke {
    private static final ClassLoader LOADER = StellarModelCacheWritesSmoke.class.getClassLoader();
    private static final long SEED = 0x7d2df84be924b3e9L;

    public static void main(String[] args) throws Exception {
        File directory = Files.createTempDirectory(new File(args[0]).toPath(), "cache-").toFile();
        preservesModelsAndReplacements(directory);
        preservesBlockstates(directory);
        rejectsAnotherEnvironment(directory);
        serializesOverlappingSaves(directory);
        rebuildsCorruption(directory);
        System.out.println("PASS: full model/blockstate cache, replacement, environment isolation, concurrent saves, corruption recovery");
    }

    private static void preservesModelsAndReplacements(File directory) throws Exception {
        Map<ResourceLocation, VanillaModelSnapshot> first = new LinkedHashMap<>();
        for (int i = 0; i < 14168; i++) {
            VanillaModelSnapshot snapshot = model("first_" + i, "old");
            first.put(snapshot.location, snapshot);
        }
        saveModels(directory, SEED, first);
        Map<ResourceLocation, VanillaModelSnapshot> late = new LinkedHashMap<>();
        VanillaModelSnapshot replacement = model("first_0", "repaired");
        late.put(replacement.location, replacement);
        for (int i = 0; i < 52; i++) {
            VanillaModelSnapshot snapshot = model("late_" + i, "new");
            late.put(snapshot.location, snapshot);
        }
        saveModels(directory, SEED, merge(directory, SEED, late, false));
        Map<ResourceLocation, VanillaModelSnapshot> reloaded = readModels(directory, SEED);
        check(reloaded.size() == 14220, "load-complete delta truncated the initial model cache");
        check(reloaded.get(replacement.location).modelJsonText().equals("repaired"), "old model replaced a repair");
        check(late.size() == 53, "merge changed the capture map used for cleanup");
    }

    private static void preservesBlockstates(File directory) throws Exception {
        Map<ResourceLocation, BlockstateSnapshot> first = new LinkedHashMap<>();
        for (int i = 0; i < 4405; i++) {
            ResourceLocation key = key("block_" + i);
            first.put(key, new BlockstateSnapshot(key, new byte[][] { bytes("first"), bytes("overlay") }));
        }
        saveBlockstates(directory, SEED, first);
        Map<ResourceLocation, BlockstateSnapshot> late = new LinkedHashMap<>();
        for (int i = 0; i < 26; i++) {
            ResourceLocation key = key(i == 0 ? "block_0" : "late_block_" + i);
            late.put(key, new BlockstateSnapshot(key, new byte[][] { bytes("late") }));
        }
        saveBlockstates(directory, SEED, merge(directory, SEED, late, true));
        try (DataInputStream input = input(cacheFile(directory, SEED, true))) {
            Map<ResourceLocation, BlockstateSnapshot> reloaded = BlockstateDiskCacheFile.read(input, SEED).entries;
            check(reloaded.size() == 4430, "load-complete delta truncated the blockstate cache");
            check(reloaded.get(key("block_1")).parts.length == 2, "multipart blockstate changed");
            check(reloaded.get(key("block_0")).parts.length == 1, "new blockstate did not replace old entry");
        }
    }

    private static void rejectsAnotherEnvironment(File directory) throws Exception {
        long other = SEED + 1;
        Files.copy(cacheFile(directory, SEED, false).toPath(), cacheFile(directory, other, false).toPath());
        VanillaModelSnapshot fresh = model("other_environment", "fresh");
        Map<ResourceLocation, VanillaModelSnapshot> captures = Collections.singletonMap(fresh.location, fresh);
        check(merge(directory, other, captures, false) == captures, "foreign environment was reused");
        check(merge(directory, other + 1, captures, false) == captures, "cold save unnecessarily copied captures");
    }

    private static void serializesOverlappingSaves(File directory) throws Exception {
        long seed = SEED + 2;
        int count = 8;
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();
        Thread[] callers = new Thread[count];
        for (int i = 0; i < count; i++) {
            final int number = i;
            callers[i] = new Thread(() -> {
                ready.countDown();
                try {
                    start.await();
                    Thread writer = StellarModelCacheWrites.serializedWriter(() -> {
                        int running = active.incrementAndGet();
                        peak.accumulateAndGet(running, Math::max);
                        try {
                            VanillaModelSnapshot snapshot = model("concurrent_" + number, "value");
                            Map<ResourceLocation, VanillaModelSnapshot> delta = Collections.singletonMap(snapshot.location, snapshot);
                            saveModels(directory, seed, merge(directory, seed, delta, false));
                        } catch (Exception failure) {
                            failures.incrementAndGet();
                        } finally {
                            active.decrementAndGet();
                        }
                    }, "cache-smoke-writer");
                    writer.start();
                    writer.join();
                } catch (Exception failure) {
                    failures.incrementAndGet();
                }
            });
            callers[i].start();
        }
        ready.await();
        start.countDown();
        for (Thread caller : callers) {
            caller.join();
        }
        check(failures.get() == 0 && peak.get() == 1, "cache writes overlapped or failed");
        check(readModels(directory, seed).size() == count, "concurrent delta overwrote a previous save");
    }

    private static void rebuildsCorruption(File directory) throws Exception {
        long seed = SEED + 3;
        Files.write(cacheFile(directory, seed, false).toPath(), bytes("broken gzip"));
        VanillaModelSnapshot fresh = model("rebuild", "fresh");
        Map<ResourceLocation, VanillaModelSnapshot> captures = Collections.singletonMap(fresh.location, fresh);
        check(merge(directory, seed, captures, false) == captures, "corrupt cache prevented rebuilding");
        saveModels(directory, seed, captures);
        check(readModels(directory, seed).size() == 1, "rebuilt cache did not load");
    }

    private static <K, V> Map<K, V> merge(File directory, long seed, Map<K, V> captures, boolean blockstates) throws Exception {
        return StellarModelCacheWrites.merge(directory, seed, captures, LOADER, blockstates);
    }

    private static File cacheFile(File directory, long seed, boolean blockstates) {
        return new File(directory, (blockstates ? "stellarcore_blockstate_cache_" : "stellarcore_vanilla_model_cache_")
                + Long.toHexString(seed) + ".dat");
    }

    private static void saveModels(File directory, long seed, Map<ResourceLocation, VanillaModelSnapshot> entries) throws Exception {
        try (DataOutputStream output = output(cacheFile(directory, seed, false))) {
            VanillaModelDiskCacheFile.write(output, seed, entries);
        }
    }

    private static void saveBlockstates(File directory, long seed, Map<ResourceLocation, BlockstateSnapshot> entries) throws Exception {
        try (DataOutputStream output = output(cacheFile(directory, seed, true))) {
            BlockstateDiskCacheFile.write(output, seed, entries);
        }
    }

    private static Map<ResourceLocation, VanillaModelSnapshot> readModels(File directory, long seed) throws Exception {
        try (DataInputStream input = input(cacheFile(directory, seed, false))) {
            return VanillaModelDiskCacheFile.read(input, seed).entries;
        }
    }

    private static DataInputStream input(File file) throws Exception {
        return new DataInputStream(new GZIPInputStream(new FileInputStream(file)));
    }

    private static DataOutputStream output(File file) throws Exception {
        return new DataOutputStream(new GZIPOutputStream(new FileOutputStream(file)));
    }

    private static VanillaModelSnapshot model(String name, String json) {
        return new VanillaModelSnapshot(key(name), bytes(json), null);
    }

    private static ResourceLocation key(String name) {
        return new ResourceLocation("test:" + name);
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
