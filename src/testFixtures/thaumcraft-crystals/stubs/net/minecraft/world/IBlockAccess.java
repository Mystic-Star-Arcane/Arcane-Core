package net.minecraft.world;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;

public interface IBlockAccess {
    IBlockState getBlockState(BlockPos pos);
}
