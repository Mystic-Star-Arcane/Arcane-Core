package com.arcanecore.compat.startup;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Looks up registered block names without scanning the blocks for every variant. */
public final class RenderedModelIndex {
    private final Map<String, Set<String>> pathsByNamespace = new HashMap<>();

    public void add(String namespace, String path) {
        Set<String> paths = pathsByNamespace.get(namespace);
        if (paths == null) {
            paths = new HashSet<>();
            pathsByNamespace.put(namespace, paths);
        }
        paths.add(path);
    }

    public boolean contains(String namespace, String path) {
        Set<String> paths = pathsByNamespace.get(namespace);
        return paths != null && paths.contains(path);
    }
}
