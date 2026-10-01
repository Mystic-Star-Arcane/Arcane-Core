package com.arcanecore.compat.cavesnotcliffs;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Native Caves-Not-Cliffs projection bridge for legacy mod biomes.
 *
 * Caves owns the climate sampler and terrain. The bridge only changes the
 * registered 1.12 biome represented by two native slots: MEADOW for Suike
 * Cherry and DESERT for Nuclear Wasteland. The legacy GenLayer overlay is
 * filtered separately, so neither external biome can paint arbitrary chunks.
 */
public final class CavesNotCliffsNativeProjectionCompat {
    private static final Map<Biome, Boolean> EXTERNAL_BIOME_CACHE =
            new java.util.concurrent.ConcurrentHashMap<Biome, Boolean>();

    private static final Logger LOGGER = LogManager.getLogger("ArcaneCore/CavesNotCliffs");
    private static final ResourceLocation CHERRY_ID =
            new ResourceLocation("suikecherry", "suike_cherry_grove");
    private static final ResourceLocation CHERRY_LEGACY_ID =
            new ResourceLocation("suikecherry", "cherry_grove");
    private static final ResourceLocation WASTELAND_ID =
            new ResourceLocation("nuclearcraft", "nuclear_wasteland");
    private static final ResourceLocation THAUMCRAFT_MAGICAL_FOREST_ID =
            new ResourceLocation("thaumcraft", "magical_forest");

    private static volatile Biome cherryProjection;
    private static volatile Biome wastelandProjection;
    private static volatile IBlockState wastelandEarthState;
    private static volatile Biome magicalForestProjection;
    private static volatile boolean cherryProjectionInstalled;
    private static volatile boolean wastelandProjectionInstalled;
    private static volatile boolean magicalForestProjectionInstalled;
    private static volatile boolean loggedCherry;
    private static volatile boolean loggedWasteland;
    private static volatile boolean loggedDecorationFailure;
    private static final Map<World, long[]> DECORATION_FACTORS =
            new WeakHashMap<World, long[]>();
    private static final Map<World, Object> CAVES_GENERATORS =
            new WeakHashMap<World, Object>();
    private static final ThreadLocal<Random> DECORATION_RANDOM =
            new ThreadLocal<Random>() {
                @Override
                protected Random initialValue() {
                    return new Random(0L);
                }
            };

    private static volatile Class<?> cachedGeneratorType;
    private static volatile Field cachedWorldField;
    private static volatile Field cachedOverlayField;
    private static volatile Field cachedColumnsField;
    private static volatile Field cachedBiomesField;
    private static volatile Field cachedBiomeManagerField;
    private static volatile Class<?> cachedBiomeManagerOwner;
    private static volatile Method cachedRegisteredBiomeMethod;
    private static volatile Method cachedColumnMethod;
    private static volatile Method cachedSurfaceBiomeIdMethod;
    private static volatile Method cachedBiomeForIdMethod;
    private static volatile Method cachedBiomeForNativeMethod;
    private static volatile Method cachedForWorldMethod;
    private static volatile boolean forWorldMethodChecked;
    private static volatile int cachedDesertBiomeOrdinal = Integer.MIN_VALUE;

    private CavesNotCliffsNativeProjectionCompat() {
    }

    /** Exact registry identity checks keep the hot overlay path allocation-free. */
    public static boolean isExternalBiome(Biome biome) {
        if (biome == null) {
            return false;
        }
        Boolean cached = EXTERNAL_BIOME_CACHE.get(biome);
        if (cached != null) {
            return cached.booleanValue();
        }
        boolean result = isExternalBiomeUncached(biome);
        EXTERNAL_BIOME_CACHE.put(biome, Boolean.valueOf(result));
        return result;
    }

    public static boolean isExternalBiomeUncached(Biome biome) {
        return isCherryBiome(biome) || isNuclearWastelandBiome(biome)
                || isMagicalForestBiome(biome);
    }

    public static boolean isCherryBiome(Biome biome) {
        if (biome == null) {
            return false;
        }
        Biome registered = cherryProjection;
        return biome == registered
                || CHERRY_ID.equals(biome.getRegistryName())
                || CHERRY_LEGACY_ID.equals(biome.getRegistryName());
    }

    public static boolean isNuclearWastelandBiome(Biome biome) {
        if (biome == null) {
            return false;
        }
        Biome registered = wastelandProjection;
        return biome == registered || WASTELAND_ID.equals(biome.getRegistryName());
    }

