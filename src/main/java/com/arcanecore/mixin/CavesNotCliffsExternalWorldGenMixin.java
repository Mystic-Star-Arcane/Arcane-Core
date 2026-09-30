package com.arcanecore.mixin;

import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/**
 * Restores Forge's external IWorldGenerator handoff for Caves' native
 * generator. Caves owns the normal populate pipeline, so the vanilla 1.12
 * dispatcher is otherwise skipped and add-ons such as Ore Stone Variants
 * never receive a world-generation callback.
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118ChunkGenerator",
        remap = false, priority = 1100)
public abstract class CavesNotCliffsExternalWorldGenMixin {
    @Shadow @Final private World world;

    @Unique
    private static volatile Method arcaneCore$generateWorld;
    @Unique
    private static volatile boolean arcaneCore$lookupComplete;

    @Inject(method = "populate(II)V", at = @At("RETURN"),
            require = 0, remap = false)
    private void arcaneCore$runForgeWorldGenerators(int chunkX, int chunkZ,
            CallbackInfo ci) {
        if (world == null || world.isRemote) {
            return;
        }
        IChunkProvider provider = world.getChunkProvider();
        if (provider == null) {
            return;
        }
        Method dispatcher = arcaneCore$dispatcher();
        if (dispatcher == null) {
            return;
        }
        try {
            dispatcher.invoke(null, chunkX, chunkZ, world,
                    (IChunkGenerator) (Object) this, provider);
        } catch (Throwable ignored) {
            // A third-party generator must not break Caves' native population.
        }
    }

    @Unique
    private static Method arcaneCore$dispatcher() {
        if (arcaneCore$lookupComplete) {
            return arcaneCore$generateWorld;
        }
        synchronized (CavesNotCliffsExternalWorldGenMixin.class) {
            if (arcaneCore$lookupComplete) {
                return arcaneCore$generateWorld;
            }
            try {
                Class<?> registry = Class.forName(
                        "net.minecraftforge.fml.common.registry.GameRegistry");
                for (Method candidate : registry.getMethods()) {
                    Class<?>[] parameters = candidate.getParameterTypes();
                    if (!"generateWorld".equals(candidate.getName())
                            || parameters.length != 5
                            || parameters[0] != int.class
                            || parameters[1] != int.class
                            || !World.class.isAssignableFrom(parameters[2])
                            || !IChunkGenerator.class.isAssignableFrom(parameters[3])
                            || !IChunkProvider.class.isAssignableFrom(parameters[4])) {
                        continue;
                    }
                    candidate.setAccessible(true);
                    arcaneCore$generateWorld = candidate;
                    break;
                }
            } catch (Throwable ignored) {
                arcaneCore$generateWorld = null;
            }
            arcaneCore$lookupComplete = true;
            return arcaneCore$generateWorld;
        }
    }
}
