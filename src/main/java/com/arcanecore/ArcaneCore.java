package com.arcanecore;

import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.config.AugmentDefinition;
import com.arcanecore.compat.TransparentMachineBlockCompat;
import com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration;
import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
import com.arcanecore.item.ItemAutoScribingTools;
import com.arcanecore.item.ItemBituminousCoal;
import com.arcanecore.item.ItemParallelAugment;
import com.arcanecore.item.ItemReceptionCoilAugment;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;

import java.util.ArrayList;
import java.util.List;

@Mod(modid = ArcaneCore.MOD_ID, name = ArcaneCore.NAME, version = ArcaneCore.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:thaumcraft;required-after:mixinbooter;required-after:cofhcore;required-after:thermalfoundation;required-after:thermalexpansion;after:cavebiomesapi;after:farmers_future_delight;required-after:simplevoidworld;required-after:appliedenergistics2;required-after:nae2;required-after:botania;required-after:botaniverse;required-after:botania_applie;required-after:betterbuilderswandsfix;required-after:baubles;required-after:randomthings;required-after:astralsorcery;required-after:thaumicconcilium;required-after:thaumicjei")
public final class ArcaneCore {
    public static final String MOD_ID = "arcane_core";
    public static final String NAME = "Arcane Core";
    public static final String VERSION = "1.0.0";

    public static ItemAutoScribingTools AUTO_SCRIBING_TOOLS;
    public static ItemBituminousCoal BITUMINOUS_COAL;
    public static final List<ItemReceptionCoilAugment> RECEPTION_COILS =
            new ArrayList<ItemReceptionCoilAugment>();
    public static final List<ItemParallelAugment> PARALLEL_AUGMENTS =
            new ArrayList<ItemParallelAugment>();

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ArcaneCoreConfig.load(event.getSuggestedConfigurationFile());
        TransparentMachineBlockCompat.configureLightOpacity(ForgeRegistries.BLOCKS);
        TimeBottleIntegration.preInit();
        com.arcanecore.compat.ffd.CoalSmokeNetwork.initialize();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        // Keep the client-only keybinding class out of the dedicated-server class path.
        if (FMLCommonHandler.instance().getSide() == Side.CLIENT) {
            try {
                Class.forName("com.arcanecore.TimeBottleClientInit", true, ArcaneCore.class.getClassLoader())
                        .getMethod("register")
                        .invoke(null);
                Class.forName("com.arcanecore.client.CoalSmokeParticles", true, ArcaneCore.class.getClassLoader())
                        .getMethod("initialize")
                        .invoke(null);
            } catch (Throwable error) {
                throw new RuntimeException("Unable to initialize Arcane Core client integrations", error);
            }
        }
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        TimeBottleIntegration.init();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(
                new com.arcanecore.compat.astralsorcery.AstralResearchGateEvents());
        AstralResearchCategoryRegistration.register();
        com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration.repairExistingAstralResearch();
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        com.arcanecore.compat.ffd.RawCoalRecipeCompat.configure();
        TransparentMachineBlockCompat.configureLightOpacity(ForgeRegistries.BLOCKS);
        AstralResearchCategoryRegistration.register();
    }

    @Mod.EventBusSubscriber(modid = MOD_ID)
    public static final class RegistryHandler {
        private RegistryHandler() {
        }

        @SubscribeEvent
        public static void registerBlocks(RegistryEvent.Register<Block> event) {
            EnerGizeXPConvertorCompat.registerUltimateBlock(event.getRegistry());
        }

        @SubscribeEvent
        public static void registerItems(RegistryEvent.Register<Item> event) {
            EnerGizeXPConvertorCompat.registerUltimateItem(event.getRegistry());
            AUTO_SCRIBING_TOOLS = new ItemAutoScribingTools();
            event.getRegistry().register(AUTO_SCRIBING_TOOLS);
            BITUMINOUS_COAL = new ItemBituminousCoal();
            event.getRegistry().register(BITUMINOUS_COAL);
            RECEPTION_COILS.clear();
            PARALLEL_AUGMENTS.clear();

            for (AugmentDefinition definition : ArcaneCoreConfig.receptionCoils()) {
                if (definition.enabled) {
                    ItemReceptionCoilAugment item = new ItemReceptionCoilAugment(definition);
                    event.getRegistry().register(item);
                    RECEPTION_COILS.add(item);
                }
            }
            for (AugmentDefinition definition : ArcaneCoreConfig.parallelAugments()) {
                if (definition.enabled) {
                    ItemParallelAugment item = new ItemParallelAugment(definition);
                    event.getRegistry().register(item);
                    PARALLEL_AUGMENTS.add(item);
                }
            }
        }
    }
}