    public static boolean isMagicalForestBiome(Biome biome) {
        if (biome == null) {
            return false;
        }
        Biome registered = magicalForestProjection;
        return biome == registered || THAUMCRAFT_MAGICAL_FOREST_ID.equals(biome.getRegistryName());
    }

    /** Returns true for the native Caves desert slot before external projection. */
    public static boolean isCavesDesertBiome(Biome biome) {
        if (biome == null || isNuclearWastelandBiome(biome)
                || isCherryBiome(biome) || isMagicalForestBiome(biome)) {
            return false;
        }
        ResourceLocation id = biome.getRegistryName();
        if (id == null) {
            return false;
        }
        String domain = id.getResourceDomain().toLowerCase(java.util.Locale.ROOT);
        String path = id.getResourcePath().toLowerCase(java.util.Locale.ROOT);
        return ("cavesnotcliffs".equals(domain) || "cavebiomes".equals(domain))
                && "desert".equals(path);
    }

    /** Resolves either the already-projected or native Caves desert to NuclearCraft's biome. */
    public static Biome resolveNuclearWasteland(Biome biome) {
        if (isNuclearWastelandBiome(biome)) {
            return biome;
        }
        // The mapper table is installed during Caves' generator construction. The
        // surface repair must still work when another mod caused that reflective
        // table write to be unavailable; the registered NuclearCraft biome is the
        // authoritative replacement for Caves' desert slot either way.
        if (isCavesDesertBiome(biome)) {
            Biome registered = registeredNuclearWasteland();
            if (registered != null) {
                return registered;
            }
        }
        return null;
    }

    /**
     * Resolves the surface biome from Caves' native surface slot before any
     * 1.12 biome storage or provider query can substitute another biome.
     *
     * <p>The native terrain surface rules use the {@code V118Biome} selected
     * by {@code TerrainColumn.surfaceBiomeId}. The registered biome table may
     * already contain NuclearCraft's projection, or may still contain the
     * ordinary desert object depending on construction order. Looking at the
     * slot itself makes the decision independent of that timing.</p>
     */
    public static Biome resolveNuclearSurfaceBiome(Object generator,
            int blockX, int blockZ, Biome fallback) {
        Biome nuclear = registeredNuclearWasteland();
        if (nuclear != null && isNativeSurfaceBiome(generator, blockX, blockZ, "DESERT")) {
            return nuclear;
        }
        Biome projected = resolveNuclearWasteland(
                registeredSurfaceBiomeAt(generator, blockX, blockZ));
        if (projected != null) {
            return projected;
        }
        return resolveNuclearWasteland(fallback);
    }

    /** Returns whether the immutable TerrainColumn surface slot has the given native name. */
    public static boolean isNativeSurfaceBiome(Object generator,
            int blockX, int blockZ, String nativeName) {
        if (generator == null || nativeName == null) {
            return false;
        }
        Integer id = surfaceBiomeIdAt(generator, blockX, blockZ);
        if (id == null) {
            return false;
        }
        int ordinal = nativeBiomeOrdinal(nativeName);
        return ordinal != Integer.MIN_VALUE && id.intValue() == ordinal;
    }

    /** Returns the final solid surface Y for a loaded column without loading chunks. */
    public static int surfaceY(World world, int blockX, int blockZ) {
        if (world == null) {
            return Integer.MIN_VALUE;
        }
        try {
            IChunkProvider provider = world.getChunkProvider();
            if (provider == null) {
                return Integer.MIN_VALUE;
            }
            Chunk chunk = provider.getLoadedChunk(blockX >> 4, blockZ >> 4);
            if (chunk == null) {
                return Integer.MIN_VALUE;
            }
            int firstAvailable = chunk.getHeightValue(blockX & 15, blockZ & 15);
            int y = firstAvailable - 1;
            return Math.max(-64, Math.min(319, y));
        } catch (Throwable ignored) {
            return Integer.MIN_VALUE;
        }
    }

