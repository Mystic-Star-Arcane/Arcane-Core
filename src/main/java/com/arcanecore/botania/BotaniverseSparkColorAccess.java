package com.arcanecore.botania;

import java.util.Collection;

/** Runtime access added to Botaniverse sparks by a Mixin. */
public interface BotaniverseSparkColorAccess {
    int arcaneCore$getNetwork();

    void arcaneCore$setNetwork(int network);

    Collection<?> arcaneCore$getTransfers();

    void arcaneCore$refreshNetwork();
}
