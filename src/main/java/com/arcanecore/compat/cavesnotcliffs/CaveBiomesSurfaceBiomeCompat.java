package com.arcanecore.compat.cavesnotcliffs;

import com.arcanecore.compat.height.WorldHeightCompat;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

import java.lang.ref.WeakReference;
import java.util.BitSet;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Fast, non-recursive helpers for separating surface and underground biomes. */
public final class CaveBiomesSurfaceBiomeCompat {
    /** Legacy anchor retained for callers compiled against the previous bridge. */
    public static final int SURFACE_SAMPLE_Y = 64;
    /** Safe climate plane above the Caves-Not-Cliffs underground depth band. */
    public static final int SURFACE_CLIMATE_Y = 192;
    private static final int GENERATED_MIN_Y = -64;
    private static final int GENERATED_MAX_Y = 319;
    private static final int GENERATED_COLUMN_AREA = 16 * 16;
    private static final int GENERATED_HEIGHT = GENERATED_MAX_Y - GENERATED_MIN_Y + 1;
    private static final String CAVES_CLIMATE_SAMPLER =
            "net.celestiald.cavesnotcliffs.worldgen.v118.V118ClimateSampler";
    private static final int SURFACE_VOTE_RADIUS = 4;
    private static final int SURFACE_CACHE_BITS = 12;
    private static final int SURFACE_CACHE_SIZE = 1 << SURFACE_CACHE_BITS;
    private static final int SURFACE_CACHE_MASK = SURFACE_CACHE_SIZE - 1;
    private static final ThreadLocal<GeneratedSurfaceColumn> GENERATED_SURFACE =
            new ThreadLocal<GeneratedSurfaceColumn>() {
                @Override
                protected GeneratedSurfaceColumn initialValue() {
                    return new GeneratedSurfaceColumn();
                }
            };
    private static final ThreadLocal<SurfaceVoteCache> SURFACE_VOTE_CACHE =
            new ThreadLocal<SurfaceVoteCache>() {
                @Override
                protected SurfaceVoteCache initialValue() {
                    return new SurfaceVoteCache();
                }
            };
    private static final ThreadLocal<SurfaceVoteAccumulator> SURFACE_VOTES =
            new ThreadLocal<SurfaceVoteAccumulator>() {
                @Override
                protected SurfaceVoteAccumulator initialValue() {
                    return new SurfaceVoteAccumulator();
                }
            };

