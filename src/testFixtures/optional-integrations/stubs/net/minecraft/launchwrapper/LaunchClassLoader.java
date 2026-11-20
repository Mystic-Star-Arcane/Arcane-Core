package net.minecraft.launchwrapper;

/** Provides the field descriptor expected by the compiled Mixin plugin. */
public final class LaunchClassLoader extends ClassLoader {
    public LaunchClassLoader(ClassLoader parent) {
        super(parent);
    }
}
