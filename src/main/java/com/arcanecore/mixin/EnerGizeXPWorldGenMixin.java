package com.arcanecore.mixin;

import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/** Disables EnerGizeXP lead ore generation without touching other generators. */
@Pseudo
@Mixin(targets = "mods.favoslav.energizexp.world.WorldGenLeadOre", remap = false)
public abstract class EnerGizeXPWorldGenMixin {
    @Inject(
            method = "generate",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$disableLeadOreGeneration(
            Random random, int chunkX, int chunkZ, World world,
            IChunkGenerator chunkGenerator, IChunkProvider chunkProvider,
            CallbackInfo callbackInfo) {
        callbackInfo.cancel();
    }
}
