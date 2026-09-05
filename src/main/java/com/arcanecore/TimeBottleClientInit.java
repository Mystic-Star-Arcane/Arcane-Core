package com.arcanecore;

import net.minecraftforge.fml.client.registry.ClientRegistry;

public final class TimeBottleClientInit {
    private static boolean registered;

    private TimeBottleClientInit() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        ClientRegistry.registerKeyBinding(TimeBottleClientEvents.USE_TIME_BOTTLE);
        registered = true;
    }
}
