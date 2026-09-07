package com.arcanecore.thermal;

import cofh.api.core.IAugmentable;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Tracks which Thermal augment slots belong to which machine. */
public final class ThermalUpgradeContainerTracker {
    private static final Map<Slot, IAugmentable> SLOTS =
            Collections.synchronizedMap(new WeakHashMap<Slot, IAugmentable>());
    private static final Map<Container, IAugmentable> CONTAINERS =
            Collections.synchronizedMap(new WeakHashMap<Container, IAugmentable>());

    private ThermalUpgradeContainerTracker() {
    }

    public static void register(Slot slot, IAugmentable tile) {
        if (slot != null && tile != null) {
            SLOTS.put(slot, tile);
        }
    }

    public static void registerContainer(Container container, IAugmentable tile) {
        if (container != null && tile != null) {
            CONTAINERS.put(container, tile);
        }
    }

    public static boolean contains(Container container, IAugmentable tile) {
        if (container == null || tile == null || container.inventorySlots == null) {
            return false;
        }
        if (CONTAINERS.get(container) == tile) {
            return true;
        }
        synchronized (SLOTS) {
            for (Slot slot : container.inventorySlots) {
                if (SLOTS.get(slot) == tile) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Resolves the machine represented by a Thermal augment container on the
     * client.  The stable-container mixin registers the container before
     * Thermal constructs its TabAugment, so the tab can hide the reserved
     * slots without changing their network indices.
     */
    public static IAugmentable getTile(Container container) {
        if (container == null || container.inventorySlots == null) {
            return null;
        }
        IAugmentable tile = CONTAINERS.get(container);
        if (tile != null) {
            return tile;
        }
        synchronized (SLOTS) {
            for (Slot slot : container.inventorySlots) {
                tile = SLOTS.get(slot);
                if (tile != null) {
                    return tile;
                }
            }
        }
        return null;
    }
}
