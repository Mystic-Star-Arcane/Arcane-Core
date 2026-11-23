package com.arcanecore.compat.xray;

import com.xray.Configuration;
import com.xray.XRay;
import com.xray.reference.block.BlockData;
import com.xray.reference.block.BlockInfo;
import com.xray.utils.WorldRegion;
import com.xray.xray.Controller;
import com.xray.xray.Render;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** XRay's original region/filter behaviour, independent of chunk-section array ordering. */
public final class XRayHeightScan {
    private XRayHeightScan() { }

    public static int[] verticalBounds(int playerY, int worldMin, int worldMaxExclusive) {
        return new int[]{(int) Math.max(worldMin, (long) playerY - 92),
                (int) Math.min((long) worldMaxExclusive - 1, (long) playerY + 32)};
    }

    public static void scan(WorldRegion region) {
        World world = XRay.mc.world;
        EntityPlayerSP player = XRay.mc.player;
        if (world == null || player == null || Thread.currentThread().isInterrupted()) return;
        Vec3d playerPos = player.getPositionVector();
        Selection selection = new Selection(Controller.getBlockStore().getStore(), Controller.blackList);
        List<BlockInfo> found = new ArrayList<>();
        int radius = Controller.getRadius();
        boolean fade = Configuration.shouldFade;

        for (int chunkX = region.minChunkX; !selection.isEmpty() && chunkX <= region.maxChunkX; chunkX++) {
            for (int chunkZ = region.minChunkZ; chunkZ <= region.maxChunkZ; chunkZ++) {
                if (Thread.currentThread().isInterrupted() || world != XRay.mc.world
                        || !Controller.drawOres()) return;
                // Never create/load a chunk from the background search thread.
                Chunk chunk = world.getChunkProvider().getLoadedChunk(chunkX, chunkZ);
                if (chunk == null || !chunk.isLoaded()) continue;
                appendSections(chunk.getBlockStorageArray(), chunkX, chunkZ,
                        region.minX, region.maxX, region.minY, region.maxY, region.minZ, region.maxZ,
                        selection, playerPos, radius, fade, found);
            }
        }
        found.sort((a, b) -> Double.compare(distanceSq(b, playerPos), distanceSq(a, playerPos)));
        if (Thread.currentThread().isInterrupted() || world != XRay.mc.world
                || !Controller.drawOres()) return;
        synchronized (Render.ores) {
            Render.ores.clear();
            Render.ores.addAll(found);
        }
    }

    /** FFD appends negative sections after vanilla sections; array indices are not section Y. */
    public static void appendSections(ExtendedBlockStorage[] storage, int chunkX, int chunkZ,
            int minX, int maxX, int minY, int maxY, int minZ, int maxZ,
            Selection selection, Vec3d player, int radius, boolean fade, List<BlockInfo> found) {
        if (storage == null || minY > maxY) return;
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        int lowX = Math.max(0, minX - baseX), highX = Math.min(15, maxX - baseX);
        int lowZ = Math.max(0, minZ - baseZ), highZ = Math.min(15, maxZ - baseZ);
        for (ExtendedBlockStorage section : storage) {
            if (Thread.currentThread().isInterrupted()) return;
            if (section == null || section.isEmpty()) continue;
            int baseY = section.getYLocation();
            int lowY = Math.max(0, minY - baseY), highY = Math.min(15, maxY - baseY);
            if (lowY > highY) continue;
            for (int x = lowX; x <= highX; x++) {
                for (int y = lowY; y <= highY; y++) {
                    for (int z = lowZ; z <= highZ; z++) {
                        int[] color = selection.color(section.get(x, y, z));
                        if (color == null) continue;
                        int worldX = baseX + x, worldY = baseY + y, worldZ = baseZ + z;
                        double alpha = 255;
                        if (fade) {
                            double dx = worldX - player.x, dy = worldY - player.y, dz = worldZ - player.z;
                            alpha = Math.max(0, (1 - Math.sqrt(dx * dx + dy * dy + dz * dz)
                                    / Math.max(1, radius)) * 255);
                        }
                        found.add(new BlockInfo(worldX, worldY, worldZ, color, alpha));
                    }
                }
            }
        }
    }

    private static double distanceSq(BlockInfo block, Vec3d player) {
        double dx = block.getX() - player.x, dy = block.getY() - player.y, dz = block.getZ() - player.z;
        return dx * dx + dy * dy + dz * dz;
    }

    /** Resolve strings/colours once per encountered state, not once per scanned block. */
    public static final class Selection {
        private final Map<String, BlockData> blocks;
        private final Collection<?> blacklist;
        private final Map<IBlockState, int[]> colors = new IdentityHashMap<>();

        public Selection(Map<String, BlockData> blocks, Collection<?> blacklist) {
            this.blocks = new HashMap<>(blocks);
            this.blacklist = new ArrayList<>(blacklist);
        }

        public boolean isEmpty() {
            return blocks.isEmpty();
        }

        private int[] color(IBlockState state) {
            if (colors.containsKey(state)) return colors.get(state);
            int[] result = null;
            Block block = state.getBlock();
            if (!blacklist.contains(block)) {
                String key = state.toString();
                BlockData data = blocks.containsKey(key) ? blocks.get(key)
                        : blocks.get(block.getDefaultState().toString());
                if (data != null && data.isDrawing()) result = data.getColor().getColor();
            }
            colors.put(state, result);
            return result;
        }
    }
}
