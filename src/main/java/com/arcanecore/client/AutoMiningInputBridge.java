package com.arcanecore.client;

import java.util.function.Predicate;

/** Early Minecraft hook: has no optional-mod dependencies and does nothing until an integration registers. */
public final class AutoMiningInputBridge {
    private static Predicate<Boolean> handler;

    private AutoMiningInputBridge() { }

    public static void install(Predicate<Boolean> inputHandler) {
        handler = inputHandler;
    }

    public static boolean handleMining(boolean manualAttack) {
        return handler != null && handler.test(manualAttack);
    }
}
