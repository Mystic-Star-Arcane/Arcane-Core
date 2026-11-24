package com.arcanecore.compat.startup;

import java.io.File;
import java.io.IOException;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** A small presence index; Farmer's Delight still parses and orders every real recipe. */
public final class FdRecipeResourceIndex {
    private static final Map<File, Archive> ARCHIVES = new HashMap<>();

    private FdRecipeResourceIndex() { }

    public static synchronized boolean mayContain(File source, String directory) {
        // Development directories, unusual paths and unreadable sources keep
        // using Forge's original scanner, including its normal error reporting.
        if (source == null || directory == null || !directory.startsWith("assets/")
                || directory.contains("..") || directory.contains("\\") || directory.contains("//")) return true;
        try {
            if (!source.isFile()) return true;
            long modified = source.lastModified();
            long length = source.length();
            Archive archive = ARCHIVES.get(source);
            if (archive == null || archive.modified != modified || archive.length != length) {
                NavigableSet<String> paths = new TreeSet<>();
                try (ZipFile zip = new ZipFile(source)) {
                    Enumeration<? extends ZipEntry> entries = zip.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry entry = entries.nextElement();
                        String name = entry.getName();
                        if (!entry.isDirectory() && name.startsWith("assets/") && name.contains("/fd_recipes/")) {
                            paths.add(name);
                        }
                    }
                }
                archive = new Archive(modified, length, paths);
                ARCHIVES.put(source, archive);
            }
            String prefix = directory.endsWith("/") ? directory : directory + "/";
            String first = archive.paths.ceiling(prefix);
            return first != null && first.startsWith(prefix);
        } catch (IOException | SecurityException exception) {
            return true;
        }
    }

    private static final class Archive {
        private final long modified;
        private final long length;
        private final NavigableSet<String> paths;

        private Archive(long modified, long length, NavigableSet<String> paths) {
            this.modified = modified;
            this.length = length;
            this.paths = paths;
        }
    }
}
