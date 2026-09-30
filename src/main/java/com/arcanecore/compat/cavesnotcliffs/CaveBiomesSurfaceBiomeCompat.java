package com.arcanecore.compat.cavesnotcliffs;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

import java.util.BitSet;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Fast, non-recursive helpers for separating surface and underground biomes. */
public final class CaveBiomesSurfaceBiomeCompat {
    /** Caves-Not-Cliffs' fixed 1.18 surface sample layer. */
    public static final int SURFACE_SAMPLE_Y = 64;
    private static final int GENERATED_MIN_Y = -64;
    private static final int GENERATED_MAX_Y = 319;
    private static final int GENERATED_COLUMN_AREA = 16 * 16;
    private static final int GENERATED_HEIGHT = GENERATED_MAX_Y - GENERATED_MIN_Y + 1;
    private static final int[] SURFACE_BIOME_SEARCH_OFFSETS =
            new int[] {4, 8, 16, 32, 64, 128, 192};
    private static final ThreadLocal<GeneratedSurfaceColumn> GENERATED_SURFACE =
            new ThreadLocal<GeneratedSurfaceColumn>() {
                @Override
                protected GeneratedSurfaceColumn initialValue() {
                    return new GeneratedSurfaceColumn();
                }
            };

    private static final Map<Integer, Boolean> CAVE_BIOME_IDS =
            new ConcurrentHashMap<Integer, Boolean>();
    private static final Map<Class<?>, Method> NATIVE_BIOME_METHODS =
            new ConcurrentHashMap<Class<?>, Method>();
    private static final Map<Chunk, SurfaceBiomeCache> SURFACE_BIOME_CACHE =
            new WeakHashMap<Chunk, SurfaceBiomeCache>();

    private CaveBiomesSurfaceBiomeCompat() {
    }

    /** Starts the generation-local surface tracker for one Caves terrain column. */
    public static void beginGeneratedSurfaceColumn(int columnX, int columnZ) {
        GeneratedSurfaceColumn state = GENERATED_SURFACE.get();
        state.active = true;
        state.columnX = columnX;
        state.columnZ = columnZ;
        state.builder = null;
        state.solid.clear();
        java.util.Arrays.fill(state.highestSolid, GENERATED_MIN_Y - 1);
    }

    /**
     * Mirrors the final material writes made by TerrainColumn.Builder. Fluids are deliberately
     * excluded: an aquifer below an otherwise solid surface must not choose the surface biome.
     */
    public static void recordGeneratedMaterial(Object builder, int localX, int worldY,
            int localZ, int materialId) {
        GeneratedSurfaceColumn state = GENERATED_SURFACE.get();
        if (!state.active || builder == null || localX < 0 || localX >= 16
                || localZ < 0 || localZ >= 16 || worldY < GENERATED_MIN_Y
                || worldY > GENERATED_MAX_Y) {
            return;
        }
        if (state.builder == null) {
            state.builder = builder;
        } else if (state.builder != builder) {
            return;
        }
        int index = (worldY - GENERATED_MIN_Y) * GENERATED_COLUMN_AREA
                + localZ * 16 + localX;
        if (materialId == 0 || materialId == 2 || materialId == 3) {
            state.solid.clear(index);
            if (state.highestSolid[columnIndex(localX, localZ)] == worldY) {
                int replacement = worldY - 1;
                while (replacement >= GENERATED_MIN_Y
                        && !state.solid.get(materialIndex(localX, replacement, localZ))) {
                    replacement--;
                }
                state.highestSolid[columnIndex(localX, localZ)] = replacement;
            }
        } else {
            state.solid.set(index);
            int column = columnIndex(localX, localZ);
            if (worldY > state.highestSolid[column]) {
                state.highestSolid[column] = worldY;
            }
        }
    }

    private static int columnIndex(int localX, int localZ) {
        return localZ * 16 + localX;
    }

