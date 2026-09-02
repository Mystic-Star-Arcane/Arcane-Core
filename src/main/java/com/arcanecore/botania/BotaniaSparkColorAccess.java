package com.arcanecore.botania;

import java.util.Collection;

/** Runtime access added to Botania's mana spark by a Mixin. */
public interface BotaniaSparkColorAccess {
    int arcaneCore$getNetwork();

    void arcaneCore$setNetwork(int network);

    Collection<?> arcaneCore$getTransfers();

    void arcaneCore$refreshNetwork();
}