    /** Called once per Caves mapper construction, after optional biomes register. */
    public static void installNativeProjections(Object mapper) {
        if (mapper == null) {
            return;
        }
        Biome cherry = registeredBiome(CHERRY_ID,
                "suike.suikecherry.world.biome.ModBiomes", "CHERRY_BIOME");
        Biome wasteland = registeredBiome(WASTELAND_ID,
                "nc.worldgen.biome.NCBiomes", "NUCLEAR_WASTELAND");
        Biome magicalForest = registeredBiome(THAUMCRAFT_MAGICAL_FOREST_ID,
                "thaumcraft.common.world.biomes.BiomeHandler", "MAGICAL_FOREST");
        cherryProjection = cherry;
        wastelandProjection = wasteland;
        magicalForestProjection = magicalForest;
        cherryProjectionInstalled = false;
        wastelandProjectionInstalled = false;
        magicalForestProjectionInstalled = false;
        CavesNotCliffsPerformanceCompat.invalidateDecorationUnionCache();

        // GROVE is the cold/snowy Caves biome and gives Cherry Grove the
        // wrong temperature and vegetation. Cherry Grove is a temperate
        // highland biome and must use the MEADOW climate/terrain slot.
        // Keep Caves' native MEADOW entry intact. Its terrain/climate sampler
        // must remain authoritative; Cherry is projected only after the native
        // column has been identified as MEADOW.
        if (cherry != null && replaceProjection(mapper, "MEADOW", cherry)) {
            cherryProjectionInstalled = true;
            if (!loggedCherry) {
                LOGGER.info("Caves-Not-Cliffs native external biome: MEADOW -> {}",
                        cherry.getRegistryName());
                loggedCherry = true;
            }
        } else if (!loggedCherry) {
            LOGGER.info("Caves-Not-Cliffs native projection skipped Cherry: biome not registered or MEADOW table unavailable");
            loggedCherry = true;
        }
        if (wasteland != null && replaceProjection(mapper, "DESERT", wasteland)) {
            wastelandProjectionInstalled = true;
            if (!loggedWasteland) {
                LOGGER.info("Caves-Not-Cliffs native projection: DESERT -> {}",
                        wasteland.getRegistryName());
                loggedWasteland = true;
            }
        } else if (!loggedWasteland) {
            LOGGER.info("Caves-Not-Cliffs native projection skipped Nuclear Wasteland: biome not registered or DESERT table unavailable");
            loggedWasteland = true;
        }
        if (magicalForest != null && replaceProjection(mapper, "FOREST", magicalForest)) {
            magicalForestProjectionInstalled = true;
            LOGGER.info("Caves-Not-Cliffs native projection: FOREST -> {}",
                    magicalForest.getRegistryName());
        }
    }

    /**
     * Removes the native decoration slots whose registered 1.12 biome is now
     * supplied by an external mod. This prevents Caves' Meadow/Desert feature
     * pass from adding oak or other vanilla vegetation before the external
     * biome's own decorator runs.
     */
    public static Set<?> filterNativeDecorationBiomes(Set<?> biomes) {
        if (biomes == null || (!cherryProjectionInstalled && !wastelandProjectionInstalled
                && !magicalForestProjectionInstalled)) {
            return biomes;
        }
        boolean hasCherrySlot = cherryProjectionInstalled
                && containsNativeBiome(biomes, "MEADOW");
        boolean hasWastelandSlot = wastelandProjectionInstalled
                && containsNativeBiome(biomes, "DESERT");
        boolean hasMagicalForestSlot = magicalForestProjectionInstalled
                && containsNativeBiome(biomes, "FOREST");
        if (!hasCherrySlot && !hasWastelandSlot && !hasMagicalForestSlot) {
            return biomes;
        }
        Set<Object> filtered = new LinkedHashSet<Object>(biomes);
        if (hasCherrySlot) {
            removeNativeBiome(filtered, "MEADOW");
        }
        if (hasWastelandSlot) {
            removeNativeBiome(filtered, "DESERT");
        }
        if (hasMagicalForestSlot) {
            removeNativeBiome(filtered, "FOREST");
        }
        return filtered;
    }

