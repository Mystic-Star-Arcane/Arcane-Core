package com.arcanecore.mixin;

import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the native Caves-Not-Cliffs climate projection authoritative.
 * The legacy overlay is based on the 1.12 X/Z biome layer and can overwrite
 * the native 1.18 climate result a second time, producing unrelated biomes.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.ModdedBiomeOverlay",
        remap = false, priority = 2500)
public abstract class CavesNotCliffsDisableLegacyBiomeProviderOverlayMixin {

    @Inject(method = "overlayForGeneration([Lnet/minecraft/world/biome/Biome;IIII)[Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void arcaneCore$keepGenerationProjection(
            net.minecraft.world.biome.Biome[] base,
            int quartX, int quartZ, int width, int height,
            CallbackInfoReturnable<net.minecraft.world.biome.Biome[]> cir) {
        cir.setReturnValue(base);
    }

    @Inject(method = "overlayBlock([Lnet/minecraft/world/biome/Biome;IIII)[Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void arcaneCore$keepBlockProjection(
            net.minecraft.world.biome.Biome[] base,
            int blockX, int blockZ, int width, int length,
            CallbackInfoReturnable<net.minecraft.world.biome.Biome[]> cir) {
        cir.setReturnValue(base);
    }

    @Inject(method = "moddedBlockBiomes(IIII)[Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void arcaneCore$disableModdedBlockOverlay(
            int blockX, int blockZ, int width, int length,
            CallbackInfoReturnable<net.minecraft.world.biome.Biome[]> cir) {
        cir.setReturnValue(null);
    }

    @Inject(method = "moddedBiomeAt(II)Lnet/minecraft/world/biome/Biome;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void arcaneCore$disableModdedBiomeAt(
            int blockX, int blockZ,
            CallbackInfoReturnable<net.minecraft.world.biome.Biome> cir) {
        cir.setReturnValue(null);
    }

    @Inject(method = "isEnabled()Z", at = @At("HEAD"), cancellable = true,
            remap = false, require = 0)
    private void arcaneCore$disableLegacyOverlay(
            CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

}
