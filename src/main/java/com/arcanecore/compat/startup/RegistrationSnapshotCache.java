package com.arcanecore.compat.startup;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/** Snapshots an enumeration for one registration call, with independent results. */
public final class RegistrationSnapshotCache<K, C, V> {
    private final Map<K, Map<C, List<V>>> snapshots = new IdentityHashMap<>();
    private final Function<V, V> copy;

    public RegistrationSnapshotCache(Function<V, V> copy) {
        this.copy = copy;
    }

    public List<V> get(K key, C context, Supplier<List<V>> enumerate) {
        Map<C, List<V>> contexts = snapshots.get(key);
        if (contexts == null) {
            contexts = new IdentityHashMap<>();
            snapshots.put(key, contexts);
        }
        List<V> snapshot = contexts.get(context);
        if (snapshot == null) {
            List<V> firstResult = enumerate.get();
            contexts.put(context, copy(firstResult));
            return firstResult;
        }
        return copy(snapshot);
    }

    private List<V> copy(List<V> source) {
        List<V> result = new ArrayList<>(source.size());
        for (V value : source) result.add(copy.apply(value));
        return result;
    }
}