    /** Resolves the registered 1.12 biome for a native Caves coordinate. */
    public static Biome registeredVirtualBiomeAt(Object generator,
            int blockX, int blockY, int blockZ) {
        if (generator == null) {
            return null;
        }
        try {
            cacheGeneratorAccessors(generator.getClass());
            Method registered = cachedRegisteredBiomeMethod;
            if (registered == null) {
                return null;
            }
            Object value = registered.invoke(generator, blockX, blockY, blockZ);
            return value instanceof Biome ? (Biome) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Resolves the registered Caves biome without forcing a chunk load. */
    public static Biome registeredVirtualBiomeAt(World world,
            int blockX, int blockY, int blockZ) {
        if (world == null) {
            return null;
        }
        Object generator;
        synchronized (CAVES_GENERATORS) {
            if (CAVES_GENERATORS.containsKey(world)) {
                generator = CAVES_GENERATORS.get(world);
            } else {
                generator = findCavesGenerator(world);
                // A null value is intentional: ordinary worlds must not
                // repeat reflective lookup for every biome query.
                CAVES_GENERATORS.put(world, generator);
            }
        }
        return registeredVirtualBiomeAt(generator, blockX, blockY, blockZ);
    }

    /**
     * Reads Caves' dedicated two-dimensional surface projection for a column.
     * This is intentionally separate from {@link #registeredVirtualBiomeAt},
     * whose Y-aware lookup is allowed to return Lush/Dripstone or any other
     * underground biome.
     */
    public static Biome registeredSurfaceBiomeAt(World world, int blockX, int blockZ) {
        if (world == null) {
            return null;
        }
        Object generator;
        synchronized (CAVES_GENERATORS) {
            if (CAVES_GENERATORS.containsKey(world)) {
                generator = CAVES_GENERATORS.get(world);
            } else {
                generator = findCavesGenerator(world);
                CAVES_GENERATORS.put(world, generator);
            }
        }
        return registeredSurfaceBiomeAt(generator, blockX, blockZ);
    }

    /**
     * Resolves the stable two-dimensional Caves surface sample without reading
     * TerrainColumn.surfaceBiomeId. The latter is exactly the value that may
     * already contain a cave biome in chunks produced by an older projection.
     */
    public static Biome resolveNativeSurfaceBiomeAt(World world, int blockX, int blockZ) {
        if (world == null) {
            return null;
        }
        int sampleY = surfaceY(world, blockX, blockZ);
        return resolveNativeSurfaceBiomeAt(world, blockX, sampleY, blockZ);
    }

    /** Resolves the surface projection using the caller's completed heightmap. */
    public static Biome resolveNativeSurfaceBiomeAt(World world, int blockX,
            int surfaceY, int blockZ) {
        if (world == null) {
            return null;
        }
        Object generator;
        synchronized (CAVES_GENERATORS) {
            if (CAVES_GENERATORS.containsKey(world)) {
                generator = CAVES_GENERATORS.get(world);
            } else {
                generator = findCavesGenerator(world);
                CAVES_GENERATORS.put(world, generator);
            }
        }

        Object owner = generator;
        Object manager = nativeBiomeManager(generator);
        if (manager == null && world.getBiomeProvider() != null) {
            owner = world.getBiomeProvider();
            manager = nativeBiomeManager(owner);
        }
        if (manager != null) {
            Object nativeBiome = CaveBiomesSurfaceBiomeCompat.resolveNativeSurfaceBiome(
                    manager, blockX, surfaceY, blockZ);
            Biome mapped = registeredBiomeForNative(owner, nativeBiome);
            if (mapped != null && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(mapped)) {
                Biome projected = projectSurfaceBiome(mapped);
                return projected == null ? mapped : projected;
            }
        }

        Biome stored = registeredSurfaceBiomeAt(generator, blockX, blockZ);
        return stored != null && !CaveBiomesSurfaceBiomeCompat.isVirtualCaveBiome(stored)
                ? stored : null;
    }

    /** Reads TerrainColumn.surfaceBiomeId without generating or loading chunks. */
    public static Biome registeredSurfaceBiomeAt(Object generator,
            int blockX, int blockZ) {
        if (generator == null) {
            return null;
        }
        try {
            cacheGeneratorAccessors(generator.getClass());
            if (cachedBiomesField == null || cachedBiomeForIdMethod == null) {
                return null;
            }
            Integer id = surfaceBiomeIdAt(generator, blockX, blockZ);
            Object biomes = cachedBiomesField.get(generator);
            if (id == null || biomes == null) {
                return null;
            }
            Object value = cachedBiomeForIdMethod.invoke(biomes,
                    id.intValue());
            return value instanceof Biome ? (Biome) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Reads only the native surface id; unlike the mapped biome it is not affected by projection timing. */
    private static Integer surfaceBiomeIdAt(Object generator, int blockX, int blockZ) {
        try {
            cacheGeneratorAccessors(generator.getClass());
            if (cachedColumnsField == null || cachedColumnMethod == null
                    || cachedSurfaceBiomeIdMethod == null) {
                return null;
            }
            Object columns = cachedColumnsField.get(generator);
            if (columns == null) {
                return null;
            }
            Object column = cachedColumnMethod.invoke(columns,
                    blockX >> 4, blockZ >> 4);
            if (column == null) {
                return null;
            }
            Object id = cachedSurfaceBiomeIdMethod.invoke(column,
                    blockX & 15, blockZ & 15);
            return id instanceof Number ? Integer.valueOf(((Number) id).intValue()) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object nativeBiomeManager(Object owner) {
        if (owner == null) {
            return null;
        }
        try {
            Class<?> type = owner.getClass();
            Field field = cachedBiomeManagerField;
            if (field == null || cachedBiomeManagerOwner != type) {
                synchronized (CavesNotCliffsNativeProjectionCompat.class) {
                    field = cachedBiomeManagerField;
                    if (field == null || cachedBiomeManagerOwner != type) {
                        field = findFieldByTypeName(type,
                                "net.celestiald.cavesnotcliffs.worldgen.v118.V118BiomeManager");
                        if (field != null) {
                            field.setAccessible(true);
                        }
                        cachedBiomeManagerField = field;
                        cachedBiomeManagerOwner = type;
                    }
                }
            }
            if (field != null) {
                Object value = field.get(owner);
                if (value != null) {
                    return value;
                }
            }
            if (owner == null) {
                return null;
            }
            Field columnsField = findField(owner.getClass(), "columns");
            if (columnsField == null) {
                return null;
            }
            columnsField.setAccessible(true);
            Object columns = columnsField.get(owner);
            if (columns == null) {
                return null;
            }
            return nativeBiomeManager(columns);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Biome registeredBiomeForNative(Object owner, Object nativeBiome) {
        if (owner == null || nativeBiome == null) {
            return null;
        }
        try {
            Field mapperField = findFieldByTypeName(owner.getClass(),
                    "net.celestiald.cavesnotcliffs.world.V118BiomeMapper");
            if (mapperField == null) {
                return null;
            }
            mapperField.setAccessible(true);
            Object mapper = mapperField.get(owner);
            if (mapper == null) {
                return null;
            }
            Method method = cachedBiomeForNativeMethod;
            if (method == null || method.getDeclaringClass() != mapper.getClass()) {
                method = findMethod(mapper.getClass(), "biomeFor", nativeBiome.getClass());
                if (method == null) {
                    return null;
                }
                cachedBiomeForNativeMethod = method;
            }
            Object value = method.invoke(mapper, nativeBiome);
            return value instanceof Biome ? (Biome) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Field findFieldByTypeName(Class<?> type, String typeName) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (typeName.equals(field.getType().getName())) {
                    return field;
                }
            }
        }
        return null;
    }

    /** Tests one native surface column without assuming a uniform chunk. */
    public static boolean isNuclearWastelandAt(Object generator,
            int blockX, int blockY, int blockZ) {
        return isNuclearWastelandBiome(registeredVirtualBiomeAt(
                generator, blockX, blockY, blockZ));
    }

    /** Returns true when the native Caves center biome is Nuclear Wasteland. */
    public static boolean isNuclearWastelandAt(Object generator,
            int chunkX, int chunkZ) {
        Biome biome = registeredVirtualBiomeAt(generator,
                (chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
        return isNuclearWastelandBiome(biome);
    }

    private static Object findCavesGenerator(World world) {
        Object active = findActiveCavesGenerator(world);
        if (active != null) {
            return active;
        }
        Object provider = world.getChunkProvider();
        Object generator = findCavesGeneratorField(provider);
        return generator == null ? findCavesGeneratorField(world) : generator;
    }

    private static Object findActiveCavesGenerator(World world) {
        try {
            if (!forWorldMethodChecked) {
                synchronized (CavesNotCliffsNativeProjectionCompat.class) {
                    if (!forWorldMethodChecked) {
                        Class<?> type = Class.forName(
                                "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator");
                        cachedForWorldMethod = type.getDeclaredMethod("forWorld", World.class);
                        cachedForWorldMethod.setAccessible(true);
                        forWorldMethodChecked = true;
                    }
                }
            }
            return cachedForWorldMethod == null ? null
                    : cachedForWorldMethod.invoke(null, world);
        } catch (Throwable ignored) {
            // Caves is optional. The field fallback supports older builds
            // without V118ChunkGenerator#forWorld.
            forWorldMethodChecked = true;
            return null;
        }
    }

    private static Object findCavesGeneratorField(Object owner) {
        if (owner == null) {
            return null;
        }
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    Object value = field.get(owner);
                    if (value != null && value.getClass().getName().equals(
                            "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator")) {
                        return value;
                    }
                } catch (Throwable ignored) {
                    // Continue through provider fields from other loaders.
                }
            }
        }
        return null;
    }

    /** Returns true when the native Caves center biome is Thaumcraft's forest. */
    public static boolean isMagicalForestAt(Object generator, int chunkX, int chunkZ) {
        if (!magicalForestProjectionInstalled || generator == null) {
            return false;
        }
        try {
            cacheGeneratorAccessors(generator.getClass());
            Method registered = cachedRegisteredBiomeMethod;
            if (registered == null) {
                return false;
            }
            Field worldField = cachedWorldField;
            Object worldValue = worldField == null ? null : worldField.get(generator);
            int sampleX = (chunkX << 4) + 16;
            int sampleZ = (chunkZ << 4) + 16;
            int sampleY = worldValue instanceof World
                    ? surfaceY((World) worldValue, sampleX, sampleZ) : 64;
            if (sampleY == Integer.MIN_VALUE) {
                sampleY = 64;
            }
            Object value = registered.invoke(generator, sampleX, sampleY, sampleZ);
            return value instanceof Biome && isMagicalForestBiome((Biome) value);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Removes only vanilla jungle decoration entries from a Magical Forest union. */
    public static Set<?> filterJungleDecorationBiomes(Set<?> biomes) {
        if (biomes == null || biomes.isEmpty()) {
            return biomes;
        }
        Set<Object> filtered = new LinkedHashSet<Object>(biomes);
        removeNativeBiome(filtered, "JUNGLE");
        removeNativeBiome(filtered, "JUNGLE_EDGE");
        removeNativeBiome(filtered, "SPARSE_JUNGLE");
        removeNativeBiome(filtered, "BAMBOO_JUNGLE");
        return filtered;
    }

    private static boolean containsNativeBiome(Set<?> biomes, String name) {
        for (Object value : biomes) {
            if (value instanceof Enum && name.equals(((Enum<?>) value).name())) {
                return true;
            }
        }
        return false;
    }

    private static void removeNativeBiome(Set<Object> biomes, String name) {
        for (java.util.Iterator<Object> iterator = biomes.iterator(); iterator.hasNext();) {
            Object value = iterator.next();
            if (value instanceof Enum && name.equals(((Enum<?>) value).name())) {
                iterator.remove();
            }
        }
    }

    private static Biome registeredBiome(ResourceLocation id, String className, String fieldName) {
        Biome registered = Biome.REGISTRY.getObject(id);
        return registered != null ? registered : staticBiome(className, fieldName);
    }

    private static Biome registeredNuclearWasteland() {
        Biome registered = wastelandProjection;
        if (registered != null) {
            return registered;
        }
        registered = Biome.REGISTRY.getObject(WASTELAND_ID);
        if (registered == null) {
            registered = staticBiome("nc.worldgen.biome.NCBiomes", "NUCLEAR_WASTELAND");
        }
        if (registered != null) {
            wastelandProjection = registered;
        }
        return registered;
    }

    /**
     * Returns NuclearCraft's actual surface block instead of trusting a biome
     * table copied through Caves' native mapper. The biome's topBlock is still
     * used as a fallback for older NuclearCraft builds, but the registry block
     * is authoritative for the current wasteland biome.
     */
    public static IBlockState nuclearWastelandTopBlock() {
        IBlockState cached = wastelandEarthState;
        if (cached != null) {
            return cached;
        }
        try {
            Block block = Block.REGISTRY.getObject(new ResourceLocation(
                    "nuclearcraft", "wasteland_earth"));
            if (block != null) {
                cached = block.getDefaultState();
                wastelandEarthState = cached;
                return cached;
            }
        } catch (Throwable ignored) {
            // NuclearCraft is optional and may not have registered its blocks yet.
        }
        Biome wasteland = registeredNuclearWasteland();
        return wasteland == null ? null : wasteland.topBlock;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int nativeBiomeOrdinal(String nativeName) {
        if ("DESERT".equals(nativeName)) {
            int cached = cachedDesertBiomeOrdinal;
            if (cached != Integer.MIN_VALUE) {
                return cached;
            }
        }
        try {
            Class<?> nativeEnum = Class.forName(
                    "net.celestiald.cavesnotcliffs.worldgen.v118.V118Biome");
            int ordinal = ((Enum<?>) Enum.valueOf((Class) nativeEnum, nativeName)).ordinal();
            if ("DESERT".equals(nativeName)) {
                cachedDesertBiomeOrdinal = ordinal;
            }
            return ordinal;
        } catch (Throwable ignored) {
            return Integer.MIN_VALUE;
        }
    }

    private static Biome staticBiome(String className, String fieldName) {
        try {
            Class<?> type = Class.forName(className);
            Field field = type.getDeclaredField(fieldName);
            field.setAccessible(true);
            Object value = field.get(null);
            return value instanceof Biome ? (Biome) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static boolean replaceProjection(Object mapper, String nativeName, Biome biome) {
        try {
            Field tableField = findField(mapper.getClass(), "biomes");
            if (tableField == null) {
                return false;
            }
            tableField.setAccessible(true);
            Object tableValue = tableField.get(mapper);
            if (!(tableValue instanceof Biome[])) {
                return false;
            }
            Class<?> nativeEnum = Class.forName(
                    "net.celestiald.cavesnotcliffs.worldgen.v118.V118Biome");
            Object nativeBiome = Enum.valueOf((Class) nativeEnum, nativeName);
            Biome[] table = (Biome[]) tableValue;
            int ordinal = ((Enum<?>) nativeBiome).ordinal();
            if (ordinal < 0 || ordinal >= table.length) {
                return false;
            }
            table[ordinal] = biome;
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // Search the superclass.
            }
        }
        return null;
    }

    /**
     * Converts only Caves' native MEADOW surface projection to Cherry Grove.
     * The conversion is deliberately based on the native placeholder rather
     * than on an arbitrary legacy GenLayer result, so snowy slopes and frozen
     * peaks cannot acquire the Cherry biome id.
     */
    public static Biome projectSurfaceBiome(Biome nativeBiome) {
        if (nativeBiome == null) {
            return null;
        }
        if (isCherryBiome(nativeBiome)) {
            return nativeBiome;
        }
        if (isNuclearWastelandBiome(nativeBiome)) {
            return nativeBiome;
        }
        if (isMagicalForestBiome(nativeBiome)) {
            return nativeBiome;
        }
        ResourceLocation id = nativeBiome.getRegistryName();
        if (id == null) {
            return null;
        }
        String domain = id.getResourceDomain().toLowerCase(java.util.Locale.ROOT);
        String path = id.getResourcePath().toLowerCase(java.util.Locale.ROOT);
        boolean cavesBiome = "cavesnotcliffs".equals(domain)
                || "cavebiomes".equals(domain);
        if (cavesBiome && "meadow".equals(path)
                && cherryProjectionInstalled && cherryProjection != null) {
            return cherryProjection;
        }
        if (cavesBiome && "desert".equals(path)
                && wastelandProjectionInstalled && wastelandProjection != null) {
            return wastelandProjection;
        }
        if (cavesBiome && "forest".equals(path)
                && magicalForestProjectionInstalled && magicalForestProjection != null) {
            return magicalForestProjection;
        }
        return null;
    }

    private static Biome externalBiomeForNative(Biome nativeBiome) {
        Biome projected = projectSurfaceBiome(nativeBiome);
        if (projected != null) {
            return projected;
        }
        return isExternalBiome(nativeBiome) ? nativeBiome : null;
    }

    /**
     * Runs the external biome's normal decorator for a native Caves projection.
     * Reflection is resolved once per generator class, not once per block query.
     */
    public static boolean decorateNativeProjection(Object generator, int chunkX, int chunkZ) {
        if (generator == null) {
            return false;
        }
        try {
            cacheGeneratorAccessors(generator.getClass());
            Field worldField = cachedWorldField;
            Method registered = cachedRegisteredBiomeMethod;
            if (worldField == null || registered == null) {
                return false;
            }
            worldField.setAccessible(true);
            Object worldValue = worldField.get(generator);
            if (!(worldValue instanceof World)) {
                return false;
            }
            World world = (World) worldValue;
            int centerX = (chunkX << 4) + 16;
            int centerZ = (chunkZ << 4) + 16;
            int centerY = surfaceY(world, centerX, centerZ);
            if (centerY == Integer.MIN_VALUE) {
                centerY = 64;
            }
            Object value = registered.invoke(generator, centerX, centerY, centerZ);
            if (!(value instanceof Biome)) {
                return false;
            }
            Biome biome = externalBiomeForNative((Biome) value);
            if (biome == null) {
                return false;
            }
            Random random = DECORATION_RANDOM.get();
            long[] factors = decorationFactors(world);
            long xFactor = factors[0];
            long zFactor = factors[1];
            random.setSeed((long) chunkX * xFactor ^ (long) chunkZ * zFactor ^ world.getSeed());
            biome.decorate(world, random, new BlockPos(chunkX << 4, 0, chunkZ << 4));
            return true;
        } catch (Throwable failure) {
            if (!loggedDecorationFailure) {
                LOGGER.warn("Native Caves external biome decoration failed; disabling only this decoration pass",
                        failure);
                loggedDecorationFailure = true;
            }
            // The legacy overlay is filtered, so do not run it a second time after a failure.
            return true;
        }
    }

    /**
     * True when the old GenLayer overlay would decorate an external biome even
     * though Caves' native climate sampler selected another biome. In that case
     * the old decorator must be suppressed, otherwise Cherry trees are placed on
     * snowy slopes while the actual native biome is not Cherry Grove.
     */
    public static boolean suppressLegacyExternalDecoration(Object generator,
            int chunkX, int chunkZ) {
        if (generator == null) {
            return false;
        }
        try {
            cacheGeneratorAccessors(generator.getClass());
            Method registered = cachedRegisteredBiomeMethod;
            if (registered != null) {
                int sampleX = (chunkX << 4) + 16;
                int sampleZ = (chunkZ << 4) + 16;
                Field worldField = cachedWorldField;
                Object worldValue = worldField == null ? null : worldField.get(generator);
                int sampleY = worldValue instanceof World
                        ? surfaceY((World) worldValue, sampleX, sampleZ) : 64;
                if (sampleY == Integer.MIN_VALUE) {
                    sampleY = 64;
                }
                Object nativeValue = registered.invoke(generator, sampleX, sampleY, sampleZ);
                if (nativeValue instanceof Biome
                        && externalBiomeForNative((Biome) nativeValue) != null) {
                    return false;
                }
            }
            Field overlayField = cachedOverlayField;
            if (overlayField == null) {
                return false;
            }
            Object overlay = overlayField.get(generator);
            if (overlay == null) {
                return false;
            }
            Method moddedBiomeAt = findMethod(overlay.getClass(), "moddedBiomeAt",
                    int.class, int.class);
            if (moddedBiomeAt == null) {
                return false;
            }
            Object overlayValue = moddedBiomeAt.invoke(overlay,
                    (chunkX << 4) + 16, (chunkZ << 4) + 16);
            return overlayValue instanceof Biome
                    && isExternalBiome((Biome) overlayValue);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static long[] decorationFactors(World world) {
        synchronized (DECORATION_FACTORS) {
            long[] factors = DECORATION_FACTORS.get(world);
            if (factors != null) {
                return factors;
            }
            Random random = new Random(world.getSeed());
            factors = new long[] {
                    random.nextLong() / 2L * 2L + 1L,
                    random.nextLong() / 2L * 2L + 1L
            };
            DECORATION_FACTORS.put(world, factors);
            return factors;
        }
    }

    private static void cacheGeneratorAccessors(Class<?> type) {
        if (cachedGeneratorType == type) {
            return;
        }
        synchronized (CavesNotCliffsNativeProjectionCompat.class) {
            if (cachedGeneratorType == type) {
                return;
            }
            cachedWorldField = findField(type, "world");
            if (cachedWorldField != null) {
                cachedWorldField.setAccessible(true);
            }
            cachedOverlayField = null;
            cachedColumnsField = findField(type, "columns");
            if (cachedColumnsField != null) {
                cachedColumnsField.setAccessible(true);
            }
            cachedBiomesField = findField(type, "biomes");
            if (cachedBiomesField != null) {
                cachedBiomesField.setAccessible(true);
            }
            cachedBiomeManagerField = findFieldByTypeName(type,
                    "net.celestiald.cavesnotcliffs.worldgen.v118.V118BiomeManager");
            if (cachedBiomeManagerField != null) {
                cachedBiomeManagerField.setAccessible(true);
            }
            cachedBiomeManagerOwner = type;
            for (Class<?> current = type; current != null && cachedOverlayField == null;
                    current = current.getSuperclass()) {
                for (Field field : current.getDeclaredFields()) {
                    if (field.getType().getName().endsWith("ModdedBiomeOverlay")) {
                        field.setAccessible(true);
                        cachedOverlayField = field;
                        break;
                    }
                }
            }
            cachedRegisteredBiomeMethod = findMethod(type, "getRegisteredVirtualBiome",
                    int.class, int.class, int.class);
            cachedColumnMethod = cachedColumnsField == null ? null
                    : findMethod(cachedColumnsField.getType(), "column", int.class, int.class);
            if (cachedColumnMethod == null && cachedColumnsField != null) {
                // Current Caves uses TerrainColumnCache#get; older builds used
                // the source-compatible column name.
                cachedColumnMethod = findMethod(cachedColumnsField.getType(), "get",
                        int.class, int.class);
            }
            Class<?> columnType = cachedColumnMethod == null
                    ? null : cachedColumnMethod.getReturnType();
            cachedSurfaceBiomeIdMethod = columnType == null ? null
                    : findMethod(columnType, "surfaceBiomeId", int.class, int.class);
            cachedBiomeForIdMethod = cachedBiomesField == null ? null
                    : findMethod(cachedBiomesField.getType(), "biomeFor", int.class);
            cachedBiomeForNativeMethod = null;
            cachedGeneratorType = type;
        }
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... parameters) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Method method = current.getDeclaredMethod(name, parameters);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                // Search the superclass.
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }
}
