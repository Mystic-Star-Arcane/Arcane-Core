package com.arcanecore.compat.startup;

import org.apache.logging.log4j.LogManager;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Loads the calendar using HammerLib's parser without touching its downloader. */
public final class HammerLibCalendarSplashes {
    private HammerLibCalendarSplashes() {
    }

    public static Object load(String internalPath) {
        try (InputStream source = HammerLibCalendarSplashes.class.getResourceAsStream(internalPath)) {
            if (source == null) {
                throw new IOException("Missing bundled HammerLib calendar: " + internalPath);
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = source.read(buffer)) != -1) {
                bytes.write(buffer, 0, count);
            }
            // A string-based lookup keeps this optional integration from
            // resolving HammerLib classes during Mixin preparation. Its own
            // JSONObject is required by the calendar initializer's cast.
            Class<?> tokener = Class.forName("com.zeitheron.hammercore.lib.zlib.json.JSONTokener",
                    true, HammerLibCalendarSplashes.class.getClassLoader());
            Object parser = tokener.getConstructor(String.class)
                    .newInstance(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            return tokener.getMethod("nextValue").invoke(parser);
        } catch (IOException | ReflectiveOperationException | RuntimeException error) {
            LogManager.getLogger("Arcane Core").warn("Unable to load bundled HammerLib calendar", error);
            // DaylengthSplashes already accepts a null result and keeps an
            // empty calendar. A cosmetic splash must not stop game startup.
            return null;
        }
    }
}
