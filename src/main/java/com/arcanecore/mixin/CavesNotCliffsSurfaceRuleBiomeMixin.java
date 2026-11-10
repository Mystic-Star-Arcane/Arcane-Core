package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import com.arcanecore.compat.height.WorldHeightCompat;
import java.lang.reflect.Field;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Uses the surface climate for the top terrain samples while preserving 3-D caves below. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.worldgen.v118.V118TerrainColumnGenerator$MutableSurfaceAccess",
        remap = false, priority = 2100)
public abstract class CavesNotCliffsSurfaceRuleBiomeMixin {
    @Shadow @Final private int[] highestNonAir;
    @Shadow @Final private int minBlockX;
    @Shadow @Final private int minBlockZ;

    @Unique private final Object[] arcaneCore$surfaceBiomes = new Object[256];
    @Unique private final boolean[] arcaneCore$surfaceBiomeResolved = new boolean[256];
    @Unique private static volatile Field arcaneCore$biomeManagerField;

    @Inject(
            method = "biomeAt(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;",
            at = @At("RETURN"),
            cancellable = true,
            require = 1,
            remap = false
    )
    private void arcaneCore$resolveTopClimate(int blockX, int blockY, int blockZ,
            CallbackInfoReturnable<Object> cir) {
        int localX = blockX - minBlockX;
        int localZ = blockZ - minBlockZ;
        if (localX < 0 || localX >= 16 || localZ < 0 || localZ >= 16) {
            return;
        }

        int index = localZ * 16 + localX;
        int surfaceY = highestNonAir[index];
        if (surfaceY <= WorldHeightCompat.minY(null)
                || blockY < surfaceY - 1) {
            return;
        }

        if (!arcaneCore$surfaceBiomeResolved[index]) {
            Object biomeManager = arcaneCore$biomeManager();
            if (biomeManager != null) {
                Object biome = CaveBiomesSurfaceBiomeCompat.resolveNativeSurfaceBiome(
                        biomeManager, blockX, surfaceY, blockZ);
                if (biome != null) {
                    arcaneCore$surfaceBiomes[index] = biome;
                    arcaneCore$surfaceBiomeResolved[index] = true;
                }
            }
        }
        if (arcaneCore$surfaceBiomeResolved[index]) {
            cir.setReturnValue(arcaneCore$surfaceBiomes[index]);
        }
    }

    @Unique
    private Object arcaneCore$biomeManager() {
        try {
            Field field = arcaneCore$biomeManagerField;
            if (field == null) {
                synchronized (CavesNotCliffsSurfaceRuleBiomeMixin.class) {
                    field = arcaneCore$biomeManagerField;
                    if (field == null) {
                        field = this.getClass().getDeclaredField("biomeManager");
                        field.setAccessible(true);
                        arcaneCore$biomeManagerField = field;
                    }
                }
            }
            return field.get(this);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
