package com.arcanecore.compat.startup;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** A failed resource parse stays failed until the resource manager reloads. */
public final class ReloadFailureCache<K> {
    private final ConcurrentMap<K, IOException> failures = new ConcurrentHashMap<>();

    public IOException find(K resource) {
        return failures.get(resource);
    }

    public IOException remember(K resource, IOException failure) {
        IOException previous = failures.putIfAbsent(resource, failure);
        return previous == null ? failure : previous;
    }

    public void invalidate() {
        failures.clear();
    }
}
