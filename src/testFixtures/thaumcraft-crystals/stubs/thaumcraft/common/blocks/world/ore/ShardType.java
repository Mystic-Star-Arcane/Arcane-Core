package thaumcraft.common.blocks.world.ore;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import thaumcraft.api.aspects.Aspect;

public final class ShardType {
    private final int metadata;
    private ShardType(int metadata) { this.metadata = metadata; }
    public static ShardType byMetadata(int metadata) { return new ShardType(metadata); }
    public static int getMetaByAspect(Aspect aspect) { return 2; }
    public Block getOre() { return new Block("crystal_" + metadata, Material.PLANTS, false, false); }
}
