package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CavesNotCliffsNativeProjectionCompat;
import net.minecraft.world.biome.Biome;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Projects native Caves biome slots through provider queries used by search tools. */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118BiomeProvider", remap = false)
public abstract class CavesNotCliffsBiomeProviderProjectionMixin {
    @Inject(method = "getBiome", at = @At("RETURN"), cancellable = true,
            require = 0, remap = false)
    private void arcaneCore$projectSingle(CallbackInfoReturnable<Biome> cir) {
        Biome projected = CavesNotCliffsNativeProjectionCompat
                .projectSurfaceBiome(cir.getReturnValue());
        if (projected != null) {
            cir.setReturnValue(projected);
        }
    }

    @Inject(method = {
            "getBiomes",
            "func_76931_a",
            "getBiomesForGeneration",
            "func_76937_a"
    },
            at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void arcaneCore$projectArray(CallbackInfoReturnable<Biome[]> cir) {
        Biome[] values = cir.getReturnValue();
        if (values == null) {
            return;
        }
        for (int i = 0; i < values.length; ++i) {
            Biome projected = CavesNotCliffsNativeProjectionCompat
                    .projectSurfaceBiome(values[i]);
            if (projected != null) {
                values[i] = projected;
            }
        }
    }

    @Inject(method = {"getBiomesToSpawnIn", "func_76932_a"}, at = @At("RETURN"),
            cancellable = true, require = 0, remap = false)
    private void arcaneCore$projectSpawnBiomes(
            CallbackInfoReturnable<List<Biome>> cir) {
        List<Biome> values = cir.getReturnValue();
        if (values == null) {
            return;
        }
        for (int i = 0; i < values.size(); ++i) {
            Biome projected = CavesNotCliffsNativeProjectionCompat
                    .projectSurfaceBiome(values.get(i));
            if (projected != null) {
                values.set(i, projected);
            }
        }
    }
}
