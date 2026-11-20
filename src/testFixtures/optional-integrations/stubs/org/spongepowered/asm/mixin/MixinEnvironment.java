package org.spongepowered.asm.mixin;

/** Side-only environment used by the isolated selector test. */
public final class MixinEnvironment {
    public enum Side { UNKNOWN, CLIENT, SERVER }
    public static Side side = Side.CLIENT;
    private static final MixinEnvironment INSTANCE = new MixinEnvironment();

    public static MixinEnvironment getCurrentEnvironment() {
        return INSTANCE;
    }

    public Side getSide() {
        return side;
    }
}
