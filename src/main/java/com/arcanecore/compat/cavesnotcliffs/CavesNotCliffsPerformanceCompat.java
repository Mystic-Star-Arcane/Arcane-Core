package com.arcanecore.compat.cavesnotcliffs;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.BitSet;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Allocation-light cache for Caves-Not-Cliffs' decoration biome union.
 *
 * The original decoration bridge scans every virtual-biome sample in a 3x3
 * chunk region on every population call. TerrainColumn is immutable, so its
 * virtual-biome mask can be computed once and merged with nine bitwise ORs.
 */
public final class CavesNotCliffsPerformanceCompat {
    private static final String BIOME_CLASS_NAME =
            "net.celestiald.cavesnotcliffs.worldgen.v118.V118Biome";
    private static final Map<Object, BitSet> COLUMN_MASKS =
            new WeakHashMap<Object, BitSet>();
    private static final Map<Object, DecorationUnionCache> DECORATION_UNIONS =
            new WeakHashMap<Object, DecorationUnionCache>();
    private static final int MAX_DECORATION_UNIONS_PER_GENERATOR = 128;

    private static volatile Class<?> biomeClass;
    private static volatile Object[] biomeValues;
    private static volatile Class<?> generatorClass;
    private static volatile Field columnsField;
    private static volatile Class<?> columnsClass;
    private static volatile Method columnMethod;
    private static volatile Class<?> prestartColumnsClass;
    private static volatile Method prestartMethod;
    private static volatile Class<?> terrainColumnClass;
    private static volatile Field virtualBiomeIdsField;

    /** Per-generator walk state; generation of different dimensions may interleave. */
    private static final Map<Object, PrefetchState> PREFETCH_STATES =
            new WeakHashMap<Object, PrefetchState>();
    // Caves already owns the worker pool. Keep only a small bounded submission
    // window here so generation can overlap pure terrain-column calculation
    // without creating an unbounded backlog or touching Chunk/World off-thread.
    private static final int MAX_PIPELINE_DISTANCE = 4;
    private static final int MAX_SUBMITTED_COLUMNS = 10;

    /*
     * decorationBiomeUnion is called for neighbouring chunks in a moving
     * 3x3 population window.  The old cache protected only the completed
     * union, so every cache miss still reflected through columns.column()
     * nine times.  Keep a small thread-local direct-mapped cache for the
     * overlapping columns and unions.  It avoids both the WeakHashMap lock
     * and repeated reflective column lookups without retaining a generator
     * after its worker thread is gone.
     */
    private static final int FAST_CACHE_SIZE = 256;
    private static final int FAST_CACHE_MASK = FAST_CACHE_SIZE - 1;
    private static volatile long decorationCacheGeneration;
    private static final ThreadLocal<FastDecorationCache> FAST_DECORATION_CACHE =
            new ThreadLocal<FastDecorationCache>() {
                @Override
                protected FastDecorationCache initialValue() {
                    return new FastDecorationCache();
                }
            };

    private CavesNotCliffsPerformanceCompat() {
    }

    /**
     * Performance caches are valid for world generation, but must not alter
     * client render-time biome queries.  This also works for an integrated
     * server: the server thread reports SERVER while the client render thread
     * reports CLIENT in the same JVM.
     */
    public static boolean isServerThread() {
        try {
            return FMLCommonHandler.instance().getEffectiveSide() == Side.SERVER;
        } catch (Throwable ignored) {
            // Keep dedicated-server generation working if side detection is
            // unavailable during early bootstrap.
            return false;
        }
    }

    /**
     * True only for Caves-Not-Cliffs' own immutable terrain-column workers.
     * Render and logical-server queries deliberately do not use this cache.
     */
    public static boolean isTerrainWorkerThread() {
        String name = Thread.currentThread().getName();
        return name != null && name.startsWith("cnc-terrain-cell-");
    }

