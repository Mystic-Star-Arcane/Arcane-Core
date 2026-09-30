package com.arcanecore.mixin;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;

/**
 * Filters the vertical/modded overlay before it is copied into a generated
 * surface biome array. Lush Caves and Dripstone Caves are vertical biomes and
 * must never become the two-dimensional surface biome. External surface biomes
 * are also rejected when their native base cell is water.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.ModdedBiomeOverlay",
        remap = false, priority = 2000)
public abstract class CavesNotCliffsSurfaceBiomeOverlayMixin {
    @Inject(
            method = "overlayForGeneration",
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$filterSurfaceOverlay(
            Biome[] base, int quartX, int quartZ, int width, int height,
            CallbackInfoReturnable<Biome[]> cir) {
        Biome[] result = cir.getReturnValue();
        if (result == null || base == null) {
            return;
        }
        int length = Math.min(result.length, base.length);
        Biome[] filtered = null;
        for (int index = 0; index < length; ++index) {
            Biome candidate = result[index];
            if (!arcaneCore$mustRestore(candidate, base[index])) {
                continue;
            }
            if (filtered == null) {
                filtered = result.clone();
            }
            filtered[index] = base[index];
        }
        if (filtered != null) {
            cir.setReturnValue(filtered);
        }
    }

    private static boolean arcaneCore$mustRestore(Biome candidate, Biome base) {
        if (candidate == null) {
            return false;
        }
        if (arcaneCore$isCaveBiome(candidate)) {
            return true;
        }
        if (!arcaneCore$isExternalSurfaceBiome(candidate)) {
            return false;
        }
        // The legacy overlay may report Cherry Grove for an arbitrary climate
        // cell. Only accept it when the native Caves projection selected the
        // Cherry slot; otherwise the native base biome must remain authoritative.
        if (arcaneCore$isCherryBiome(candidate)
                && !arcaneCore$isCherryProjectionBase(base)) {
            return true;
        }
        if (arcaneCore$isMagicalForestBiome(candidate)
                && !arcaneCore$isMagicalForestProjectionBase(base)) {
            return true;
        }
        return base == null || arcaneCore$isWaterBiome(base)
                || arcaneCore$isCaveBiome(base);
    }

    private static boolean arcaneCore$isCherryBiome(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.contains("cherry");
    }

    private static boolean arcaneCore$isMagicalForestBiome(Biome biome) {
        return arcaneCore$id(biome).endsWith(":magical_forest");
    }

    private static boolean arcaneCore$isCherryProjectionBase(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.equals("cavesnotcliffs:meadow")
                || id.equals("cavebiomes:meadow");
    }

    private static boolean arcaneCore$isMagicalForestProjectionBase(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.endsWith(":magical_forest") || id.endsWith(":forest");
    }

    private static boolean arcaneCore$isExternalSurfaceBiome(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.contains("cherry_grove") || id.contains("cherry")
                || id.endsWith(":magical_forest");
    }

    private static boolean arcaneCore$isCaveBiome(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.endsWith(":lush_caves") || id.endsWith(":dripstone_caves")
                || id.endsWith(":lushcaves") || id.endsWith(":dripstonecaves");
    }

    private static boolean arcaneCore$isWaterBiome(Biome biome) {
        String id = arcaneCore$id(biome);
        return id.contains("ocean") || id.contains("river") || id.contains("sea")
                || id.endsWith(":beach") || id.endsWith(":shore");
    }

    private static String arcaneCore$id(Biome biome) {
        ResourceLocation name = biome.getRegistryName();
        if (name != null) {
            return name.toString().toLowerCase(Locale.ROOT);
        }
        String text = biome.getBiomeName();
        return text == null ? "" : text.toLowerCase(Locale.ROOT);
    }
}
