package net.minecraft.util.math;

public final class BlockPos {
    private final int x, y, z;
    public BlockPos(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }
    public BlockPos add(int dx, int dy, int dz) { return new BlockPos(x + dx, y + dy, z + dz); }
    public int hashCode() { return (x * 31 + y) * 31 + z; }
    public boolean equals(Object other) {
        if (!(other instanceof BlockPos)) return false;
        BlockPos pos = (BlockPos) other;
        return x == pos.x && y == pos.y && z == pos.z;
    }
}
