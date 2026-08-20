package com.arcanecore;
import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.config.AugmentDefinition;
import com.arcanecore.item.ItemAutoScribingTools;
import com.arcanecore.item.ItemParallelAugment;
import com.arcanecore.item.ItemReceptionCoilAugment;
import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
@Mod(modid=ArcaneCore.MOD_ID,name=ArcaneCore.NAME,version=ArcaneCore.VERSION,acceptedMinecraftVersions="[1.12.2]",dependencies="required-after:thaumcraft;required-after:mixinbooter;required-after:cofhcore;required-after:thermalfoundation;required-after:thermalexpansion")
public final class ArcaneCore {
 public static final String MOD_ID="arcane_core"; public static final String NAME="Arcane Core"; public static final String VERSION="1.0.0";
 public static ItemAutoScribingTools AUTO_SCRIBING_TOOLS; public static ItemReceptionCoilAugment RECEPTION_COIL_1,RECEPTION_COIL_2,RECEPTION_COIL_3; public static ItemParallelAugment PARALLEL_1,PARALLEL_2,PARALLEL_3;
 @Mod.EventHandler public void preInit(FMLPreInitializationEvent e){ArcaneCoreConfig.load(e.getSuggestedConfigurationFile());}
 @Mod.EventBusSubscriber(modid=MOD_ID) public static final class RegistryHandler {
  @SubscribeEvent public static void registerItems(RegistryEvent.Register<Item> e){AUTO_SCRIBING_TOOLS=new ItemAutoScribingTools();e.getRegistry().register(AUTO_SCRIBING_TOOLS);RECEPTION_COIL_1=regCoil(e,"reception_coil_1");RECEPTION_COIL_2=regCoil(e,"reception_coil_2");RECEPTION_COIL_3=regCoil(e,"reception_coil_3");PARALLEL_1=regParallel(e,"parallel_1");PARALLEL_2=regParallel(e,"parallel_2");PARALLEL_3=regParallel(e,"parallel_3");}
  private static ItemReceptionCoilAugment regCoil(RegistryEvent.Register<Item> e,String k){AugmentDefinition d=ArcaneCoreConfig.definition(k);if(!d.enabled)return null;ItemReceptionCoilAugment i=new ItemReceptionCoilAugment(d);e.getRegistry().register(i);return i;}
  private static ItemParallelAugment regParallel(RegistryEvent.Register<Item> e,String k){AugmentDefinition d=ArcaneCoreConfig.definition(k);if(!d.enabled)return null;ItemParallelAugment i=new ItemParallelAugment(d);e.getRegistry().register(i);return i;}
 }
}
