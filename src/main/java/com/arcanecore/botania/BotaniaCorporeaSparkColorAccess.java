package com.arcanecore.botania;

import net.minecraft.item.EnumDyeColor;

/** Mixin bridge for Corporea's concrete color mutation and network rebuild. */
public interface BotaniaCorporeaSparkColorAccess {
    void arcaneCore$setNetwork(EnumDyeColor network);

    void arcaneCore$refreshNetwork();
}
