package com.arcanecore.thermal;

import com.arcanecore.ArcaneCore;
import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.config.AugmentDefinition;
import com.arcanecore.item.ItemParallelAugment;
import com.arcanecore.item.ItemReceptionCoilAugment;
import net.minecraft.item.Item;
import net.minecraftforge.registries.IForgeRegistry;

/** Loaded only when the Thermal integration is active. */
public final class ThermalItemRegistration {
    private ThermalItemRegistration() {
    }

    public static void register(IForgeRegistry<Item> registry) {
        for (AugmentDefinition definition : ArcaneCoreConfig.receptionCoils()) {
            if (definition.enabled) {
                Item item = new ItemReceptionCoilAugment(definition);
                registry.register(item);
                ArcaneCore.RECEPTION_COILS.add(item);
            }
        }
        for (AugmentDefinition definition : ArcaneCoreConfig.parallelAugments()) {
            if (definition.enabled) {
                Item item = new ItemParallelAugment(definition);
                registry.register(item);
                ArcaneCore.PARALLEL_AUGMENTS.add(item);
            }
        }
    }
}
