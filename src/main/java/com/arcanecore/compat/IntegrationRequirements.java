package com.arcanecore.compat;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

import static com.arcanecore.compat.OptionalMod.*;

/** Shared dependency rules for early mixins and late lifecycle/event integrations. */
public final class IntegrationRequirements {
    public static final Rule THERMAL = all(COFH_CORE, THERMAL_FOUNDATION, THERMAL_EXPANSION);
    public static final Rule THERMAL_HAMMER_TOOLS = all(THERMAL_FOUNDATION);
    public static final Rule COGWORK_UNIDICT = all(COGWORK_BRIDGE, UNI_DICT);
    public static final Rule ASTRAL_RESEARCH = all(THAUMCRAFT, ASTRAL_SORCERY);
    public static final Rule TIME_BOTTLE = all(BAUBLES_EX, RANDOM_THINGS);
    public static final Rule BOTANIA_COLORS = all(BOTANIA, AE2);
    public static final Rule CONCILIUM_JEI = all(THAUMCRAFT, THAUMIC_CONCILIUM, THAUMIC_JEI, JEI);
    public static final Rule TRANSPARENT_MACHINES = any(ENERGIZEXP, NUCLEARCRAFT, AE2_FLUID_CRAFT);
    private static final Map<String, Rule> MIXINS = new LinkedHashMap<>();

