package com.arcanecore.compat.xray;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;

/** Bounded, near-to-far scanning and one vanilla mining action per tick. No chunk loading. */
public final class AutoMineSession {
    public static final int SCAN_BUDGET = 256;
    private final Set<BlockPos> skipped = new HashSet<>();
    private BlockPos target;
    private IBlockState targetState;
    private BlockPos scanOrigin;
    private double scanReach;
    private int shell;
    private long shellIndex;
    private int rescanDelay;
    private long miningTicks;
    private long miningLimit;

    public interface Access {
        Vec3d eyes();
        double reach();
        boolean loaded(BlockPos pos);
        IBlockState state(BlockPos pos);
        boolean highlighted(IBlockState state);
        boolean canHarvest(BlockPos pos, IBlockState state);
        float progress(BlockPos pos, IBlockState state);
        boolean damage(BlockPos pos);
        boolean isMining();
        void cancel();
    }

    public void reset(Access access) {
        suspend(access);
        skipped.clear();
        scanOrigin = null;
        rescanDelay = 0;
    }

    /** Cancel only our current dig; keep per-XRay-session exclusions. */
    public void suspend(Access access) {
        if (target != null && access != null) access.cancel();
        release();
    }

    /** Hand manual input back to vanilla without aborting a newly started manual dig. */
    public void release() {
        target = null;
        targetState = null;
        miningTicks = 0;
        // Revisit nearby candidates after a completed/aborted dig instead of finishing an old scan.
        scanOrigin = null;
        rescanDelay = 0;
    }

    public void tick(Access access) {
        Vec3d eyes = access.eyes();
        double reach = access.reach();
        if (!Double.isFinite(reach) || reach <= 0) {
            suspend(access);
            return;
        }
        if (target != null) {
            if (!access.loaded(target) || distanceSq(eyes, target) > reach * reach) {
                suspend(access);
                return;
            }
            IBlockState state = access.state(target);
            if (!state.equals(targetState)) {
                // A chain dig or server update removed/replaced it. Do not attack a second block this tick.
                finish(access);
                return;
            }
            if (!harvestable(access, target, state)) {
                finish(access);
                return;
            }
        } else {
            target = scan(access, eyes, reach);
            if (target == null) return;
            targetState = access.state(target);
            miningTicks = 0;
            miningLimit = limit(access.progress(target, targetState));
        }

        miningLimit = Math.max(miningLimit, limit(access.progress(target, targetState)));
        if (++miningTicks > miningLimit || !access.damage(target)) {
            finish(access);
            return;
        }
        IBlockState after = access.state(target);
        if (!after.equals(targetState)) {
            if (after.getMaterial() != Material.AIR && access.isMining()) {
                // Redstone can change to its lit state on the first hit without being broken.
                targetState = after;
            } else {
                finish(access);
            }
        }
    }

    private BlockPos scan(Access access, Vec3d eyes, double reach) {
        BlockPos origin = new BlockPos(eyes);
        if (!origin.equals(scanOrigin) || reach != scanReach) {
            scanOrigin = origin;
            scanReach = reach;
            shell = 0;
            shellIndex = 0;
            rescanDelay = 0;
        }
        if (rescanDelay > 0) {
            rescanDelay--;
            return null;
        }
        BlockPos nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        int maxShell = (int) Math.min(Integer.MAX_VALUE - 1L, Math.ceil(reach) + 1.0);
        for (int checked = 0; checked < SCAN_BUDGET; checked++) {
            if (shell > maxShell) {
                shell = 0;
                shellIndex = 0;
                rescanDelay = 5;
                break;
            }
            BlockPos pos = nextPosition();
            double distance = distanceSq(eyes, pos);
            if (distance > reach * reach || distance >= nearestDistance || skipped.contains(pos)
                    || !access.loaded(pos)) continue;
            IBlockState state = access.state(pos);
            if (state.getMaterial() == Material.AIR || !access.highlighted(state)) continue;
            if (!harvestable(access, pos, state)) {
                skipped.add(pos);
                continue;
            }
            nearest = pos;
            nearestDistance = distance;
        }
        return nearest;
    }

    /** Enumerate each expanding cube shell once; avoid building/sorting an unbounded position list. */
    private BlockPos nextPosition() {
        if (shell == 0) {
            shell = 1;
            return scanOrigin;
        }
        long side = 2L * shell + 1;
        long inner = side - 2;
        long index = shellIndex++;
        int x, y, z;
        if (index < 2 * side * side) {
            long face = index / (side * side);
            long offset = index % (side * side);
            x = face == 0 ? -shell : shell;
            y = (int) (offset / side) - shell;
            z = (int) (offset % side) - shell;
        } else if ((index -= 2 * side * side) < 2 * inner * side) {
            long face = index / (inner * side);
            long offset = index % (inner * side);
            x = (int) (offset / side) - shell + 1;
            y = face == 0 ? -shell : shell;
            z = (int) (offset % side) - shell;
        } else {
            index -= 2 * inner * side;
            long face = index / (inner * inner);
            long offset = index % (inner * inner);
            x = (int) (offset / inner) - shell + 1;
            y = (int) (offset % inner) - shell + 1;
            z = face == 0 ? -shell : shell;
        }
        BlockPos pos = scanOrigin.add(x, y, z);
        if (shellIndex >= 6 * side * side - 12 * side + 8) {
            shell++;
            shellIndex = 0;
        }
        return pos;
    }

    private static boolean harvestable(Access access, BlockPos pos, IBlockState state) {
        float progress = access.progress(pos, state);
        return progress > 0 && Float.isFinite(progress) && access.canHarvest(pos, state);
    }

    private static long limit(float progress) {
        // Allow vanilla's five-tick hit delay and slow tools; abandon rejected/stalled digs eventually.
        return (long) Math.min(Integer.MAX_VALUE, Math.ceil(1.0 / progress) * 4 + 100);
    }

    private void finish(Access access) {
        skipped.add(target);
        access.cancel();
        release();
    }

    /** Use the closest point on the block, as a normal reach ray hits the face rather than its centre. */
    public static double distanceSq(Vec3d eyes, BlockPos pos) {
        double x = Math.max(Math.max(pos.getX() - eyes.x, 0), eyes.x - pos.getX() - 1);
        double y = Math.max(Math.max(pos.getY() - eyes.y, 0), eyes.y - pos.getY() - 1);
        double z = Math.max(Math.max(pos.getZ() - eyes.z, 0), eyes.z - pos.getZ() - 1);
        return x * x + y * y + z * z;
    }
}
