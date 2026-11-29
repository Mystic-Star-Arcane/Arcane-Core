package com.arcanecore;

import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.compat.TransparentMachineBlockCompat;
import com.arcanecore.compat.ModCompat;
import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
import com.arcanecore.compat.xray.AutoMiningDrops;
import com.arcanecore.item.ItemAutoScribingTools;
import com.arcanecore.item.ItemBituminousCoal;
import com.arcanecore.thermal.ThermalItemRegistration;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import zone.rong.mixinbooter.ILateMixinLoader;

import static com.arcanecore.compat.IntegrationRequirements.*;
import static com.arcanecore.compat.OptionalMod.*;

@Mod(modid = ArcaneCore.MOD_ID, name = ArcaneCore.NAME, version = ArcaneCore.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:mixinbooter;"
                + "after:thaumcraft;after:cofhcore;after:thermalfoundation;after:thermalexpansion;"
                + "after:cavebiomesapi;after:cavesnotcliffs;after:farmers_future_delight;after:simplevoidworld;"
                + "after:appliedenergistics2;after:nae2;after:ae2fc;after:botania;after:botaniverse;after:botania_applie;"
                + "after:betterbuilderswandsfix;after:baubles;after:randomthings;after:astralsorcery;"
                + "after:thaumicconcilium;after:thaumicjei;after:jei;after:mekanism;after:mekanismmultiblockmachine;"
                + "after:jeid;after:xnet;after:energizexp;after:nuclearcraft;after:avaritia;after:oreexcavation;after:xray;after:codechickenlib;"
                + "after:immersiveengineering;after:immersivepetroleum;after:conarm;before:moretcon;after:tconstruct;"
                + "after:crafttweaker;after:modtweaker;after:hammercore;after:konkrete;after:ctm;after:stellar_core;"
                + "after:customloadingscreen;after:actinium;after:angelica;after:fluidlogged_api;after:suikecherry;after:farmersdelight;"
                + "after:thaumicadditions;after:thaumicaugmentation;after:random_complement;"
                + "after:cogworkbridge;before:unidict")
public final class ArcaneCore implements ILateMixinLoader {
    public static final String MOD_ID = "arcane_core";
    public static final String NAME = "Arcane Core";
    public static final String VERSION = "1.0.0";
    private static final String THERMAL_MIXIN_CONFIG = "mixins.arcane_core.thermal.json";

    @Mod.Instance(MOD_ID)
    public static ArcaneCore INSTANCE;

    public static Item AUTO_SCRIBING_TOOLS;
    public static ItemBituminousCoal BITUMINOUS_COAL;
    public static final List<Item> RECEPTION_COILS = new ArrayList<>();
    public static final List<Item> PARALLEL_AUGMENTS = new ArrayList<>();

    @Override
    public List<String> getMixinConfigs() {
        return Arrays.asList("mixins.arcane_core.botania.json", "mixins.arcane_core.thaumcraft.json",
                "mixins.arcane_core.thaumicconcilium.json",
                "mixins.arcane_core.cogwork_ore_dictionary.json",
                "mixins.arcane_core.farmersdelight_startup.json",
                "mixins.arcane_core.cogwork_startup.json",
                "mixins.arcane_core.cogwork_unidict.json", "mixins.arcane_core.energizexp.json",
                "mixins.arcane_core.oreexcavation.json", "mixins.arcane_core.astralsorcery.json",
                "mixins.arcane_core.xray.json", THERMAL_MIXIN_CONFIG);
    }

    @Override
    public boolean shouldMixinConfigQueue(String config) {
        // Ordinary mod jars are not all visible to the early manifest plugin.
        // MixinBooter calls this after Forge discovers mods, before their classes load.
        if (THERMAL_MIXIN_CONFIG.equals(config)) {
            return THERMAL.enabled(mod -> Loader.isModLoaded(mod.modId));
        }
        if ("mixins.arcane_core.botania.json".equals(config)) return Loader.isModLoaded("botania");
        if ("mixins.arcane_core.energizexp.json".equals(config)) return Loader.isModLoaded("energizexp");
        if ("mixins.arcane_core.thaumicconcilium.json".equals(config)) {
            return Loader.isModLoaded("thaumicconcilium");
        }
        if ("mixins.arcane_core.farmersdelight_startup.json".equals(config)) {
            return Loader.isModLoaded("farmersdelight") && Loader.isModLoaded("jei");
        }
        if ("mixins.arcane_core.cogwork_startup.json".equals(config)) {
            return FMLCommonHandler.instance().getSide() == Side.CLIENT
                    && Loader.isModLoaded("cogworkbridge") && Loader.isModLoaded("jei");
        }
        if ("mixins.arcane_core.cogwork_ore_dictionary.json".equals(config)) {
            return Loader.isModLoaded("cogworkbridge");
        }
        if ("mixins.arcane_core.cogwork_unidict.json".equals(config)) {
            return Loader.isModLoaded("cogworkbridge") && Loader.isModLoaded("unidict");
        }
        if ("mixins.arcane_core.oreexcavation.json".equals(config)) {
            return Loader.isModLoaded("oreexcavation");
        }
        if ("mixins.arcane_core.astralsorcery.json".equals(config)) {
            return Loader.isModLoaded("astralsorcery");
        }
        if ("mixins.arcane_core.xray.json".equals(config)) {
            return FMLCommonHandler.instance().getSide() == Side.CLIENT && Loader.isModLoaded("xray");
        }
        return "mixins.arcane_core.thaumcraft.json".equals(config) && Loader.isModLoaded("thaumcraft");
    }

