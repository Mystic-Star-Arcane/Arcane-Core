import com.arcanecore.compat.startup.LocalizationFileCopies;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** Compares the streaming copy with Konkrete's actual line-normalization contract. */
public final class StartupFileCopiesSmoke {
    public static void main(String[] args) throws Exception {
        Path output = Paths.get(args[0], "localization-copy");
        Files.createDirectories(output);
        for (String sample : new String[] { "", "\n", "key=value", "a=b\r\nc=d\re=f\n\n",
                "\ufeff键=中文 ★\r\nключ=значение\nemoji=\ud83c\udf19" }) {
            verifyCopy(sample.getBytes(StandardCharsets.UTF_8), output.resolve("fixture.local"));
        }
        int languageFiles = 0;
        try (JarFile jar = new JarFile(args[1])) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (!entry.isDirectory() && entry.getName().startsWith("assets/keksuccino/fmlocals/")
                        && entry.getName().endsWith(".local")) {
                    try (InputStream input = jar.getInputStream(entry)) {
                        byte[] bytes = readAll(input);
                        verifyCopy(bytes, output.resolve(Paths.get(entry.getName()).getFileName()));
                    }
                    languageFiles++;
                }
            }
        }
        if (languageFiles == 0) throw new AssertionError("No real FancyMenu localization fixtures found");
        TrackedInput input = new TrackedInput("key=value".getBytes(StandardCharsets.UTF_8));
        try {
            LocalizationFileCopies.copy(input, output);
            throw new AssertionError("Directory destination unexpectedly accepted");
        } catch (IOException expected) {
            if (!input.closed) throw new AssertionError("Failed output open leaked the resource input");
        }
        System.out.println("PASS: Konkrete copy matches " + languageFiles
                + " installed languages, Unicode/newlines, truncation and resource cleanup");
    }

    private static void verifyCopy(byte[] bytes, Path destination) throws Exception {
        StringBuilder original = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(bytes), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) original.append(line).append('\n');
        }
        byte[] stale = new byte[bytes.length + 1024];
        Arrays.fill(stale, (byte) 'x');
        Files.write(destination, stale);
        TrackedInput input = new TrackedInput(bytes);
        LocalizationFileCopies.copy(input, destination);
        if (!input.closed) throw new AssertionError("Successful copy leaked the resource input");
        if (!Arrays.equals(original.toString().getBytes(StandardCharsets.UTF_8), Files.readAllBytes(destination))) {
            throw new AssertionError("Localization content changed: " + destination);
        }
    }

    private static byte[] readAll(InputStream input) throws IOException {
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
        return output.toByteArray();
    }

    private static final class TrackedInput extends ByteArrayInputStream {
        private boolean closed;

        TrackedInput(byte[] bytes) {
            super(bytes);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