    private static int materialIndex(int localX, int worldY, int localZ) {
        return (worldY - GENERATED_MIN_Y) * GENERATED_COLUMN_AREA
                + columnIndex(localX, localZ);
    }

    /** Returns the highest final solid block for the currently generated column. */
    public static int correctedGeneratedSurfaceY(int blockX, int originalY, int blockZ) {
        GeneratedSurfaceColumn state = GENERATED_SURFACE.get();
        if (!state.active || state.builder == null
                || (blockX >> 4) != state.columnX || (blockZ >> 4) != state.columnZ) {
            return originalY;
        }
        int highest = state.highestSolid[columnIndex(blockX & 15, blockZ & 15)];
        if (highest < GENERATED_MIN_Y) {
            return originalY;
        }
        return highest;
    }

    /** Ends tracking after the immutable terrain column has been built. */
    public static void endGeneratedSurfaceColumn() {
        GENERATED_SURFACE.remove();
    }

    public static boolean isSurfacePosition(Chunk chunk, BlockPos pos) {
        if (chunk == null || pos == null) {
            return false;
        }
        int surfaceY = chunk.getHeightValue(pos.getX() & 15, pos.getZ() & 15);
        return isReliableSurfaceHeight(surfaceY)
                && pos.getY() >= surfaceY - 1;
    }

    /**
     * Surface protection is deliberately limited to completed terrain. During
     * terrain generation a height value can still be zero; treating that
     * transient value as the surface feeds the guard back into generation and
     * produces mixed Swamp/Forest/Cherry columns.
     */
    public static boolean isSurfacePosition(World world, Chunk chunk, BlockPos pos) {
        return world != null && chunk != null && pos != null
                && isSurfacePosition(chunk, pos);
    }

    public static boolean isSurfacePositionIfLoaded(IChunkProvider provider,
            BlockPos pos) {
        if (provider == null || pos == null) {
            return false;
        }
        Chunk chunk = provider.getLoadedChunk(pos.getX() >> 4,
                pos.getZ() >> 4);
        return chunk != null && isSurfacePosition(chunk, pos);
    }

    /**
     * Fast path used by biome-query mixins. It avoids allocating a BlockPos on
     * every color/biome lookup and never forces a chunk to load.
     */
    public static boolean isSurfacePositionIfLoaded(World world, int x, int y, int z) {
        if (world == null || world.getChunkProvider() == null) {
            return false;
        }
        Chunk chunk = world.getChunkProvider().getLoadedChunk(x >> 4, z >> 4);
        if (chunk == null) {
            return false;
        }
        int surfaceY = chunk.getHeightValue(x & 15, z & 15);
        return isReliableSurfaceHeight(surfaceY) && y >= surfaceY - 1;
    }

    /**
     * Caves-Not-Cliffs queries the biome while its generated chunk is still
     * between terrain and population. isTerrainPopulated() is therefore false
     * even though the height map and projected surface biome are already valid.
     * A height at/below the configured build floor is still the ungenerated
     * Chunk default and must not be treated as a surface.
     */
    private static boolean isReliableSurfaceHeight(int surfaceY) {
        return surfaceY > net.celestiald.cavebiomes.api.WorldHeightAPI.getMinY();
    }

    /** True only for Caves-Not-Cliffs' two underground projections. */
    public static boolean isVirtualCaveBiome(Biome biome) {
        if (biome == null) {
            return false;
        }
        int id = Biome.getIdForBiome(biome);
        Boolean cached = CAVE_BIOME_IDS.get(id);
        if (cached != null) {
            return cached.booleanValue();
        }
        ResourceLocation key = Biome.REGISTRY.getNameForObject(biome);
        String domain = key == null ? "" : key.getResourceDomain().toLowerCase(Locale.ROOT);
        String path = key == null ? "" : key.getResourcePath().toLowerCase(Locale.ROOT);
        boolean exactName = "lush_caves".equals(path)
                || "dripstone_caves".equals(path);
        boolean cavesNamespaceName = ("cavesnotcliffs".equals(domain)
                || "cavebiomes".equals(domain))
                && path.contains("cave")
                && (path.contains("lush") || path.contains("dripstone"));
        boolean result = exactName || cavesNamespaceName;
        CAVE_BIOME_IDS.put(id, Boolean.valueOf(result));
        return result;
    }

