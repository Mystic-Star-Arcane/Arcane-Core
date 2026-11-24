package com.arcanecore.compat.startup;

import net.minecraft.item.ItemStack;

import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/** Reuses Farmer's Delight's registry scan only during its JEI registration. */
public final class JeiKnifeDisplayCache {
    private static final ThreadLocal<RegistrationSnapshotCache<Object, Object, ItemStack>> ACTIVE =
            new ThreadLocal<>();

    private JeiKnifeDisplayCache() { }

    public static void register(Runnable registration) {
        RegistrationSnapshotCache<Object, Object, ItemStack> previous = ACTIVE.get();
        ACTIVE.set(new RegistrationSnapshotCache<>(ItemStack::copy));
        try {
            registration.run();
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static List<ItemStack> get(Supplier<List<ItemStack>> enumerate) {
        RegistrationSnapshotCache<Object, Object, ItemStack> cache = ACTIVE.get();
        if (cache == null) return enumerate.get();
        // The original method returns an immutable list. Its stacks still need
        // separate copies because recipe wrappers and catalysts may modify them.
        return Collections.unmodifiableList(cache.get(null, null, enumerate));
    }
}
