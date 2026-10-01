package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Keeps Caves' public two-dimensional biome provider separate from its
 * vertical underground biome volume. The provider historically sampled Y=64,
 * which is allowed to be a Lush/Dripstone quart in this world type.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118BiomeProvider",
        remap = false, priority = 2500)
public abstract class CavesNotCliffsSurfaceBiomeProviderMixin {
    @Redirect(
            method = {
                "getBiomes([Lnet/minecraft/world/biome/Biome;IIIIZ)"
                        + "[Lnet/minecraft/world/biome/Biome;",
                "func_76931_a([Lnet/minecraft/world/biome/Biome;IIIIZ)"
                        + "[Lnet/minecraft/world/biome/Biome;"
            },
            at = @At(value = "INVOKE", target =
                    "Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118BiomeManager;"
                            + "getBiome(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;"),
            remap = false,
            require = 0
    )
    @Coerce
    private Object arcaneCore$surfaceBlockBiome(@Coerce Object biomeManager,
            int blockX, int blockY, int blockZ) {
        return CaveBiomesSurfaceBiomeCompat.resolveNativeSurfaceBiome(
                biomeManager, blockX, blockY, blockZ);
    }

    @Redirect(
            method = {
                "getBiomesForGeneration([Lnet/minecraft/world/biome/Biome;IIII)"
                        + "[Lnet/minecraft/world/biome/Biome;",
                "func_76937_a([Lnet/minecraft/world/biome/Biome;IIII)"
                        + "[Lnet/minecraft/world/biome/Biome;",
                "areBiomesViable(IIILjava/util/List;)Z",
                "func_76940_a(IIILjava/util/List;)Z",
                "findBiomePosition(IIILjava/util/List;Ljava/util/Random;)"
                        + "Lnet/minecraft/util/math/BlockPos;",
                "func_180630_a(IIILjava/util/List;Ljava/util/Random;)"
                        + "Lnet/minecraft/util/math/BlockPos;"
            },
            at = @At(value = "INVOKE", target =
                    "Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118ClimateSampler;"
                            + "resolveQuart(III)Lnet/celestiald/cavesnotcliffs/worldgen/v118/V118Biome;"),
            remap = false,
            require = 0
    )
    @Coerce
    private Object arcaneCore$surfaceQuartBiome(@Coerce Object sampler,
            int quartX, int quartY, int quartZ) {
        return CaveBiomesSurfaceBiomeCompat.resolveNativeSurfaceBiomeFromSampler(
                sampler, quartX, quartY, quartZ);
    }
}