    /**
     * Returns the native biome used for a generated surface cell.
     *
     * <p>The terrain generator asks the 3-D biome manager at the solid
     * surface height. That height is not a valid 2-D surface climate sample:
     * the 1.18 underground parameter range can win at exactly that Y. Keep
     * the original query, but if it returns an underground native entry,
     * search the nearest vertical samples for the corresponding surface
     * entry. This method is called only for the 256 surface cells while a
     * terrain column is being generated, never from ordinary block queries.</p>
     */
    public static Object resolveNativeSurfaceBiome(Object biomeManager,
            int blockX, int surfaceY, int blockZ) {
        if (biomeManager == null) {
            return null;
        }
        // Match the two-dimensional surface projection first. Sampling the
        // generated surface height unconditionally mixes the depth axis into
        // the surface array, while accepting a vertical cave result at y=64
        // lets the fallback search select an unrelated ocean or desert cell.
        Object surface = invokeNativeBiome(biomeManager, blockX, SURFACE_SAMPLE_Y, blockZ);
        if (surface != null && !isNativeUndergroundBiome(surface)) {
            return surface;
        }

        // If the fixed band is occupied by a vertical cave biome, the actual
        // generated top is the next authoritative sample. In the normal case
        // this is one extra lookup and prevents the old ocean/desert leak.
        Object generatedSurface = invokeNativeBiome(biomeManager, blockX, surfaceY, blockZ);
        if (generatedSurface != null && !isNativeUndergroundBiome(generatedSurface)) {
            return generatedSurface;
        }

        // Only use a nearby vertical sample when both authoritative samples
        // are cave entries. Search around the generated surface, not around
        // y=64, so a fallback cannot jump into a different climate column.
        if (generatedSurface != null) {
            for (int offset : SURFACE_BIOME_SEARCH_OFFSETS) {
                int above = surfaceY + offset;
                if (above >= GENERATED_MIN_Y && above <= GENERATED_MAX_Y) {
                    Object candidate = invokeNativeBiome(biomeManager, blockX, above, blockZ);
                    if (candidate != null && !isNativeUndergroundBiome(candidate)) {
                        return candidate;
                    }
                }
                int below = surfaceY - offset;
                if (below >= GENERATED_MIN_Y && below <= GENERATED_MAX_Y) {
                    Object candidate = invokeNativeBiome(biomeManager, blockX, below, blockZ);
                    if (candidate != null && !isNativeUndergroundBiome(candidate)) {
                        return candidate;
                    }
                }
            }
        }
        // Never replace a valid native result with null after reflection or
        // a provider boundary failed. The caller can still keep this native
        // entry; returning null here can crash when it calls ordinal().
        return generatedSurface != null ? generatedSurface : surface;
    }

