package net.minecraft.block.state;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;

public interface IBlockState {
    Block getBlock();
    Material getMaterial();
    int getMetadata();
}
