package net.minecraft.world;

import com.arcanecore.compat.height.WorldHeightCompat;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;

/** In-memory caves with rock floors every eight blocks. No real game classes are bootstrapped. */
public class World implements IBlockAccess {
    public final boolean extended;
    public boolean isRemote;
    public long seed = 517236456L;
    public Block rock = new Block("farmers_future_delight:deepslate", Material.ROCK, true, false);
    public Block filler = new Block("air", Material.AIR, false, true);
    public boolean solidWorld;
    public boolean noSupport;
    public int reads;
    public RuntimeException failure;
    public final Map<BlockPos, IBlockState> placed = new LinkedHashMap<>();
    public World(boolean extended) { this.extended = extended; }
    public long getSeed() { return seed; }
    public Biome getBiome(BlockPos pos) { return Biome.CAVE; }
    public IBlockState getBlockState(BlockPos pos) {
        reads++;
        int min = WorldHeightCompat.minY(this);
        if (pos.getY() < min) return new Block("air", Material.AIR, false, true).getStateFromMeta(0);
        IBlockState result = placed.get(pos);
        if (result != null) return result;
        return (!noSupport && (solidWorld || Math.floorMod(pos.getY(), 8) == 0) ? rock : filler).getStateFromMeta(0);
    }
    public boolean isAirBlock(BlockPos pos) { return getBlockState(pos).getMaterial() == Material.AIR; }
    public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
        if (failure != null) throw failure;
        if (pos.getY() >= 0 || pos.getY() < WorldHeightCompat.minY(this)) throw new AssertionError("invalid crystal height");
        if (flags != 2 || state.getMetadata() < 1 || state.getMetadata() > 3) throw new AssertionError("wrong crystal state/flags");
        placed.put(pos, state);
        return true;
    }
}
