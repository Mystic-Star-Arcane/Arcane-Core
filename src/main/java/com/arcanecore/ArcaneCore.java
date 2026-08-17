package com.arcanecore;

import com.arcanecore.item.ItemAutoScribingTools;
import com.arcanecore.item.ItemReceptionCoilAugment;
import com.arcanecore.thermal.ReceptionCoilConfig;
import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod(
        modid = ArcaneCore.MOD_ID,
        name = ArcaneCore.NAME,
        version = ArcaneCore.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:thaumcraft;required-after:mixinbooter;required-after:cofhcore;required-after:thermalfoundation;required-after:thermalexpansion"
)
public final class ArcaneCore {
    public static final String MOD_ID = "arcane_core";
    public static final String NAME = "Arcane Core";
    public static final String VERSION = "1.0.0";

    public static final Item AUTO_SCRIBING_TOOLS = new ItemAutoScribingTools();
    public static final Item RECEPTION_COIL_1 = new ItemReceptionCoilAugment(1);
    public static final Item RECEPTION_COIL_2 = new ItemReceptionCoilAugment(2);
    public static final Item RECEPTION_COIL_3 = new ItemReceptionCoilAugment(3);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ReceptionCoilConfig.load(event.getSuggestedConfigurationFile());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
    }

    @Mod.EventBusSubscriber(modid = MOD_ID)
    public static final class RegistryHandler {
        private RegistryHandler() {
        }

        @SubscribeEvent
        public static void registerItems(RegistryEvent.Register<Item> event) {
            event.getRegistry().register(AUTO_SCRIBING_TOOLS);
            event.getRegistry().register(RECEPTION_COIL_1);
            event.getRegistry().register(RECEPTION_COIL_2);
            event.getRegistry().register(RECEPTION_COIL_3);
        }
    }
}
