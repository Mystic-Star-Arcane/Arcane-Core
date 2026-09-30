package com.arcanecore.compat.cavesnotcliffs;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads and writes chunk biomes through RoughlyEnoughIDs when it is present.
 *
 * <p>REID intentionally makes vanilla {@code Chunk#getBiomeArray()} return an
 * error-filled byte array. That protects callers which still assume the old
 * 0..255 biome range, but it also means compatibility code must use REID's
 * integer accessor instead of converting the byte array back to Biome objects.
 * This bridge keeps the dependency optional and falls back to vanilla on
 * installations without REID.</p>
 */
public final class ReidBiomeCompat {
    private static final Map<Integer, Biome> BIOME_BY_ID =
            new ConcurrentHashMap<Integer, Biome>();
    private static final ThreadLocal<StagedBiomes> STAGED =
            new ThreadLocal<StagedBiomes>();

    private static volatile boolean reidChecked;
    private static volatile Object reidApi;
    private static volatile Method reidGetAccessor;
    private static volatile Method reidReplaceBiomes;
    private static volatile Method accessorGetBiomeId;

    private ReidBiomeCompat() {
    }

    public static boolean isAvailable() {
        resolveReid();
        return reidApi != null;
    }

    /** Stages the final Caves surface array for the subsequent Chunk write. */
    public static void stageBiomeIds(int[] ids, int chunkX, int chunkZ) {
        if (!isAvailable() || ids == null) {
            STAGED.remove();
            return;
        }
        STAGED.set(new StagedBiomes(ids.clone(), chunkX, chunkZ));
    }

    /** Applies a staged array when REID's intercepted setBiomeArray is called. */
    public static boolean applyStagedBiomeIds(Chunk chunk) {
        StagedBiomes staged = STAGED.get();
        if (staged == null) {
            return false;
        }
        STAGED.remove();
        if (chunk == null || chunk.x != staged.chunkX || chunk.z != staged.chunkZ) {
            return false;
        }
        return replaceBiomeIds(chunk, staged.ids);
    }

    /** Writes the full extended array without passing through Chunk#setBiomeArray. */
    public static boolean replaceBiomeIds(Chunk chunk, int[] ids) {
        if (chunk == null || ids == null || !isAvailable()) {
            return false;
        }
        resolveReid();
        try {
            reidReplaceBiomes.invoke(reidApi, chunk, (Object) ids);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static Biome biomeAt(Chunk chunk, int localX, int localZ) {
        int id = biomeIdAt(chunk, localX, localZ);
        return biomeFromId(id);
    }

    public static int biomeIdAt(Chunk chunk, int localX, int localZ) {
        if (chunk == null) {
            return -1;
        }
        resolveReid();
        if (reidApi != null) {
            try {
                Object accessor = reidGetAccessor.invoke(reidApi, chunk);
                return ((Number) accessorGetBiomeId.invoke(accessor,
                        localX & 15, localZ & 15)).intValue();
            } catch (Throwable ignored) {
                // REID's byte array is intentionally an error-biome facade;
                // never fall back to it when the extended API is present.
                return -1;
            }
        }
        try {
            byte[] biomes = chunk.getBiomeArray();
            int index = ((localZ & 15) << 4) | (localX & 15);
            return biomes == null || index >= biomes.length
                    ? -1 : biomes[index] & 0xFF;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    public static Biome biomeFromId(int id) {
        if (id < 0) {
            return null;
        }
        Biome cached = BIOME_BY_ID.get(Integer.valueOf(id));
        if (cached != null) {
            return cached;
        }
        Biome biome = forgeRegistryBiome(id);
        if (!isErrorBiome(biome)) {
            BIOME_BY_ID.put(Integer.valueOf(id), biome);
            return biome;
        }
        try {
            biome = Biome.REGISTRY.getObjectById(id);
        } catch (Throwable ignored) {
            biome = null;
        }
        if (!isErrorBiome(biome)) {
            BIOME_BY_ID.put(Integer.valueOf(id), biome);
            return biome;
        }
        // Some REID/Forge combinations expose the extended integer in the
        // chunk container before getObjectById() has been widened. Resolve it
        // from the registered objects as a final, cached fallback.
        for (Biome candidate : Biome.REGISTRY) {
            if (candidate != null && !isErrorBiome(candidate)
                    && Biome.getIdForBiome(candidate) == id) {
                BIOME_BY_ID.put(Integer.valueOf(id), candidate);
                return candidate;
            }
        }
        return null;
    }

    private static Biome forgeRegistryBiome(int id) {
        try {
            Class<?> gameData = Class.forName("net.minecraftforge.registries.GameData");
            Field biomesField = gameData.getDeclaredField("BIOMES");
            biomesField.setAccessible(true);
            Object registryName = biomesField.get(null);
            Object registry = null;
            for (Method method : gameData.getMethods()) {
                if (!"getWrapper".equals(method.getName())
                        || method.getParameterTypes().length != 1) {
                    continue;
                }
                try {
                    registry = method.invoke(null, registryName);
                    if (registry != null) {
                        break;
                    }
                } catch (Throwable ignored) {
                    // Try the next overload.
                }
            }
            if (registry == null) {
                return null;
            }
            for (Method method : registry.getClass().getMethods()) {
                if (!"getValue".equals(method.getName())
                        || method.getParameterTypes().length != 1
                        || method.getParameterTypes()[0] != int.class) {
                    continue;
                }
                Object value = method.invoke(registry, id);
                return value instanceof Biome ? (Biome) value : null;
            }
        } catch (Throwable ignored) {
            // Forge's registry shape differs slightly between 1.12 loaders.
        }
        return null;
    }

    public static boolean isErrorBiome(Biome biome) {
        if (biome == null) {
            return true;
        }
        ResourceLocation name = biome.getRegistryName();
        return name != null && "jeid".equals(name.getResourceDomain())
                && "error_biome".equals(name.getResourcePath());
    }

    private static void resolveReid() {
        if (reidChecked) {
            return;
        }
        synchronized (ReidBiomeCompat.class) {
            if (reidChecked) {
                return;
            }
            try {
                Class<?> apiType = Class.forName("tff.reid.api.BiomeApi");
                Field instance = apiType.getField("INSTANCE");
                reidApi = instance.get(null);
                reidGetAccessor = apiType.getMethod("getBiomeAccessor", Chunk.class);
                reidReplaceBiomes = apiType.getMethod("replaceBiomes", Chunk.class,
                        int[].class);
                Class<?> accessorType = Class.forName("tff.reid.api.biome.BiomeAccessor");
                accessorGetBiomeId = accessorType.getMethod("getBiomeId", int.class,
                        int.class);
            } catch (Throwable ignored) {
                reidApi = null;
            }
            reidChecked = true;
        }
    }

    private static final class StagedBiomes {
        private final int[] ids;
        private final int chunkX;
        private final int chunkZ;

        private StagedBiomes(int[] ids, int chunkX, int chunkZ) {
            this.ids = ids;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }
    }
}
