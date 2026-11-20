package thaumcraft.common.lib.utils;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Models the original six-neighbor material and solid-face support rule. */
public final class BlockUtils {
    public static boolean isBlockTouching(IBlockAccess world, BlockPos pos, Material material, boolean solid) {
        for (int[] direction : new int[][] {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}}) {
            IBlockState neighbor = world.getBlockState(pos.add(direction[0], direction[1], direction[2]));
            if (neighbor.getMaterial() == material && (!solid || neighbor.getBlock().solid)) return true;
        }
        return false;
    }
}
