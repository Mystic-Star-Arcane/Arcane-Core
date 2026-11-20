package xy177.farmersfuturedelight.core;

import net.minecraft.world.World;

/** Models the real FFD legacy decoration scope that otherwise masks negative blocks. */
public final class FFDHeightHooks {
    private static final ThreadLocal<Boolean> LEGACY = new ThreadLocal<>();

    public static int minY(World world) { return world.extended && !Boolean.TRUE.equals(LEGACY.get()) ? -64 : 0; }
    public static int maxYExclusive(World world) { return minY(world) < 0 ? 320 : 256; }
    public static WorldgenHeightScope enterLegacyWorldgenHeight() { return new WorldgenHeightScope(true); }
    public static WorldgenHeightScope enterExtendedWorldgenHeight() { return new WorldgenHeightScope(false); }

    public static final class WorldgenHeightScope implements AutoCloseable {
        private final Boolean previous = LEGACY.get();
        private boolean closed;

        private WorldgenHeightScope(boolean legacy) { LEGACY.set(legacy); }

        public void close() {
            if (closed) return;
            closed = true;
            if (previous == null) LEGACY.remove(); else LEGACY.set(previous);
        }
    }
}
