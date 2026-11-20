package net.minecraft.block.state;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;

public interface IBlockState {
    Block getBlock();
    boolean isFullBlock();
    IBlockState withProperty(IProperty<?> property, Comparable<?> value);
}