    static {
        bind(COGWORK_UNIDICT, "CogworkUniDictMixins$ProcessingOutput", "CogworkUniDictMixins$BasinOutput",
                "CogworkUniDictMixins$MechanicalOutput", "CogworkUniDictMixins$MixingResult",
                "CogworkUniDictMixins$PressingResult", "CogworkUniDictMixins$DeployerResult");
        bind(all(THAUMCRAFT), "BlockResearchTableMixin", "TileResearchTableMixin",
                "ThaumcraftFluxRiftMixin", "ThaumcraftNaturalRiftGrowthMixin",
                "ThaumcraftDeviceRiftCollapseMixin", "ThaumcraftFluxRiftAccessor",
                "ThaumcraftCausalityCollapserMixin", "ThaumcraftNegativeCrystalsMixin");
        bind(all(THAUMIC_CONCILIUM), "ThaumicConciliumQuicksilverDamageMixin");
        bind(THERMAL, "TileAugmentableSecureMixin", "TileMachineBaseMixin", "ThermalUpgradeItemMixin",
                "ThermalUpgradeSlotMixin", "ThermalUpgradeContainerMixin", "ThermalMachinePlacementMixin",
                "ThermalUpgradeSlotClickMixin", "ThermalUpgradeTabAugmentMixin");
        bind(all(MEKANISM, MEKANISM_MULTIBLOCK), "MekanismThreadUpgradeMixin", "MekanismThreadCachedRecipeMixin",
                "MekanismThreadUpgradeGuiMixin");
        bind(all(BOTANIA, THAUMCRAFT), "ExoflameSmelterSupportMixin");
        bind(all(CAVE_BIOMES, SIMPLE_VOID_WORLD), "CaveBiomesSimpleVoidHeightMixin");
        bind(all(CAVE_BIOMES), "CaveBiomesFluidloggedBoatMixin", "CaveBiomesBiomeLayerResolveCacheMixin",
                "CaveBiomesPopulationSchedulerCacheMixin", "CaveBiomesSurfaceBiomeChunkMixin",
                "CaveBiomesSurfaceBiomeWorldMixin", "CaveBiomesSurfaceBiomeLayerGuardMixin",
                "CaveBiomesFastClientHeightMapMixin", "CaveBiomesSurfaceColorHelperMixin");
        bind(all(CAVE_BIOMES, REID), "CaveBiomesReidBiomeStorageMixin");
        bind(all(CAVE_BIOMES, CAVES_NOT_CLIFFS), "CavesNotCliffsDisableLegacyBiomeOverlayMixin",
                "CavesNotCliffsDisableLegacyBiomeProviderOverlayMixin", "CavesNotCliffsNativeBiomeDecorationMixin",
                "CavesNotCliffsBiomeMapperMixin", "CavesNotCliffsMesaPlateauFGuardMixin",
                "CavesNotCliffsNativeOreGateMixin", "CavesNotCliffsSurfaceColumnGenerationMixin",
                "CavesNotCliffsSurfaceBiomeProviderMixin", "CavesNotCliffsFinalSurfaceBiomeWriteMixin",
                "CavesNotCliffsSurfaceRuleBiomeMixin", "CavesNotCliffsVillageBiomeMixin",
                "CavesNotCliffsBiomeDecorationUnionMixin", "CavesNotCliffsSurfaceVirtualBiomeGuardMixin");
        bind(all(CAVE_BIOMES, CAVES_NOT_CLIFFS, FLUIDLOGGED_API), "CavesNotCliffsFluidStateMixin");
        bind(all(CAVE_BIOMES, CAVES_NOT_CLIFFS, NUCLEARCRAFT), "CavesNotCliffsNuclearWastelandSurfaceMixin");
        bind(all(REID), "ReidBiomeLookupMixin");
        bind(all(AE2, NAE2), "Nae2P2PInterfaceMixin");
        bind(all(BOTANIA), "BotaniaMushroomWorldgenMixin", "BotaniaMushroomHeightMixin");
        bind(BOTANIA_COLORS, "BotaniaManaSparkColorMixin", "BotaniaCorporeaSparkColorMixin",
                "BotaniaSparkRendererColorMixin");
        bind(all(BOTANIA, BOTANIVERSE, AE2), "BotaniverseManaSparkColorMixin", "BotaniverseSparkRendererColorMixin");
        bind(all(BOTANIA, BOTANIA_APPLIE, AE2), "BotaniaApplieChannelSparkColorMixin", "BotaniaApplieChannelNetworkColorMixin");
        bind(all(WANDS_FIX), "BetterBuildersWandsFixShiftUndoMixin");
        bind(all(CHERRY), "CherryWorldHelperMixin");
        bind(ASTRAL_RESEARCH, "AstralCraftingGateMixin", "AstralSlotCraftingGateMixin",
                "AstralKnowledgeShareMixin", "AstralResearchPageMixin", "AstralResearchEntryMixin",
                "ThaumcraftScanningManagerMixin", "AstralActiveCraftingTaskMixin",
                "ThaumcraftResearchCommandMixin", "AstralResearchManagerMixin", "AstralResearchBrowserMixin");
        bind(all(ASTRAL_SORCERY), "AstralCrystalTooltipMixin");
        bind(all(XNET), "XNetControllerPowerMixin");
        bind(all(ENERGIZEXP), "EnerGizeXPRegistryMixin", "EnerGizeXPRecipeMixin", "EnerGizeXPLifecycleMixin",
                "EnerGizeXPWorldGenMixin", "EnerGizeXPConvertorMixin", "EnerGizeXPUltimateBlockMixin",
                "EnerGizeXPBlockPropertiesMixin", "EnerGizeXPGuiHandlerMixin", "EnerGizeXPCreativeTabMixin",
                "EnerGizeXPClientProxyMixin", "ArcaneCoreModelLoaderMixin", "ArcaneCoreUltimateBlockModelMixin");
        bind(TRANSPARENT_MACHINES, "TransparentMachineBlockBehaviorMixin", "TransparentMachineBlockRenderMixin");
        bind(all(AE2, AE2_FLUID_CRAFT), "TransparentAEBaseBlockBehaviorMixin",
                "AE2FluidCraftMolecularAssemblerMixin", "AE2FluidCraftSelfAssemblerMixin",
                "AE2FluidCraftSelfAssemblerPatternSlotMixin");
        bind(all(AE2, IMMERSIVE_ENGINEERING), "AE2ImmersiveMultiblockInsertionMixin");
        bind(all(AVARITIA), "AvaritiaNeutroniumCompressorMixin", "AvaritiaCompressorSlotMixin",
                "AvaritiaCompressorClickMixin", "AvaritiaCompressorInputSlotMixin");
        bind(all(FFD), "FFDOsvFluoriteBiomeMixin", "RawCoalFurnaceRecipeMixin",
                "VanillaCoalFurnaceSmokeMixin", "FFDCoalFurnaceSmokeMixin", "FFDWaterloggedModelIndexMixin");
        bind(all(FFD, MEKANISM), "FFDRawOreMekanismRecipeMixin");
        bind(all(MORE_TCON), "MoreTconIrradiumWorldgenMixin");
        bind(all(FFD, CRAFT_TWEAKER), "CraftTweakerRawOreFurnaceMixin");
        bind(all(FFD, CRAFT_TWEAKER, MOD_TWEAKER, COFH_CORE, THERMAL_EXPANSION), "ModTweakerRawOrePulverizerMixin");
        bind(all(HAMMER_LIB), "HammerLibLocalSplashMixin");
        bind(all(KONKRETE), "KonkreteLocalizationCopyMixin");
        bind(all(MORE_TCON, TCONSTRUCT, JEI), "MoreTConJeiDisplayCacheMixin");
        bind(all(CTM), "CTMMetadataFailureCacheMixin");
        bind(all(STELLAR_CORE), "SelectorPredicateCacheMixin");
        bind(all(CUSTOM_LOADING_SCREEN), "CustomLoadingScreenProgressDelayMixin");
        bind(any(ACTINIUM, ANGELICA), "ActiniumPixelPackReadMixin");
    }

    private IntegrationRequirements() {
    }

    public static Rule forMixin(String name) {
        return MIXINS.get(name.substring(name.lastIndexOf('.') + 1));
    }

    public static Map<String, Rule> mixins() {
        return Collections.unmodifiableMap(MIXINS);
    }

    public static Rule all(OptionalMod... mods) {
        return new Rule(false, mods);
    }

    private static Rule any(OptionalMod... mods) {
        return new Rule(true, mods);
    }

    private static void bind(Rule rule, String... names) {
        for (String name : names) {
            if (MIXINS.put(name, rule) != null) throw new IllegalStateException("Duplicate mixin rule: " + name);
        }
    }

    public static final class Rule {
        private final boolean alternatives;
        private final OptionalMod[] mods;

        private Rule(boolean alternatives, OptionalMod[] mods) {
            this.alternatives = alternatives;
            this.mods = mods.clone();
        }

        public boolean enabled(Predicate<OptionalMod> available) {
            for (OptionalMod mod : mods) {
                if (available.test(mod) == alternatives) return alternatives;
            }
            return !alternatives;
        }
    }
}
