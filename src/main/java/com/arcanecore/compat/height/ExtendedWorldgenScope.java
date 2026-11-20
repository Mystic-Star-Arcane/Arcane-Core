package com.arcanecore.compat.height;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.launchwrapper.Launch;

/** Temporarily opts an adapted decorator into FFD's full height, restoring its caller's scope. */
public final class ExtendedWorldgenScope {
    private static final AutoCloseable NOOP = () -> { };
    private static final MethodHandle ENTER = resolve();

    private ExtendedWorldgenScope() {
    }

    public static AutoCloseable enter() {
        if (ENTER == null) return NOOP;
        try {
            return (AutoCloseable) ENTER.invokeExact();
        } catch (Throwable error) {
            throw new IllegalStateException("Could not enter FFD extended world generation", error);
        }
    }

    private static MethodHandle resolve() {
        ClassLoader loader = Launch.classLoader != null
                ? Launch.classLoader : ExtendedWorldgenScope.class.getClassLoader();
        if (!HeightBackend.hasResource(loader, HeightBackend.FFD_HEIGHT_HOOKS)) return null;
        try {
            Class<?> hooks = Class.forName("xy177.farmersfuturedelight.core.FFDHeightHooks", false, loader);
            return MethodHandles.publicLookup().unreflect(hooks.getMethod("enterExtendedWorldgenHeight"))
                    .asType(MethodType.methodType(AutoCloseable.class));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not initialize FFD extended world generation", error);
        }
    }
}
