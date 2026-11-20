package com.arcanecore.client;

import com.arcanecore.ArcaneCore;
import com.arcanecore.compat.ModCompat;
import com.arcanecore.compat.OptionalMod;
import com.arcanecore.compat.energizexp.EnerGizeXPClientCompat;
import com.arcanecore.config.ArcaneCoreConfig;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID, value = Side.CLIENT)
public final class ArcaneCoreClient {
    private ArcaneCoreClient() {
    }

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        register(ArcaneCore.AUTO_SCRIBING_TOOLS);
        register(ArcaneCore.BITUMINOUS_COAL);
        for (Item item : ArcaneCore.RECEPTION_COILS) register(item);
        for (Item item : ArcaneCore.PARALLEL_AUGMENTS) register(item);
        if (ModCompat.loaded(OptionalMod.ENERGIZEXP)) {
            EnerGizeXPClientCompat.registerUltimateModel();
        }
    }

    @SubscribeEvent
    public static void repairBakedModels(ModelBakeEvent event) {
        if (ModCompat.loaded(OptionalMod.ENERGIZEXP)) {
            EnerGizeXPClientCompat.repairUltimateBakedModels(event);
        }
    }

    private static void register(Item item) {
        if (item == null) return;
        ModelLoader.setCustomModelResourceLocation(item, 0,
                new ModelResourceLocation(ArcaneCoreConfig.modelResource(item), "inventory"));
    }
}
