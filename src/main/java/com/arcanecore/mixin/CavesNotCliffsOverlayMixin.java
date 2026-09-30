package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps Cherry and Nuclear Wasteland out of Caves-Not-Cliffs' legacy 1.12
 * GenLayer overlay. Their placement is supplied by the native V1.18 mapper;
 * unrelated third-party biomes remain supported by the normal overlay.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.ModdedBiomeOverlay", remap = false,
        priority = 1300)
public abstract class CavesNotCliffsOverlayMixin {
    @Inject(
            method = "overlay(Lnet/minecraft/world/biome/Biome;Lnet/minecraft/world/biome/Biome;)"
                    + "Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private static void arcane_core$disableLegacyExternalOverlay(
            Biome projected, Biome vanilla, CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        if (CavesNotCliffsNativeProjectionCompat.isExternalBiome(vanilla)) {
            cir.setReturnValue(projected);
        }
    }

    @Inject(
            method = "moddedBlockBiomes(IIII)[Lnet/minecraft/world/biome/Biome;",
            at = @At("RETURN"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcane_core$removeExternalBlockOverlay(
            int blockX, int blockZ, int width, int length,
            CallbackInfoReturnable<Biome[]> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        Biome[] result = cir.getReturnValue();
        if (result == null) {
            return;
        }
        for (int index = 0; index < result.length; ++index) {
            if (CavesNotCliffsNativeProjectionCompat.isExternalBiome(result[index])) {
                result[index] = null;
            }
        }
        cir.setReturnValue(result);
    }

    @Inject(
            method = "moddedBiomeAt(II)Lnet/minecraft/world/biome/Biome;",
            at = @At("RETURN"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcane_core$removeExternalCenterOverlay(
            int blockX, int blockZ, CallbackInfoReturnable<Biome> cir) {
        if (!com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsPerformanceCompat
                .isServerThread()) {
            return;
        }
        if (CavesNotCliffsNativeProjectionCompat.isExternalBiome(cir.getReturnValue())) {
            cir.setReturnValue(null);
        }
    }

}
