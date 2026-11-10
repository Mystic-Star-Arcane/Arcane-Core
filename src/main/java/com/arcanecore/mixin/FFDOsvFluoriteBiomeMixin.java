package com.arcanecore.mixin;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import org.apache.logging.log4j.LogManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserves the OSV mountain restriction for the migrated fluorite ore. */
@Pseudo
@Mixin(targets = "xy177.farmersfuturedelight.common.worldgen.WorldGenModernOres", remap = false)
public abstract class FFDOsvFluoriteBiomeMixin {
    @Unique
    private static final ResourceLocation arcaneCore$fluorite = new ResourceLocation(
            "farmers_future_delight", "deepslate_compat_fluorite_ore");
    @Unique
    private static final AtomicBoolean arcaneCore$reportedFailure = new AtomicBoolean();
    @Unique
    private static final ClassValue<Method> arcaneCore$biomeMethods = new ClassValue<Method>() {
        @Override
        protected Method computeValue(Class<?> accessClass) {
            try {
                Class<?> contract = Class.forName(
                        "xy177.farmersfuturedelight.common.worldgen.WorldGenModernOres$Access",
                        false, accessClass.getClassLoader());
                return contract.getMethod("getBiome", int.class, int.class);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("FFD worldgen biome access is unavailable", error);
            }
        }
    };

    @Inject(method = "generateCompatVein", at = @At("HEAD"), cancellable = true,
            require = 0, remap = false)
    private void arcaneCore$restrictMigratedFluorite(int x, int y, int z, int size,
            IBlockState replacement, int minY, int maxY, float discard,
            @Coerce Object access, @Coerce Object random, CallbackInfo callback) {
        if (replacement == null || !arcaneCore$fluorite.equals(
                replacement.getBlock().getRegistryName())) {
            return;
        }
        try {
            // OSV samples its biome at the origin of the generating chunk.
            Biome biome = (Biome) arcaneCore$biomeMethods.get(access.getClass())
                    .invoke(access, x & ~15, z & ~15);
            if (biome == null || !BiomeDictionary.hasType(biome, BiomeDictionary.Type.MOUNTAIN)) {
                callback.cancel();
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            if (arcaneCore$reportedFailure.compareAndSet(false, true)) {
                LogManager.getLogger("ArcaneCore OSV migration").error(
                        "Cannot check the fluorite biome; skipping fluorite generation", error);
            }
            callback.cancel();
        }
    }
}