    /** Returns null only when the optional Caves implementation is unavailable. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static Set<?> collectDecorationBiomes(Object generator,
            int centerChunkX, int centerChunkZ) {
        if (generator == null || !isServerThread()) {
            return null;
        }
        long centerKey = packChunk(centerChunkX, centerChunkZ);
        long generation = decorationCacheGeneration;
        Set<?> fastUnion = fastCachedDecorationUnion(generator, centerKey, generation);
        if (fastUnion != null) {
            return fastUnion;
        }
        Set<?> cachedUnion = cachedDecorationUnion(generator, centerKey);
        if (cachedUnion != null) {
            fastRememberDecorationUnion(generator, centerKey, generation, cachedUnion);
            return cachedUnion;
        }
        try {
            Object columns = columns(generator);
            Method column = columnMethod(columns);
            Class<?> nativeBiomeClass = nativeBiomeClass();
            Object[] values = biomeValues();
            if (columns == null || column == null || nativeBiomeClass == null || values == null) {
                return null;
            }
            BitSet union = new BitSet(values.length);
            for (int chunkZ = centerChunkZ - 1; chunkZ <= centerChunkZ + 1; ++chunkZ) {
                for (int chunkX = centerChunkX - 1; chunkX <= centerChunkX + 1; ++chunkX) {
                    BitSet mask = fastColumnMask(generator, columns, column,
                            chunkX, chunkZ, values.length);
                    if (mask == null) {
                        return null;
                    }
                    union.or(mask);
                }
            }
            EnumSet result = EnumSet.noneOf((Class<? extends Enum>) nativeBiomeClass);
            for (int index = union.nextSetBit(0); index >= 0;
                    index = union.nextSetBit(index + 1)) {
                if (index < values.length) {
                    result.add(values[index]);
                }
            }
            // Store the already-filtered result. The RETURN-side mixin remains
            // as a compatibility fallback, but repeated population calls no
            // longer allocate a second LinkedHashSet for Meadow/Desert.
            Set<?> filteredResult = CavesNotCliffsNativeProjectionCompat
                    .filterNativeDecorationBiomes(result);
            Set<?> immutableResult = Collections.unmodifiableSet(filteredResult);
            rememberDecorationUnion(generator, centerKey, immutableResult);
            fastRememberDecorationUnion(generator, centerKey, generation, immutableResult);
            return immutableResult;
        } catch (Throwable ignored) {
            // Correctness first: the original Caves collector remains the fallback.
            return null;
        }
    }

    /** Clears unions built before native external-biome projections were installed. */
    public static void invalidateDecorationUnionCache() {
        decorationCacheGeneration++;
        synchronized (DECORATION_UNIONS) {
            DECORATION_UNIONS.clear();
        }
    }

    private static Set<?> fastCachedDecorationUnion(Object generator, long key,
            long generation) {
        FastDecorationCache cache = FAST_DECORATION_CACHE.get();
        int slot = fastSlot(key);
        WeakReference<Object> owner = cache.unionOwners[slot];
        if (cache.unionGenerations[slot] == generation
                && cache.unionKeys[slot] == key
                && owner != null && owner.get() == generator) {
            return cache.unionValues[slot];
        }
        return null;
    }

    private static void fastRememberDecorationUnion(Object generator, long key,
            long generation, Set<?> value) {
        FastDecorationCache cache = FAST_DECORATION_CACHE.get();
        int slot = fastSlot(key);
        cache.unionValues[slot] = value;
        cache.unionOwners[slot] = new WeakReference<Object>(generator);
        cache.unionKeys[slot] = key;
        cache.unionGenerations[slot] = generation;
    }

    private static BitSet fastColumnMask(Object generator, Object columns,
            Method column, int chunkX, int chunkZ, int biomeCount)
            throws Exception {
        FastDecorationCache cache = FAST_DECORATION_CACHE.get();
        long key = packChunk(chunkX, chunkZ);
        int slot = fastSlot(key);
        WeakReference<Object> owner = cache.columnOwners[slot];
        if (cache.columnKeys[slot] == key
                && owner != null && owner.get() == generator) {
            BitSet cached = cache.columnMasks[slot];
            if (cached != null) {
                return cached;
            }
        }
        Object terrainColumn = column.invoke(columns, chunkX, chunkZ);
        if (terrainColumn == null) {
            return null;
        }
        BitSet mask = maskFor(terrainColumn, biomeCount);
        if (mask != null) {
            cache.columnMasks[slot] = mask;
            cache.columnOwners[slot] = new WeakReference<Object>(generator);
            cache.columnKeys[slot] = key;
        }
        return mask;
    }

    private static int fastSlot(long key) {
        long hash = key * -7046029254386353131L;
        hash ^= hash >>> 33;
        hash *= -49064778989728563L;
        hash ^= hash >>> 29;
        return ((int) hash) & FAST_CACHE_MASK;
    }

