import com.arcanecore.compat.startup.FdRecipeResourceIndex;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Standalone directory-presence comparison; does not launch Minecraft or parse recipes. */
public final class FdRecipeScanBenchmark {
    private record Probe(File archive, String path) { }

    public static void main(String[] args) throws Exception {
        Pattern modId = Pattern.compile("\"modid\"\\s*:\\s*\"([a-z0-9_]+)\"");
        List<Probe> probes = new ArrayList<>();
        File[] archives = new File(args[0]).listFiles(file -> file.isFile() && file.getName().endsWith(".jar"));
        if (archives == null) throw new IllegalArgumentException("Missing mods directory");
        for (File archive : archives) {
            Set<String> namespaces = new TreeSet<>();
            try (ZipFile zip = new ZipFile(archive)) {
                ZipEntry metadata = zip.getEntry("mcmod.info");
                if (metadata != null) {
                    try (InputStream input = zip.getInputStream(metadata)) {
                        Matcher matcher = modId.matcher(new String(input.readAllBytes(), StandardCharsets.UTF_8));
                        while (matcher.find()) namespaces.add(matcher.group(1));
                    }
                }
            }
            // Metadata-free coremods still incur an absent-directory probe.
            if (namespaces.isEmpty()) namespaces.add("arcane_startup_probe");
            for (String namespace : namespaces) {
                for (String type : List.of("cooking_pot", "cutting_board", "campfire")) {
                    probes.add(new Probe(archive, "assets/" + namespace + "/fd_recipes/" + type));
                }
            }
        }
        boolean[] expected = new boolean[probes.size()];
        long started = System.nanoTime();
        int present = 0;
        for (int i = 0; i < probes.size(); i++) {
            Probe probe = probes.get(i);
            try (FileSystem fs = FileSystems.newFileSystem(probe.archive().toPath(), (ClassLoader) null)) {
                expected[i] = Files.isDirectory(fs.getPath("/" + probe.path()));
                if (expected[i]) present++;
            }
        }
        long original = System.nanoTime() - started;
        started = System.nanoTime();
        for (int i = 0; i < probes.size(); i++) {
            Probe probe = probes.get(i);
            boolean actual = FdRecipeResourceIndex.mayContain(probe.archive(), probe.path());
            if (actual != expected[i]) throw new AssertionError("Presence changed: " + probe.archive() + ":" + probe.path());
        }
        long indexed = System.nanoTime() - started;
        System.out.printf(Locale.ROOT, "Directory-presence microbenchmark: %d archives, %d probes, %d present; "
                        + "Forge-style ZIP filesystem checks %.1f ms; fresh archive index %.1f ms. All results identical.%n",
                archives.length, probes.size(), present, original / 1_000_000.0, indexed / 1_000_000.0);
        System.out.println("This isolates directory lookup on warm disk caches; it is not a Minecraft startup benchmark.");
    }
}
