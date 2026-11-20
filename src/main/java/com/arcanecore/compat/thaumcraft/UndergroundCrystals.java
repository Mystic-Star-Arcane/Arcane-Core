package com.arcanecore.compat.thaumcraft;

import com.arcanecore.compat.height.ExtendedWorldgenScope;
import com.arcanecore.compat.height.WorldHeightCompat;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.blocks.world.ore.ShardType;
import thaumcraft.common.config.ModConfig;
import thaumcraft.common.lib.utils.BlockUtils;
import thaumcraft.common.world.biomes.BiomeHandler;

/** A negative-height counterpart to Thaumcraft's native crystal clusters. */
public final class UndergroundCrystals {
    private UndergroundCrystals() {
    }

    public static void generate(World world, int chunkX, int chunkZ) {
        if (world.isRemote) return;
        try (AutoCloseable ignored = ExtendedWorldgenScope.enter()) {
            int minY = WorldHeightCompat.minY(world);
            float density = ModConfig.CONFIG_WORLD.oreDensity / 100.0F;
            if (minY >= -2 || density <= 0.0F) return;

            // Keep the native generator's random stream and positive-height output intact.
            Random random = new Random(world.getSeed() ^ 0x5443435259535441L
                    ^ (long) chunkX * 341873128712L ^ (long) chunkZ * 132897987541L);
            int attempts = Math.round(8.0F * density);
            int maxCrystals = Math.round(64.0F * density);
            int count = 0;
            for (int attempt = 0; attempt < attempts; attempt++) {
                int x = chunkX * 16 + 2 + random.nextInt(13);
                int z = chunkZ * 16 + 2 + random.nextInt(13);
                int y = minY + 1 + random.nextInt(-minY - 2);
                BlockPos center = new BlockPos(x, y, z);
                int metadata = random.nextInt(6);
                if (random.nextInt(3) == 0) {
                    Aspect aspect = BiomeHandler.getRandomBiomeTag(
                            Biome.getIdForBiome(world.getBiome(center)), random);
                    metadata = aspect == null ? random.nextInt(6) : ShardType.getMetaByAspect(aspect);
                }
                Block crystal = ShardType.byMetadata(metadata).getOre();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (random.nextInt(3) == 0) continue;
                            BlockPos pos = center.add(dx, dy, dz);
                            IBlockState state = world.getBlockState(pos);
                            if (state.getMaterial().isLiquid()
                                    || (!world.isAirBlock(pos) && !state.getBlock().isReplaceable(world, pos))
                                    || !BlockUtils.isBlockTouching(world, pos, Material.ROCK, true)) continue;
                            int amount = 1 + random.nextInt(3);
                            if (world.setBlockState(pos, crystal.getStateFromMeta(amount), 2)) count += amount;
                        }
                    }
                }
                if (count > maxCrystals) break;
            }
        } catch (RuntimeException | Error error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException("Could not restore Thaumcraft crystal generation height", error);
        }
    }
}
