package com.arcanecore.compat.height;

import net.minecraft.world.World;

/** Exercises the real built bridge in an isolated class path, without launching Minecraft. */
public final class WorldHeightSmokeTest {
    public static void main(String[] args) {
        int extendedMin = Integer.parseInt(args[0]);
        int extendedMax = Integer.parseInt(args[1]);
        int ordinaryMin = Integer.parseInt(args[2]);
        int ordinaryMax = Integer.parseInt(args[3]);
        check(new World(true), extendedMin, extendedMax);
        check(new World(false), ordinaryMin, ordinaryMax);
        System.out.println("Height bridge: " + extendedMin + ".." + extendedMax
                + ", ordinary=" + ordinaryMin + ".." + ordinaryMax);
    }

    private static void check(World world, int min, int max) {
        int actualMin = WorldHeightCompat.minY(world);
        int actualMax = WorldHeightCompat.maxYExclusive(world);
        if (actualMin != min || actualMax != max) {
            throw new AssertionError("Expected " + min + ".." + max + ", got "
                    + actualMin + ".." + actualMax);
        }
    }
}
