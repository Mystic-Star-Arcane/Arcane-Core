package com.arcanecore.compat.thaumcraft;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import thaumcraft.common.entities.EntityFluxRift;

import java.util.Map;
import java.util.WeakHashMap;

/** Runtime state and safety limits for Thaumcraft's flux rifts. */
public final class ArcaneFluxRiftControl {
    public static final int MAX_SIZE = Integer.MAX_VALUE;
    public static final int MAX_GEOMETRY_POINTS = 4096;
    public static final int MAX_GEOMETRY_STEPS = (MAX_GEOMETRY_POINTS - 2) / 2;
    public static final int MAX_COLLAPSE_DROPS = 256;

    private static final Map<Entity, State> STATES = new WeakHashMap<Entity, State>();

    private ArcaneFluxRiftControl() {
    }

    public static State state(Entity rift) {
        synchronized (STATES) {
            State state = STATES.get(rift);
            if (state == null) {
                state = new State();
                STATES.put(rift, state);
            }
            return state;
        }
    }

    public static void rememberDeviceCollapse(Entity rift) {
        state(rift).deviceCollapse = true;
    }

    /**
     * Display-only mapping.  The logical size remains an int, while the
     * segment mesh is deliberately kept small enough to render smoothly.
     */
    public static int geometrySize(int size) {
        if (size <= 0) {
            return 0;
        }
        if (size <= 100) {
            return size;
        }
        double visible = 100.0D + Math.log1p(size - 100.0D) * 192.0D;
        return (int) Math.min(visible, MAX_GEOMETRY_POINTS);
    }

    public static void spawnDeviceCollapseSeed(Entity rift) {
        if (!(rift instanceof EntityFluxRift) || rift.world == null
                || rift.world.isRemote || rift.isDead) {
            return;
        }
        State state = state(rift);
        if (!state.deviceCollapse || state.seedSpawned) {
            return;
        }
        state.seedSpawned = true;
        Entity seed = newSeed(rift);
        if (seed == null) {
            return;
        }
        BlockPos origin = rift.getPosition();
        seed.setLocationAndAngles(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5,
                rift.world.rand.nextInt(360), 0.0F);
        rift.world.spawnEntity(seed);
    }

    private static Entity newSeed(Entity rift) {
        try {
            Class<?> type = Class.forName(
                    "thaumcraft.common.entities.monster.tainted.EntityTaintSeedPrime",
                    false, ArcaneFluxRiftControl.class.getClassLoader());
            return (Entity) type.getConstructor(net.minecraft.world.World.class)
                    .newInstance(rift.world);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static final class State {
        private boolean deviceCollapse;
        private boolean seedSpawned;
        private boolean naturalTick;

        public boolean isDeviceCollapse() {
            return deviceCollapse;
        }

        public boolean isNaturalTick() {
            return naturalTick;
        }

        public void setNaturalTick(boolean value) {
            naturalTick = value;
        }
    }
}