    private static Set<?> cachedDecorationUnion(Object generator, long centerKey) {
        synchronized (DECORATION_UNIONS) {
            DecorationUnionCache cache = DECORATION_UNIONS.get(generator);
            return cache == null ? null : cache.get(centerKey);
        }
    }

    private static void rememberDecorationUnion(Object generator, long centerKey,
            Set<?> union) {
        synchronized (DECORATION_UNIONS) {
            DecorationUnionCache cache = DECORATION_UNIONS.get(generator);
            if (cache == null) {
                cache = new DecorationUnionCache();
                DECORATION_UNIONS.put(generator, cache);
            }
            cache.put(centerKey, union);
        }
    }

    private static long packChunk(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xffffffffL);
    }

    /**
     * Submits a bounded look-ahead to Caves-Not-Cliffs' own terrain-column
     * worker pool. The original generator submits the immediate successor
     * after the current column is acquired; this pipeline submits distances
     * 2..3 on a contiguous walk, so the expensive immutable noise column can
     * overlap the current chunk's synchronous slicing. No Chunk, World,
     * lighting, structure, or decoration object is created here.
     */
    public static void prefetchNextColumns(Object generator, int chunkX, int chunkZ) {
        if (generator == null || !isServerThread()) {
            return;
        }
        try {
            Object columns = columns(generator);
            Method prestart = prestartMethod(columns);
            if (columns == null || prestart == null) {
                return;
            }

            synchronized (PREFETCH_STATES) {
                PrefetchState state = PREFETCH_STATES.get(generator);
                if (state == null) {
                    PREFETCH_STATES.put(generator, new PrefetchState(chunkX, chunkZ));
                    return;
                }

                int deltaX = chunkX - state.lastX;
                int deltaZ = chunkZ - state.lastZ;
                state.lastX = chunkX;
                state.lastZ = chunkZ;
                if (Math.abs(deltaX) + Math.abs(deltaZ) != 1) {
                    state.resetDirection();
                    return;
                }

                int directionX = Integer.signum(deltaX);
                int directionZ = Integer.signum(deltaZ);
                if (state.stepX != 0
                        && (state.stepX != directionX || state.stepZ != directionZ)) {
                    state.submitted.clear();
                }
                state.stepX = directionX;
                state.stepZ = directionZ;

                for (int distance = 2; distance <= MAX_PIPELINE_DISTANCE; ++distance) {
                    int targetX = chunkX + directionX * distance;
                    int targetZ = chunkZ + directionZ * distance;
                    Long key = Long.valueOf(packChunk(targetX, targetZ));
                    if (state.submitted.add(key)) {
                        // prestart is Caves' non-blocking, deduplicating handoff
                        // to its terrain worker pool. Keep this call serialized
                        // with our bounded set to avoid duplicate submissions
                        // when chunk requests arrive on multiple server workers.
                        prestart.invoke(columns, targetX, targetZ);
                    }
                }
                while (state.submitted.size() > MAX_SUBMITTED_COLUMNS) {
                    java.util.Iterator<Long> iterator = state.submitted.iterator();
                    if (!iterator.hasNext()) {
                        break;
                    }
                    iterator.next();
                    iterator.remove();
                }
            }
        } catch (Throwable ignored) {
            // Look-ahead is optional. A failed submission must never affect
            // the synchronous and authoritative chunk generation path.
        }
    }

    private static Object columns(Object generator) throws IllegalAccessException {
        Class<?> type = generator.getClass();
        Field field = columnsField;
        if (field == null || generatorClass != type) {
            synchronized (CavesNotCliffsPerformanceCompat.class) {
                if (columnsField == null || generatorClass != type) {
                    field = findField(type, "columns");
                    if (field == null) {
                        return null;
                    }
                    field.setAccessible(true);
                    columnsField = field;
                    generatorClass = type;
                } else {
                    field = columnsField;
                }
            }
        }
        return field.get(generator);
    }

    private static Method columnMethod(Object columns) {
        if (columns == null) {
            return null;
        }
        Class<?> type = columns.getClass();
        Method method = columnMethod;
        if (method != null && columnsClass == type) {
            return method;
        }
        synchronized (CavesNotCliffsPerformanceCompat.class) {
            if (columnMethod != null && columnsClass == type) {
                return columnMethod;
            }
            method = findMethod(type, "column", int.class, int.class);
            if (method == null) {
                return null;
            }
            method.setAccessible(true);
            columnsClass = type;
            columnMethod = method;
            return method;
        }
    }

    private static Method prestartMethod(Object columns) {
        if (columns == null) {
            return null;
        }
        Class<?> type = columns.getClass();
        Method method = prestartMethod;
        if (method != null && prestartColumnsClass == type) {
            return method;
        }
        synchronized (CavesNotCliffsPerformanceCompat.class) {
            if (prestartMethod != null && prestartColumnsClass == type) {
                return prestartMethod;
            }
            method = findMethod(type, "prestart", int.class, int.class);
            if (method == null) {
                return null;
            }
            method.setAccessible(true);
            prestartColumnsClass = type;
            prestartMethod = method;
            return method;
        }
    }

    private static BitSet maskFor(Object terrainColumn, int biomeCount)
            throws IllegalAccessException {
        synchronized (COLUMN_MASKS) {
            BitSet cached = COLUMN_MASKS.get(terrainColumn);
            if (cached != null) {
                return cached;
            }
            Field field = virtualBiomeIdsField;
            if (field == null || terrainColumnClass != terrainColumn.getClass()) {
                field = findField(terrainColumn.getClass(), "virtualBiomeIds");
                if (field == null) {
                    return null;
                }
                field.setAccessible(true);
                virtualBiomeIdsField = field;
                terrainColumnClass = terrainColumn.getClass();
            }
            Object raw = field.get(terrainColumn);
            if (!(raw instanceof char[])) {
                return null;
            }
            char[] ids = (char[]) raw;
            BitSet mask = new BitSet(biomeCount);
            for (char id : ids) {
                int ordinal = id;
                if (ordinal < biomeCount) {
                    mask.set(ordinal);
                }
            }
            COLUMN_MASKS.put(terrainColumn, mask);
            return mask;
        }
    }

    private static Class<?> nativeBiomeClass() {
        Class<?> result = biomeClass;
        if (result == null) {
            try {
                result = Class.forName(BIOME_CLASS_NAME);
                biomeClass = result;
            } catch (Throwable ignored) {
                return null;
            }
        }
        return result;
    }

    private static Object[] biomeValues() {
        Object[] result = biomeValues;
        if (result == null) {
            Class<?> type = nativeBiomeClass();
            if (type == null || !type.isEnum()) {
                return null;
            }
            result = type.getEnumConstants();
            biomeValues = result;
        }
        return result;
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // Continue through the hierarchy.
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... parameters) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredMethod(name, parameters);
            } catch (NoSuchMethodException ignored) {
                // Continue through the hierarchy.
            }
        }
        return null;
    }

    private static final class DecorationUnionCache {
        private final LinkedHashMap<Long, Set<?>> values =
                new LinkedHashMap<Long, Set<?>>(16, 0.75F, true);

        private Set<?> get(long key) {
            return values.get(Long.valueOf(key));
        }

        private void put(long key, Set<?> value) {
            values.put(Long.valueOf(key), value);
            while (values.size() > MAX_DECORATION_UNIONS_PER_GENERATOR) {
                values.remove(values.keySet().iterator().next());
            }
        }
    }

    private static final class FastDecorationCache {
        private final long[] unionKeys = new long[FAST_CACHE_SIZE];
        private final long[] unionGenerations = new long[FAST_CACHE_SIZE];
        private final Set<?>[] unionValues = new Set<?>[FAST_CACHE_SIZE];
        @SuppressWarnings("unchecked")
        private final WeakReference<Object>[] unionOwners =
                (WeakReference<Object>[]) new WeakReference<?>[FAST_CACHE_SIZE];
        private final long[] columnKeys = new long[FAST_CACHE_SIZE];
        private final BitSet[] columnMasks = new BitSet[FAST_CACHE_SIZE];
        @SuppressWarnings("unchecked")
        private final WeakReference<Object>[] columnOwners =
                (WeakReference<Object>[]) new WeakReference<?>[FAST_CACHE_SIZE];
    }

    private static final class PrefetchState {
        private int lastX;
        private int lastZ;
        private int stepX;
        private int stepZ;
        private final LinkedHashSet<Long> submitted =
                new LinkedHashSet<Long>(MAX_SUBMITTED_COLUMNS);

        private PrefetchState(int lastX, int lastZ) {
            this.lastX = lastX;
            this.lastZ = lastZ;
        }

        private void resetDirection() {
            stepX = 0;
            stepZ = 0;
            submitted.clear();
        }
    }
}
