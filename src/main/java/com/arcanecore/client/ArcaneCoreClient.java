package com.arcanecore.client;
import com.arcanecore.ArcaneCore;
import com.arcanecore.config.ArcaneCoreConfig;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
@Mod.EventBusSubscriber(modid=ArcaneCore.MOD_ID,value=Side.CLIENT) public final class ArcaneCoreClient {
 @SubscribeEvent public static void registerModels(ModelRegistryEvent e){register(ArcaneCore.AUTO_SCRIBING_TOOLS);register(ArcaneCore.RECEPTION_COIL_1);register(ArcaneCore.RECEPTION_COIL_2);register(ArcaneCore.RECEPTION_COIL_3);register(ArcaneCore.PARALLEL_1);register(ArcaneCore.PARALLEL_2);register(ArcaneCore.PARALLEL_3);}
 private static void register(Item i){if(i!=null)ModelLoader.setCustomModelResourceLocation(i,0,new ModelResourceLocation(ArcaneCoreConfig.modelResource(i),"inventory"));}
}
