package com.arcanecore.client;

import com.arcanecore.ArcaneCore;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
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
        ModelLoader.setCustomModelResourceLocation(
                ArcaneCore.AUTO_SCRIBING_TOOLS,
                0,
                new ModelResourceLocation(ArcaneCore.AUTO_SCRIBING_TOOLS.getRegistryName(), "inventory")
        );
        registerItemModel(ArcaneCore.RECEPTION_COIL_1);
        registerItemModel(ArcaneCore.RECEPTION_COIL_2);
        registerItemModel(ArcaneCore.RECEPTION_COIL_3);
    }

    private static void registerItemModel(net.minecraft.item.Item item) {
        ModelLoader.setCustomModelResourceLocation(
                item,
                0,
                new ModelResourceLocation(item.getRegistryName(), "inventory")
        );
    }
}
