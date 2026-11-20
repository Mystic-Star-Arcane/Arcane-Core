package net.minecraft.block;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

public class Block {
    public final String id;
    public final Material material;
    public final boolean solid;
    private final boolean replaceable;
    public Block(String id, Material material, boolean solid, boolean replaceable) {
        this.id = id; this.material = material; this.solid = solid; this.replaceable = replaceable;
    }
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) { return replaceable; }
    public IBlockState getStateFromMeta(final int metadata) {
        return new IBlockState() {
            public Block getBlock() { return Block.this; }
            public Material getMaterial() { return material; }
            public int getMetadata() { return metadata; }
        };
    }
}
