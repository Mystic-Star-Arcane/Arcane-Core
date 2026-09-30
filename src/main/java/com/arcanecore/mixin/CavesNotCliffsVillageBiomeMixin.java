package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keeps vanilla village piece material selection tied to the surface biome. */
@Mixin(value = net.minecraft.world.gen.structure.StructureVillagePieces.Start.class, remap = false)
public abstract class CavesNotCliffsVillageBiomeMixin {
    @Redirect(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/biome/BiomeProvider;getBiome(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/biome/Biome;)Lnet/minecraft/world/biome/Biome;"),
            require = 0,
            remap = false
    )
    private Biome arcaneCore$surfaceVillageBiome(BiomeProvider provider,
            BlockPos pos, Biome fallback) {
        Biome biome = provider.getBiome(pos, fallback);
        if (CavesNotCliffsNativeProjectionCompat.isNuclearWastelandBiome(biome)
                || CavesNotCliffsNativeProjectionCompat.isCavesDesertBiome(biome)) {
            return Biomes.DESERT;
        }
        return biome;
    }
}
