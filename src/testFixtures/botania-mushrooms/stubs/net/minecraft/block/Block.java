package net.minecraft.block;

import net.minecraft.block.state.IBlockState;
import net.minecraft.block.properties.IProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Models the full-block substrate rule inherited from BlockMushroom. */
public class Block {
    public final String id;
    private final boolean full;
    public Block(String id, boolean full) { this.id = id; this.full = full; }
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.isAirBlock(pos) && world.getBlockState(pos.down()).isFullBlock();
    }
    public IBlockState getDefaultState() {
        return new IBlockState() {
            public Block getBlock() { return Block.this; }
            public boolean isFullBlock() { return full; }
            public IBlockState withProperty(IProperty<?> property, Comparable<?> value) { return this; }
        };
    }
}