    public ArcaneCore() {
        // Register conditional subscribers in the same construction phase as
        // Forge's automatic subscribers, before registry events are posted.
        ModCompat.registerSubscribers(FMLCommonHandler.instance().getSide() == Side.CLIENT);
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ArcaneCoreConfig.load(event.getSuggestedConfigurationFile());
        AutoMiningDrops.initialize();
        ModCompat.invoke(THERMAL_HAMMER_TOOLS,
                "com.arcanecore.thermal.ThermalHammerCompression", "initialize");
        if (ModCompat.enabled(TRANSPARENT_MACHINES)) {
            TransparentMachineBlockCompat.configureLightOpacity(ForgeRegistries.BLOCKS);
        }
        ModCompat.invoke(TIME_BOTTLE, "com.arcanecore.TimeBottleIntegration", "preInit");
        ModCompat.invoke(all(FFD), "com.arcanecore.compat.ffd.CoalSmokeNetwork", "initialize");
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        // Keep the client-only keybinding class out of the dedicated-server class path.
        if (FMLCommonHandler.instance().getSide() == Side.CLIENT) {
            ModCompat.invoke(TIME_BOTTLE, "com.arcanecore.TimeBottleClientInit", "register");
            ModCompat.invoke(all(FFD), "com.arcanecore.client.CoalSmokeParticles", "initialize");
            ModCompat.invoke(all(XRAY), "com.arcanecore.client.XRayAutoMining", "register");
        }
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        // UniDict gathers resources in init and declares after:*. Wait for the
        // next global phase instead of adding an incompatible after:unidict.
        ModCompat.invoke(COGWORK_UNIDICT, "com.arcanecore.compat.cogwork.CogworkUniDict", "initialize");
        ModCompat.invoke(TIME_BOTTLE, "com.arcanecore.TimeBottleIntegration", "init");
        ModCompat.invoke(ASTRAL_RESEARCH,
                "com.arcanecore.compat.astralsorcery.AstralResearchGateEvents", "register");
        ModCompat.invoke(ASTRAL_RESEARCH,
                "com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration", "register");
        ModCompat.invoke(ASTRAL_RESEARCH,
                "com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration", "repairExistingAstralResearch");
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        ModCompat.invoke(COGWORK_UNIDICT, "com.arcanecore.compat.cogwork.CogworkUniDict", "initialize");
        ModCompat.invoke(all(FFD), "com.arcanecore.compat.ffd.RawCoalRecipeCompat", "configure");
        if (ModCompat.enabled(TRANSPARENT_MACHINES)) {
            TransparentMachineBlockCompat.configureLightOpacity(ForgeRegistries.BLOCKS);
        }
        ModCompat.invoke(ASTRAL_RESEARCH,
                "com.arcanecore.compat.astralsorcery.AstralResearchCategoryRegistration", "register");
    }

    @Mod.EventBusSubscriber(modid = MOD_ID)
    public static final class RegistryHandler {
        private RegistryHandler() {
        }

        @SubscribeEvent
        public static void registerBlocks(RegistryEvent.Register<Block> event) {
            if (ModCompat.loaded(ENERGIZEXP)) {
                EnerGizeXPConvertorCompat.registerUltimateBlock(event.getRegistry());
            }
        }

        @SubscribeEvent
        public static void registerItems(RegistryEvent.Register<Item> event) {
            if (ModCompat.loaded(ENERGIZEXP)) {
                EnerGizeXPConvertorCompat.registerUltimateItem(event.getRegistry());
            }
            if (ModCompat.loaded(THAUMCRAFT)) {
                AUTO_SCRIBING_TOOLS = new ItemAutoScribingTools();
                event.getRegistry().register(AUTO_SCRIBING_TOOLS);
            }
            BITUMINOUS_COAL = new ItemBituminousCoal();
            event.getRegistry().register(BITUMINOUS_COAL);
            RECEPTION_COILS.clear();
            PARALLEL_AUGMENTS.clear();

            if (ModCompat.enabled(THERMAL)) {
                ThermalItemRegistration.register(event.getRegistry());
            }
        }
    }
}
