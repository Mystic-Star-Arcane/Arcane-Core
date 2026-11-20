package net.minecraft.world;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;

public class World {
    public final boolean extended;
    public boolean isRemote;
    public Block floor = new Block("minecraft:stone", true);
    public RuntimeException placementFailure;
    public final Map<BlockPos, IBlockState> placed = new LinkedHashMap<>();
    private static final Block AIR = new Block("minecraft:air", false);
    public World(boolean extended) { this.extended = extended; }
    public IBlockState getBlockState(BlockPos pos) {
        IBlockState state = placed.get(pos);
        return state != null ? state : (pos.getY() == -40 ? floor : AIR).getDefaultState();
    }
    public boolean isAirBlock(BlockPos pos) { return getBlockState(pos).getBlock() == AIR; }
    public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
        if (placementFailure != null) throw placementFailure;
        placed.put(pos, state);
        return true;
    }
}
