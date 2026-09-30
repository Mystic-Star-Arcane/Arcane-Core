package com.arcanecore.mixin;

import net.celestiald.cavebiomes.api.WorldHeightAPI;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.WorldGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/**
 * Mirrors the normal 1.12.2 biome ore passes into the negative section.
 *
 * <p>The context is captured from BiomeDecorator.decorate instead of being
 * guessed from fields. This is important because BiomeDecorator stores the
 * current chunk origin as two integers, not a BlockPos. The original positive
 * ore generator and each mod's WorldGenerator are still used unchanged.</p>
 */
@Pseudo
@Mixin(targets = "net.minecraft.world.biome.BiomeDecorator",
        remap = false, priority = 1200)
public abstract class CavesNotCliffsDeepOreGenerationMixin {
    @Unique
    private static final boolean arcaneCore$cavesPresent =
            arcaneCore$detectCavesNotCliffs();

    @Unique
    private final ThreadLocal<ArcaneDecorationContext> arcaneCore$decoration =
            new ThreadLocal<ArcaneDecorationContext>() {
                @Override
                protected ArcaneDecorationContext initialValue() {
                    return new ArcaneDecorationContext();
                }
            };

    @Inject(
            method = {"decorate", "func_180292_a"},
            at = @At("HEAD"),
            require = 0,
            remap = false
    )
    private void arcaneCore$beginDecoration(World world, Random random,
            net.minecraft.world.biome.Biome biome, BlockPos pos,
            CallbackInfo ci) {
        ArcaneDecorationContext context = arcaneCore$decoration.get();
        if (pos == null) {
            context.active = false;
            return;
        }
        context.chunkX = pos.getX();
        context.chunkZ = pos.getZ();
        context.active = true;
    }

    @Inject(
            method = {"decorate", "func_180292_a"},
            at = @At("RETURN"),
            require = 0,
            remap = false
    )
    private void arcaneCore$endDecoration(World world, Random random,
            net.minecraft.world.biome.Biome biome, BlockPos pos,
            CallbackInfo ci) {
        arcaneCore$decoration.remove();
    }

    @Inject(
            method = {"genStandardOre1", "func_76797_b"},
            at = @At("TAIL"),
            require = 0,
            remap = false
    )
    private void arcaneCore$mirrorStandardOre1(World world, Random random,
            int blockCount, WorldGenerator generator, int minHeight,
            int maxHeight, CallbackInfo ci) {
        if (!arcaneCore$canRun(world, random, generator, blockCount)
                || maxHeight <= minHeight) {
            return;
        }
        int deepMin = Math.max(WorldHeightAPI.getMinY(), -maxHeight);
        int deepMax = Math.min(0, -minHeight);
        if (deepMax <= deepMin) {
            return;
        }
        ArcaneDecorationContext context = arcaneCore$decoration.get();
        int range = deepMax - deepMin;
        for (int i = 0; i < blockCount; ++i) {
            generator.generate(world, random, new BlockPos(
                    context.chunkX + random.nextInt(16),
                    deepMin + random.nextInt(range),
                    context.chunkZ + random.nextInt(16)));
        }
    }

    @Inject(
            method = {"genStandardOre2", "func_76795_a"},
            at = @At("TAIL"),
            require = 0,
            remap = false
    )
    private void arcaneCore$mirrorStandardOre2(World world, Random random,
            int blockCount, WorldGenerator generator, int centerHeight,
            int spread, CallbackInfo ci) {
        if (!arcaneCore$canRun(world, random, generator, blockCount)
                || centerHeight <= 0 || spread <= 0) {
            return;
        }
        ArcaneDecorationContext context = arcaneCore$decoration.get();
        int minY = WorldHeightAPI.getMinY();
        for (int i = 0; i < blockCount; ++i) {
            int positiveY = centerHeight - spread
                    + random.nextInt(spread) + random.nextInt(spread);
            int deepY = -positiveY - 1;
            if (deepY < minY) {
                continue;
            }
            generator.generate(world, random, new BlockPos(
                    context.chunkX + random.nextInt(16), deepY,
                    context.chunkZ + random.nextInt(16)));
        }
    }

    @Unique
    private boolean arcaneCore$canRun(World world, Random random,
            WorldGenerator generator, int blockCount) {
        if (!arcaneCore$cavesPresent || world == null || random == null
                || generator == null || blockCount <= 0
                || WorldHeightAPI.getMinY() >= 0) {
            return false;
        }
        return arcaneCore$decoration.get().active;
    }

    @Unique
    private static boolean arcaneCore$detectCavesNotCliffs() {
        try {
            Class.forName("net.celestiald.cavesnotcliffs.core.CavesNotCliffsCorePlugin");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Unique
    private static final class ArcaneDecorationContext {
        private int chunkX;
        private int chunkZ;
        private boolean active;
    }
}