    private static Object invokeNativeBiome(Object biomeManager,
            int blockX, int blockY, int blockZ) {
        try {
            Class<?> type = biomeManager.getClass();
            Method method = NATIVE_BIOME_METHODS.get(type);
            if (method == null) {
                method = findNativeBiomeMethod(type);
                if (method == null) {
                    return null;
                }
                method.setAccessible(true);
                Method previous = NATIVE_BIOME_METHODS.putIfAbsent(type, method);
                if (previous != null) {
                    method = previous;
                }
            }
            return method.invoke(biomeManager, blockX, blockY, blockZ);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Method findNativeBiomeMethod(Class<?> type) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredMethod("getBiome", int.class, int.class, int.class);
            } catch (NoSuchMethodException ignored) {
                // The method may be declared by a superclass in another build.
            }
        }
        return null;
    }

    private static boolean isNativeUndergroundBiome(Object biome) {
        if (!(biome instanceof Enum<?>)) {
            return false;
        }
        String name = ((Enum<?>) biome).name();
        return "LUSH_CAVES".equals(name) || "DRIPSTONE_CAVES".equals(name);
    }

    /**
     * Reads the completed chunk's two-dimensional biome array without asking
     * a provider for y=0. The latter is a vertical Caves-Not-Cliffs query and
     * can replace a valid Cherry or Magical Forest surface overlay with an
     * unrelated vanilla biome.
     */
    public static Biome getStoredSurfaceBiome(World world, int x, int z) {
        return getCanonicalSurfaceBiome(world, x, z);
    }

    /**
     * Returns the authoritative two-dimensional surface biome for a loaded
     * column. The chunk's completed two-dimensional projection is checked
     * first because the native provider is vertical and can sample an
     * underground quart during a surface query.
     */
    public static Biome getCanonicalSurfaceBiome(World world, int x, int z) {
        if (world == null || world.getChunkProvider() == null) {
            return null;
        }
        Chunk chunk = world.getChunkProvider().getLoadedChunk(x >> 4, z >> 4);
        if (chunk == null) {
            return null;
        }
        int localX = x & 15;
        int localZ = z & 15;
        if (!isReliableSurfaceHeight(chunk.getHeightValue(localX, localZ))) {
            return null;
        }

        int index = localZ * 16 + localX;
        SurfaceBiomeCache cache;
        synchronized (SURFACE_BIOME_CACHE) {
            cache = SURFACE_BIOME_CACHE.get(chunk);
            if (cache == null) {
                cache = new SurfaceBiomeCache();
                SURFACE_BIOME_CACHE.put(chunk, cache);
            }
            if (cache.resolved[index]) {
                return cache.biomes[index];
            }
        }

        Biome authoritative = resolveCanonicalSurfaceBiome(world, chunk, x, z,
                localX, localZ);
        if (authoritative != null) {
            synchronized (SURFACE_BIOME_CACHE) {
                cache.biomes[index] = authoritative;
                cache.resolved[index] = true;
            }
        }
        return authoritative;
    }

    private static Biome resolveCanonicalSurfaceBiome(World world, Chunk chunk,
            int x, int z, int localX, int localZ) {
        // The final 2-D array is the cheapest and most authoritative result
        // after Chunk generation. It also preserves modded surface biomes.
        Biome stored = ReidBiomeCompat.biomeAt(chunk, localX, localZ);
        if (stored != null && !ReidBiomeCompat.isErrorBiome(stored)
                && !isVirtualCaveBiome(stored)) {
            return stored;
        }

        // Caves' TerrainColumn.surfaceBiomeId is the source used to build the
        // terrain and is therefore the only value that cannot have been
        // polluted by a vertical biome lookup. Prefer it over storage written
        // by compatibility layers or a provider query at an arbitrary Y.
        Biome nativeSurface = CavesNotCliffsNativeProjectionCompat
                .registeredSurfaceBiomeAt(world, x, z);
        Biome projected = CavesNotCliffsNativeProjectionCompat
                .projectSurfaceBiome(nativeSurface);
        if (projected != null && !isVirtualCaveBiome(projected)) {
            return projected;
        }
        if (nativeSurface != null && !ReidBiomeCompat.isErrorBiome(nativeSurface)
                && !isVirtualCaveBiome(nativeSurface)) {
            return nativeSurface;
        }

        try {
            int surfaceY = Math.max(GENERATED_MIN_Y,
                    Math.min(GENERATED_MAX_Y, chunk.getHeightValue(localX, localZ) - 1));
            Biome base = world.getBiomeProvider().getBiome(
                    new BlockPos(x, surfaceY, z));
            if (base != null && !ReidBiomeCompat.isErrorBiome(base)
                    && !isVirtualCaveBiome(base)) {
                return base;
            }
        } catch (Throwable ignored) {
            // The provider may be unavailable during the early generation pass.
        }
        return null;
    }

    /**
     * Same repair without asking the world/provider for the chunk. This is
     * used by the Chunk#getBiome path, which is also used directly by biome
     * color helpers on the client.
     */
    public static Biome recoverSurfaceBiome(Chunk chunk, int x, int z,
            Biome resolved) {
        if (resolved != null && !ReidBiomeCompat.isErrorBiome(resolved)
                && !isVirtualCaveBiome(resolved)) {
            return resolved;
        }
        if (chunk == null
                || !isReliableSurfaceHeight(chunk.getHeightValue(x & 15, z & 15))) {
            return resolved;
        }

        // The chunk's stored biome array is the authoritative 2-D surface
        // projection. Do not retain a vertical cave biome merely because it
        // happened to be returned by Chunk#getBiome at the same x/z column.
        Biome stored = ReidBiomeCompat.biomeAt(chunk, x & 15, z & 15);
        if (stored != null && !ReidBiomeCompat.isErrorBiome(stored)
                && !isVirtualCaveBiome(stored)) {
            return stored;
        }
        return resolved;
    }

    /**
     * Repairs only a leaked Lush/Dripstone result. A non-cave fallback is
     * authoritative and is deliberately preserved, including modded surface
     * overlays such as Magical Forest and Cherry Forest. No provider lookup
     * is performed here: it is both recursive in the hot path and can return
     * an unrelated y=0 biome.
     */
    public static Biome recoverSurfaceBiome(World world, int x, int y, int z,
            Biome resolved, Biome fallback) {
        // A normal result is already authoritative. In particular, do not
        // re-read the projected array for every ordinary surface query.
        if (resolved != null && !ReidBiomeCompat.isErrorBiome(resolved)
                && !isVirtualCaveBiome(resolved)) {
            return resolved;
        }
        // A non-vertical fallback is sufficient to stop a leaked cave biome;
        // callers that need the final extended surface id repair it at the
        // Chunk/World boundary after this fast path.
        if (fallback != null && !ReidBiomeCompat.isErrorBiome(fallback)
                && !isVirtualCaveBiome(fallback)) {
            return fallback;
        }

        // Surface colour/decorate queries must use the stored surface
        // projection, regardless of which vertical layer answered first.
        if (world != null && (y == 0 || isSurfacePositionIfLoaded(world, x, y, z))) {
            Biome stored = getStoredSurfaceBiome(world, x, z);
            if (stored != null && !ReidBiomeCompat.isErrorBiome(stored)
                    && !isVirtualCaveBiome(stored)) {
                return stored;
            }
        }
        if (ReidBiomeCompat.isErrorBiome(resolved)) {
            if (world != null && (y == 0 || isSurfacePositionIfLoaded(world, x, y, z))) {
                Biome stored = getStoredSurfaceBiome(world, x, z);
                if (stored != null && !ReidBiomeCompat.isErrorBiome(stored)) {
                    resolved = stored;
                }
            }
        }
        if (!isVirtualCaveBiome(resolved)) {
            return resolved;
        }
        if (fallback != null && !isVirtualCaveBiome(fallback)) {
            return fallback;
        }
        Biome stored = getStoredSurfaceBiome(world, x, z);
        if (stored != null && !isVirtualCaveBiome(stored)) {
            return stored;
        }
        return resolved;
    }

    private static final class GeneratedSurfaceColumn {
        private boolean active;
        private int columnX;
        private int columnZ;
        private Object builder;
        private final BitSet solid = new BitSet(GENERATED_COLUMN_AREA * GENERATED_HEIGHT);
        private final int[] highestSolid = new int[GENERATED_COLUMN_AREA];

        private GeneratedSurfaceColumn() {
            java.util.Arrays.fill(highestSolid, GENERATED_MIN_Y - 1);
        }
    }

    private static final class SurfaceBiomeCache {
        private final Biome[] biomes = new Biome[256];
        private final boolean[] resolved = new boolean[256];
    }
}
