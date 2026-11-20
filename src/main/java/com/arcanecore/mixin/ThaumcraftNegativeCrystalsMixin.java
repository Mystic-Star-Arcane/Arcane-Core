package com.arcanecore.mixin;

import com.arcanecore.compat.thaumcraft.UndergroundCrystals;
import java.util.Random;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs only inside Thaumcraft's permitted crystal-generation branch. */
@Pseudo
@Mixin(targets = "thaumcraft.common.world.ThaumcraftWorldGenerator", remap = false)
public abstract class ThaumcraftNegativeCrystalsMixin {
    @Inject(method = "generateOres(Lnet/minecraft/world/World;Ljava/util/Random;IIZ)V",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;round(F)I", ordinal = 0),
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Lthaumcraft/common/config/ModConfig$CONFIG_WORLD;generateCrystals:Z")),
            require = 1, allow = 1, remap = false)
    private void arcaneCore$negativeCrystals(World world, Random random, int chunkX, int chunkZ,
            boolean newGen, CallbackInfo callback) {
        // The original branch already checks configuration, regeneration and blacklists.
        // ThaumcraftFix's optional feature filter also runs before this point.
        UndergroundCrystals.generate(world, chunkX, chunkZ);
    }
}