    private static final Map<Integer, Boolean> CAVE_BIOME_IDS =
            new ConcurrentHashMap<Integer, Boolean>();
    private static final Map<Class<?>, Method> NATIVE_BIOME_METHODS =
            new ConcurrentHashMap<Class<?>, Method>();
    private static final Map<Class<?>, Method> NATIVE_QUART_METHODS =
            new ConcurrentHashMap<Class<?>, Method>();
    private static final Map<Class<?>, NativeSurfaceSamplerAccess>
            NATIVE_SURFACE_SAMPLER_ACCESS =
            new ConcurrentHashMap<Class<?>, NativeSurfaceSamplerAccess>();
    private static volatile NativeSurfaceClimateAccess NATIVE_SURFACE_CLIMATE_ACCESS;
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
        return isReliableSurfaceHeight(chunk, surfaceY)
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
        return isReliableSurfaceHeight(chunk, surfaceY) && y >= surfaceY - 1;
    }

    /**
     * Caves-Not-Cliffs queries the biome while its generated chunk is still
     * between terrain and population. isTerrainPopulated() is therefore false
     * even though the height map and projected surface biome are already valid.
     * A height at/below the configured build floor is still the ungenerated
     * Chunk default and must not be treated as a surface.
     */
    private static boolean isReliableSurfaceHeight(Chunk chunk, int surfaceY) {
        return surfaceY > WorldHeightCompat.minY(chunk.getWorld());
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

    /** Resolves the surface climate without allowing the vertical cave depth band to win. */
    public static Object resolveNativeSurfaceBiome(Object biomeManager,
            int blockX, int surfaceY, int blockZ) {
        if (biomeManager == null) {
            return null;
        }
        /*
         * Y=64 is not a guaranteed surface layer in Caves-Not-Cliffs: its
         * vertical climate bands can contain Lush/Dripstone at that height.
         * Resolve the horizontal climate from a depth-zero table and vote over
         * the local 3x3 sample instead of trusting one three-dimensional
         * Voronoi cell. The vote also prevents a single cave-band corner from
         * changing an entire terrain column to an ocean, beach, or desert.
         */
        int climateY = surfaceClimateY(surfaceY);
        Object surfaceBiome = resolveNativeSurfaceBiomeVote(
                biomeManager, blockX, climateY, blockZ);
        if (surfaceBiome != null && !isNativeUndergroundBiome(surfaceBiome)) {
            return surfaceBiome;
        }

        // Keep an older Caves build usable if its private climate layout is
        // unavailable to the reflective bridge. This is only a compatibility
        // fallback and can never return an underground candidate.
        Object center = invokeNativeBiome(
                biomeManager, blockX, climateY, blockZ);
        if (center != null && !isNativeUndergroundBiome(center)) {
            return center;
        }

        // Private Caves layouts may change; never let a cave biome leak into the
        // surface ID even when neither the center nor its neighborhood resolves.
        return nativeBiomeValue("PLAINS");
    }

    /**
     * Returns the exact terrain sample height. The depth climate axis is
     * replaced with zero by {@link NativeSurfaceClimateAccess}; moving the
     * sample to an arbitrary high plane changes the other climate axes and can
     * select a different surface biome. In particular, Y=64 is valid here:
     * only its underground depth result is invalid for a surface projection.
     */
    public static int surfaceClimateY(int surfaceY) {
        if (surfaceY < GENERATED_MIN_Y || surfaceY > GENERATED_MAX_Y) {
            return SURFACE_SAMPLE_Y;
        }
        return surfaceY;
    }

    /**
     * Resolves a direct quart climate sample for a surface-only provider call.
     * V118BiomeProvider#getBiomesForGeneration bypasses V118BiomeManager and
     * calls V118ClimateSampler#resolveQuart directly, so the manager bridge
     * above cannot protect that path by itself.
     */
    public static Object resolveNativeSurfaceBiomeFromSampler(Object sampler,
            int quartX, int quartY, int quartZ) {
        if (sampler == null) {
            return null;
        }
        try {
            Class<?> samplerType = sampler.getClass();
            NativeSurfaceSamplerAccess access = NATIVE_SURFACE_SAMPLER_ACCESS
                    .get(samplerType);
            if (access == null) {
                access = new NativeSurfaceSamplerAccess(sampler);
                NativeSurfaceSamplerAccess previous = NATIVE_SURFACE_SAMPLER_ACCESS
                        .putIfAbsent(samplerType, access);
                if (previous != null) {
                    access = previous;
                }
            }
            Object result = access.resolve(sampler, quartX, quartY, quartZ);
            if (result != null && !isNativeUndergroundBiome(result)) {
                return result;
            }
        } catch (Throwable ignored) {
            // Fall through to the original quart resolver for older Caves builds.
        }
        Object original = invokeNativeQuart(sampler, quartX, quartY, quartZ);
        return isNativeUndergroundBiome(original) ? nativeBiomeValue("PLAINS") : original;
    }

    private static Object invokeNativeQuart(Object sampler, int quartX,
            int quartY, int quartZ) {
        try {
            Class<?> type = sampler.getClass();
            Method method = NATIVE_QUART_METHODS.get(type);
            if (method == null) {
                method = type.getDeclaredMethod("resolveQuart", int.class,
                        int.class, int.class);
                method.setAccessible(true);
                Method previous = NATIVE_QUART_METHODS.putIfAbsent(type, method);
                if (previous != null) {
                    method = previous;
                }
            }
            return method.invoke(sampler, quartX, quartY, quartZ);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object resolveNativeSurfaceBiomeVote(Object biomeManager,
            int blockX, int climateY, int blockZ) {
        NativeSurfaceClimateAccess access;
        try {
            access = getNativeSurfaceClimateAccess(biomeManager);
        } catch (Throwable ignored) {
            return null;
        }
        if (access == null) {
            return null;
        }

        SurfaceVoteCache cache = SURFACE_VOTE_CACHE.get();
        long key = surfaceCacheKey(blockX, climateY, blockZ);
        int slot = surfaceCacheSlot(key);
        WeakReference<Object> owner = cache.voteOwners[slot];
        if (owner != null && owner.get() == biomeManager
                && cache.voteKeys[slot] == key && cache.voteResolved[slot]) {
            return cache.voteValues[slot];
        }

        SurfaceVoteAccumulator votes = SURFACE_VOTES.get();
        votes.clear();

        // Add the center first so a tie remains stable at the queried column.
        votes.add(resolveNativeSurfaceSample(biomeManager, access,
                cache, blockX, climateY, blockZ));
        for (int offsetX = -SURFACE_VOTE_RADIUS;
                offsetX <= SURFACE_VOTE_RADIUS; offsetX += SURFACE_VOTE_RADIUS) {
            for (int offsetZ = -SURFACE_VOTE_RADIUS;
                    offsetZ <= SURFACE_VOTE_RADIUS; offsetZ += SURFACE_VOTE_RADIUS) {
                if (offsetX == 0 && offsetZ == 0) {
                    continue;
                }
                votes.add(resolveNativeSurfaceSample(biomeManager, access,
                        cache, blockX + offsetX, climateY, blockZ + offsetZ));
            }
        }

        Object result = votes.best;
        cache.voteKeys[slot] = key;
        cache.voteOwners[slot] = new WeakReference<Object>(biomeManager);
        cache.voteValues[slot] = result;
        cache.voteResolved[slot] = true;
        return result;
    }

    private static Object resolveNativeSurfaceSample(Object biomeManager,
            NativeSurfaceClimateAccess access, SurfaceVoteCache cache,
            int blockX, int climateY, int blockZ) {
        long key = surfaceCacheKey(blockX, climateY, blockZ);
        int slot = surfaceCacheSlot(key);
        WeakReference<Object> owner = cache.sampleOwners[slot];
        if (owner != null && owner.get() == biomeManager
                && cache.sampleKeys[slot] == key && cache.sampleResolved[slot]) {
            return cache.sampleValues[slot];
        }

        Object result = null;
        try {
            // The climate point's depth is explicitly replaced with zero by
            // NativeSurfaceClimateAccess. The high Y also keeps the 3-D
            // Voronoi corner out of a cave band; Y=64 is never used here.
            result = access.resolveSurfaceBiome(biomeManager,
                    blockX, climateY, blockZ);
        } catch (Throwable ignored) {
            // The caller will use the old native fallback if this bridge is
            // unavailable in a particular Caves build.
        }
        cache.sampleKeys[slot] = key;
        cache.sampleOwners[slot] = new WeakReference<Object>(biomeManager);
        cache.sampleValues[slot] = result;
        cache.sampleResolved[slot] = true;
        return result;
    }

    private static long surfaceCacheKey(int blockX, int climateY, int blockZ) {
        return (((long) blockX & 0x03ffffffL) << 36)
                | (((long) blockZ & 0x03ffffffL) << 10)
                | ((long) (climateY + 64) & 0x03ffL);
    }

    private static int surfaceCacheSlot(long key) {
        long hash = key * -7046029254386353131L;
        hash ^= hash >>> 33;
        hash *= -49064778989728563L;
        hash ^= hash >>> 29;
        return ((int) hash) & SURFACE_CACHE_MASK;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Object nativeBiomeValue(String name) {
        try {
            Class<?> type = Class.forName(
                    "net.celestiald.cavesnotcliffs.worldgen.v118.V118Biome");
            return Enum.valueOf((Class) type, name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static NativeSurfaceClimateAccess getNativeSurfaceClimateAccess(Object biomeManager)
            throws ReflectiveOperationException {
        NativeSurfaceClimateAccess access = NATIVE_SURFACE_CLIMATE_ACCESS;
        if (access != null && access.managerType == biomeManager.getClass()) {
            return access;
        }
        synchronized (CaveBiomesSurfaceBiomeCompat.class) {
            access = NATIVE_SURFACE_CLIMATE_ACCESS;
            if (access == null || access.managerType != biomeManager.getClass()) {
                access = new NativeSurfaceClimateAccess(biomeManager);
                NATIVE_SURFACE_CLIMATE_ACCESS = access;
            }
        }
        return access;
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

    /** Cached reflective bridge to Caves' quart climate sampler and surface-only index. */
    private static final class NativeSurfaceClimateAccess {
        private final Class<?> managerType;
        private final Field managerSource;
        private final Field managerSeed;
        private final Field capturedSampler;
        private final Field samplerBiomeTable;
        private final Method samplerSampleQuart;
        private final Method biomeTableEntries;
        private final Method entryValue;
        private final Constructor<?> targetPointConstructor;
        private final Method targetTemperature;
        private final Method targetHumidity;
        private final Method targetContinentalness;
        private final Method targetErosion;
        private final Method targetWeirdness;
        private final Constructor<?> parameterListConstructor;
        private final Method parameterListFindValue;
        private volatile Object surfaceBiomeIndex;

        private NativeSurfaceClimateAccess(Object biomeManager)
                throws ReflectiveOperationException {
            managerType = biomeManager.getClass();
            managerSource = accessibleField(managerType, "source");
            managerSeed = accessibleField(managerType, "biomeZoomSeed");

            ClassLoader loader = managerType.getClassLoader();
            Class<?> samplerType = Class.forName(CAVES_CLIMATE_SAMPLER, false, loader);
            Object source = managerSource.get(biomeManager);
            capturedSampler = capturedField(source.getClass(), samplerType);
            samplerBiomeTable = accessibleField(samplerType, "biomeTable");
            samplerSampleQuart = samplerType.getDeclaredMethod(
                    "sampleQuart", int.class, int.class, int.class);
            samplerSampleQuart.setAccessible(true);

            Class<?> biomeTableType = samplerBiomeTable.getType();
            biomeTableEntries = biomeTableType.getDeclaredMethod("entries");
            biomeTableEntries.setAccessible(true);

            Class<?> targetPointType = samplerSampleQuart.getReturnType();
            targetPointConstructor = targetPointType.getConstructor(long.class, long.class,
                    long.class, long.class, long.class, long.class);
            targetTemperature = targetPointType.getMethod("temperature");
            targetHumidity = targetPointType.getMethod("humidity");
            targetContinentalness = targetPointType.getMethod("continentalness");
            targetErosion = targetPointType.getMethod("erosion");
            targetWeirdness = targetPointType.getMethod("weirdness");

            Field parameterListField = accessibleField(biomeTableType, "parameters");
            Class<?> parameterListType = parameterListField.getType();
            parameterListConstructor = parameterListType.getConstructor(List.class);
            parameterListFindValue = parameterListType.getMethod("findValue", targetPointType);

            Class<?> entryType = Class.forName(
                    "net.celestiald.cavesnotcliffs.worldgen.v118.Climate$Entry", false, loader);
            entryValue = entryType.getMethod("value");
        }

        private Object resolveSurfaceBiome(Object biomeManager,
                int blockX, int blockY, int blockZ) throws ReflectiveOperationException {
            Object source = managerSource.get(biomeManager);
            Object sampler = capturedSampler.get(source);
            long seed = managerSeed.getLong(biomeManager);
            int shiftedX = blockX - 2;
            int shiftedY = blockY - 2;
            int shiftedZ = blockZ - 2;
            int quartX = shiftedX >> 2;
            int quartY = shiftedY >> 2;
            int quartZ = shiftedZ >> 2;
            int nearest = nearestCorner(seed, blockX, blockY, blockZ);
            Object sampledTarget = samplerSampleQuart.invoke(sampler,
                    quartX + (((nearest & 4) == 0) ? 0 : 1),
                    quartY + (((nearest & 2) == 0) ? 0 : 1),
                    quartZ + (((nearest & 1) == 0) ? 0 : 1));
            Object surfaceTarget = targetPointConstructor.newInstance(
                    ((Long) targetTemperature.invoke(sampledTarget)).longValue(),
                    ((Long) targetHumidity.invoke(sampledTarget)).longValue(),
                    ((Long) targetContinentalness.invoke(sampledTarget)).longValue(),
                    ((Long) targetErosion.invoke(sampledTarget)).longValue(),
                    0L,
                    ((Long) targetWeirdness.invoke(sampledTarget)).longValue());
            return parameterListFindValue.invoke(getSurfaceBiomeIndex(sampler), surfaceTarget);
        }

        private Object getSurfaceBiomeIndex(Object sampler) throws ReflectiveOperationException {
            Object index = surfaceBiomeIndex;
            if (index != null) {
                return index;
            }
            synchronized (this) {
                index = surfaceBiomeIndex;
                if (index == null) {
                    Object biomeTable = samplerBiomeTable.get(sampler);
                    List<?> entries = (List<?>) biomeTableEntries.invoke(biomeTable);
                    List<Object> surfaceEntries = new ArrayList<Object>(entries.size());
                    for (Object entry : entries) {
                        if (!isNativeUndergroundBiome(entryValue.invoke(entry))) {
                            surfaceEntries.add(entry);
                        }
                    }
                    if (surfaceEntries.isEmpty()) {
                        return null;
                    }
                    index = parameterListConstructor.newInstance(surfaceEntries);
                    surfaceBiomeIndex = index;
                }
            }
            return index;
        }

        private static Field capturedField(Class<?> sourceType, Class<?> capturedType)
                throws NoSuchFieldException {
            for (Class<?> current = sourceType; current != null; current = current.getSuperclass()) {
                for (Field field : current.getDeclaredFields()) {
                    if (field.getType() == capturedType) {
                        field.setAccessible(true);
                        return field;
                    }
                }
            }
            throw new NoSuchFieldException("No captured climate sampler in " + sourceType);
        }

        private static Field accessibleField(Class<?> owner, String name)
                throws NoSuchFieldException {
            for (Class<?> current = owner; current != null; current = current.getSuperclass()) {
                try {
                    Field field = current.getDeclaredField(name);
                    field.setAccessible(true);
                    return field;
                } catch (NoSuchFieldException ignored) {
                    // Try the superclass in case Caves moves this state up its hierarchy.
                }
            }
            throw new NoSuchFieldException(owner.getName() + "." + name);
        }

        private static int nearestCorner(long seed, int blockX, int blockY, int blockZ) {
            int shiftedX = blockX - 2;
            int shiftedY = blockY - 2;
            int shiftedZ = blockZ - 2;
            int quartX = shiftedX >> 2;
            int quartY = shiftedY >> 2;
            int quartZ = shiftedZ >> 2;
            double fractionX = (shiftedX & 3) / 4.0D;
            double fractionY = (shiftedY & 3) / 4.0D;
            double fractionZ = (shiftedZ & 3) / 4.0D;
            int nearest = 0;
            double nearestDistance = Double.POSITIVE_INFINITY;
            for (int corner = 0; corner < 8; ++corner) {
                boolean lowerX = (corner & 4) == 0;
                boolean lowerY = (corner & 2) == 0;
                boolean lowerZ = (corner & 1) == 0;
                int sampleX = lowerX ? quartX : quartX + 1;
                int sampleY = lowerY ? quartY : quartY + 1;
                int sampleZ = lowerZ ? quartZ : quartZ + 1;
                double distance = fiddledDistance(seed, sampleX, sampleY, sampleZ,
                        lowerX ? fractionX : fractionX - 1.0D,
                        lowerY ? fractionY : fractionY - 1.0D,
                        lowerZ ? fractionZ : fractionZ - 1.0D);
                if (nearestDistance > distance) {
                    nearest = corner;
                    nearestDistance = distance;
                }
            }
            return nearest;
        }

        private static double fiddledDistance(long seed, int quartX, int quartY, int quartZ,
                double fractionX, double fractionY, double fractionZ) {
            long mixed = seed;
            mixed = next(mixed, quartX);
            mixed = next(mixed, quartY);
            mixed = next(mixed, quartZ);
            mixed = next(mixed, quartX);
            mixed = next(mixed, quartY);
            mixed = next(mixed, quartZ);
            double offsetX = fiddle(mixed);
            mixed = next(mixed, seed);
            double offsetY = fiddle(mixed);
            mixed = next(mixed, seed);
            double offsetZ = fiddle(mixed);
            return square(fractionZ + offsetZ) + square(fractionY + offsetY)
                    + square(fractionX + offsetX);
        }

        private static long next(long seed, long salt) {
            return seed * (seed * 6364136223846793005L + 1442695040888963407L) + salt;
        }

        private static double fiddle(long value) {
            double unit = Math.floorMod(value >> 24, 1024) / 1024.0D;
            return (unit - 0.5D) * 0.9D;
        }

        private static double square(double value) {
            return value * value;
        }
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
        if (!isReliableSurfaceHeight(chunk, chunk.getHeightValue(localX, localZ))) {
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
        int surfaceY = Math.max(GENERATED_MIN_Y,
                Math.min(GENERATED_MAX_Y, chunk.getHeightValue(localX, localZ) - 1));

        // Re-resolve from the completed heightmap first. This is independent
        // of a previously saved/polluted TerrainColumn slot and never assumes
        // that Y=64 is outside the vertical cave bands.
        Biome nativeClimateSurface = CavesNotCliffsNativeProjectionCompat
                .resolveNativeSurfaceBiomeAt(world, x, surfaceY, z);
        if (nativeClimateSurface != null && !isVirtualCaveBiome(nativeClimateSurface)) {
            return nativeClimateSurface;
        }

        // Keep the native surface column as a fallback for older Caves builds
        // whose biome manager is not reflectively accessible.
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

        Biome stored = ReidBiomeCompat.biomeAt(chunk, localX, localZ);
        if (stored != null && !ReidBiomeCompat.isErrorBiome(stored)
                && !isVirtualCaveBiome(stored)) {
            return stored;
        }

        try {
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
     * Repairs the exact array that Caves is about to persist/network. The
     * write seam is intentionally before REID and before the legacy byte-array
     * fallback, so a cave result cannot be serialized and reloaded as the
     * surface biome on the next login.
     */
    public static void repairSurfaceBiomeIds(Chunk chunk, int[] biomeIds) {
        if (chunk == null || biomeIds == null || biomeIds.length == 0
                || chunk.getWorld() == null) {
            return;
        }
        World world = chunk.getWorld();
        int length = Math.min(256, biomeIds.length);
        for (int index = 0; index < length; ++index) {
            Biome current = ReidBiomeCompat.biomeFromId(biomeIds[index]);
            int localX = index & 15;
            int localZ = (index >> 4) & 15;
            int surfaceY = Math.max(GENERATED_MIN_Y,
                    Math.min(GENERATED_MAX_Y,
                            chunk.getHeightValue(localX, localZ) - 1));
            Biome surface = CavesNotCliffsNativeProjectionCompat
                    .resolveNativeSurfaceBiomeAt(world,
                            (chunk.x << 4) + localX, surfaceY,
                            (chunk.z << 4) + localZ);
            if (surface != null && !ReidBiomeCompat.isErrorBiome(surface)
                    && !isVirtualCaveBiome(surface)) {
                int id = Biome.getIdForBiome(surface);
                if (id >= 0) {
                    biomeIds[index] = id;
                    continue;
                }
            }

            // A generated column must never persist the vertical cave result.
            // Keep a valid external/native value only when the independent
            // surface resolver was unavailable; otherwise a cave ID would be
            // serialized and become authoritative after the next reload.
            if (current != null && !ReidBiomeCompat.isErrorBiome(current)
                    && !isVirtualCaveBiome(current)) {
                biomeIds[index] = Biome.getIdForBiome(current);
            }
        }
    }

    /**
     * Same repair without asking the world/provider for the chunk. This is
     * used by the Chunk#getBiome path, which is also used directly by biome
     * color helpers on the client.
     */
    public static Biome recoverSurfaceBiome(Chunk chunk, int x, int z,
            Biome resolved) {
        if (chunk == null
                || !isReliableSurfaceHeight(chunk, chunk.getHeightValue(x & 15, z & 15))) {
            return resolved;
        }

        Biome canonical = getCanonicalSurfaceBiome(chunk.getWorld(), x, z);
        if (canonical != null && !ReidBiomeCompat.isErrorBiome(canonical)
                && !isVirtualCaveBiome(canonical)) {
            return canonical;
        }
        if (resolved != null && !ReidBiomeCompat.isErrorBiome(resolved)
                && !isVirtualCaveBiome(resolved)) {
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

    /** Reflective surface-only adapter for V118ClimateSampler#resolveQuart. */
    private static final class NativeSurfaceSamplerAccess {
        private final Field samplerBiomeTable;
        private final Method samplerSampleQuart;
        private final Method biomeTableEntries;
        private final Method entryValue;
        private final Constructor<?> targetPointConstructor;
        private final Method targetTemperature;
        private final Method targetHumidity;
        private final Method targetContinentalness;
        private final Method targetErosion;
        private final Method targetWeirdness;
        private final Constructor<?> parameterListConstructor;
        private final Method parameterListFindValue;
        private volatile Object surfaceBiomeIndex;

        private NativeSurfaceSamplerAccess(Object sampler)
                throws ReflectiveOperationException {
            Class<?> samplerType = sampler.getClass();
            ClassLoader loader = samplerType.getClassLoader();
            samplerBiomeTable = NativeSurfaceClimateAccess.accessibleField(
                    samplerType, "biomeTable");
            samplerSampleQuart = samplerType.getDeclaredMethod(
                    "sampleQuart", int.class, int.class, int.class);
            samplerSampleQuart.setAccessible(true);

            Class<?> biomeTableType = samplerBiomeTable.getType();
            biomeTableEntries = biomeTableType.getDeclaredMethod("entries");
            biomeTableEntries.setAccessible(true);

            Class<?> targetPointType = samplerSampleQuart.getReturnType();
            targetPointConstructor = targetPointType.getConstructor(long.class, long.class,
                    long.class, long.class, long.class, long.class);
            targetTemperature = targetPointType.getMethod("temperature");
            targetHumidity = targetPointType.getMethod("humidity");
            targetContinentalness = targetPointType.getMethod("continentalness");
            targetErosion = targetPointType.getMethod("erosion");
            targetWeirdness = targetPointType.getMethod("weirdness");

            Field parameterListField = NativeSurfaceClimateAccess.accessibleField(
                    biomeTableType, "parameters");
            Class<?> parameterListType = parameterListField.getType();
            parameterListConstructor = parameterListType.getConstructor(List.class);
            parameterListFindValue = parameterListType.getMethod("findValue", targetPointType);

            Class<?> entryType = Class.forName(
                    "net.celestiald.cavesnotcliffs.worldgen.v118.Climate$Entry",
                    false, loader);
            entryValue = entryType.getMethod("value");
        }

        private Object resolve(Object sampler, int quartX, int quartY, int quartZ)
                throws ReflectiveOperationException {
            Object sampledTarget = samplerSampleQuart.invoke(sampler,
                    quartX, quartY, quartZ);
            Object surfaceTarget = targetPointConstructor.newInstance(
                    ((Long) targetTemperature.invoke(sampledTarget)).longValue(),
                    ((Long) targetHumidity.invoke(sampledTarget)).longValue(),
                    ((Long) targetContinentalness.invoke(sampledTarget)).longValue(),
                    ((Long) targetErosion.invoke(sampledTarget)).longValue(),
                    0L,
                    ((Long) targetWeirdness.invoke(sampledTarget)).longValue());
            return parameterListFindValue.invoke(getSurfaceBiomeIndex(sampler),
                    surfaceTarget);
        }

        private Object getSurfaceBiomeIndex(Object sampler)
                throws ReflectiveOperationException {
            Object index = surfaceBiomeIndex;
            if (index != null) {
                return index;
            }
            synchronized (this) {
                index = surfaceBiomeIndex;
                if (index == null) {
                    Object biomeTable = samplerBiomeTable.get(sampler);
                    List<?> entries = (List<?>) biomeTableEntries.invoke(biomeTable);
                    List<Object> surfaceEntries = new ArrayList<Object>(entries.size());
                    for (Object entry : entries) {
                        if (!isNativeUndergroundBiome(entryValue.invoke(entry))) {
                            surfaceEntries.add(entry);
                        }
                    }
                    if (surfaceEntries.isEmpty()) {
                        return null;
                    }
                    index = parameterListConstructor.newInstance(surfaceEntries);
                    surfaceBiomeIndex = index;
                }
            }
            return index;
        }
    }

    private static final class SurfaceVoteAccumulator {
        private final Object[] candidates = new Object[9];
        private final int[] counts = new int[9];
        private int size;
        private Object best;
        private int bestCount;

        private void clear() {
            size = 0;
            best = null;
            bestCount = 0;
        }

        private void add(Object candidate) {
            if (candidate == null || isNativeUndergroundBiome(candidate)) {
                return;
            }
            for (int index = 0; index < size; ++index) {
                if (candidates[index] == candidate) {
                    int count = ++counts[index];
                    if (count > bestCount) {
                        best = candidate;
                        bestCount = count;
                    }
                    return;
                }
            }
            candidates[size] = candidate;
            counts[size] = 1;
            ++size;
            if (best == null) {
                best = candidate;
                bestCount = 1;
            }
        }
    }

    private static final class SurfaceVoteCache {
        private final long[] voteKeys = new long[SURFACE_CACHE_SIZE];
        private final long[] sampleKeys = new long[SURFACE_CACHE_SIZE];
        @SuppressWarnings("unchecked")
        private final WeakReference<Object>[] voteOwners =
                (WeakReference<Object>[]) new WeakReference<?>[SURFACE_CACHE_SIZE];
        @SuppressWarnings("unchecked")
        private final WeakReference<Object>[] sampleOwners =
                (WeakReference<Object>[]) new WeakReference<?>[SURFACE_CACHE_SIZE];
        private final Object[] voteValues = new Object[SURFACE_CACHE_SIZE];
        private final Object[] sampleValues = new Object[SURFACE_CACHE_SIZE];
        private final boolean[] voteResolved = new boolean[SURFACE_CACHE_SIZE];
        private final boolean[] sampleResolved = new boolean[SURFACE_CACHE_SIZE];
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
