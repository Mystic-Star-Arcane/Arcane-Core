package com.arcanecore.compat;

/** Optional integrations, using resources rather than loading mod classes. */
public enum OptionalMod {
    THAUMCRAFT("thaumcraft", "thaumcraft/api/ThaumcraftApi.class"),
    COFH_CORE("cofhcore", "cofh/core/block/TileCore.class"),
    COGWORK_BRIDGE("cogworkbridge", "com/cogwork/cogworkbridge/content/processing/UpstreamProcessingRecipes.class"),
    UNI_DICT("unidict", "wanion/unidict/UniDict.class"),
    THERMAL_FOUNDATION("thermalfoundation", "cofh/thermalfoundation/ThermalFoundation.class"),
    THERMAL_EXPANSION("thermalexpansion", "cofh/thermalexpansion/ThermalExpansion.class"),
    CAVE_BIOMES("cavebiomesapi", "net/celestiald/cavebiomes/api/WorldHeightAPI.class"),
    CAVES_NOT_CLIFFS("cavesnotcliffs", "net/celestiald/cavesnotcliffs/core/CavesNotCliffsCorePlugin.class"),
    FFD("farmers_future_delight", "xy177/farmersfuturedelight/core/FFDHeightHooks.class"),
    SIMPLE_VOID_WORLD("simplevoidworld", "me/modmuss50/svw/world/VoidWorldProvider.class"),
    AE2("appliedenergistics2", "appeng/core/Api.class"),
    NAE2("nae2", "co/neeve/nae2/NAE2.class"),
    AE2_FLUID_CRAFT("ae2fc", "com/glodblock/github/common/tile/TileFluidAssembler.class"),
    BOTANIA("botania", "vazkii/botania/api/corporea/ICorporeaSpark.class"),
    BOTANIVERSE("botaniverse", "com/aeternal/botaniverse/common/entity/sparks/EntitySparkNilfheim.class"),
    BOTANIA_APPLIE("botania_applie", "nyonio/entity/EntityChannelSpark.class"),
    WANDS_FIX("betterbuilderswandsfix", "com/xinyihl/betterbuilderswandsfix/common/Utils.class"),
    CHERRY("suikecherry", "suike/suikecherry/world/WorldHelper.class"),
    BAUBLES_EX("baubles", "baubles/api/BaubleTypeEx.class"),
    RANDOM_THINGS("randomthings", "lumien/randomthings/item/ItemTimeInABottle.class"),
    ASTRAL_SORCERY("astralsorcery", "hellfirepvp/astralsorcery/common/data/research/PlayerProgress.class"),
    THAUMIC_CONCILIUM("thaumicconcilium", "com/keletu/thaumicconcilium/util/PolishRecipe.class"),
    THAUMIC_JEI("thaumicjei", "com/buuz135/thaumicjei/category/InfusionCategory.class"),
    JEI("jei", "mezz/jei/api/IModPlugin.class"),
    MEKANISM("mekanism", "mekanism/common/Mekanism.class"),
    MEKANISM_MULTIBLOCK("mekanismmultiblockmachine", "mekanism/multiblockmachine/common/MekanismMultiblockMachine.class"),
    REID("jeid", "org/dimdev/jeid/JEID.class"),
    XNET("xnet", "mcjty/xnet/blocks/controller/TileEntityController.class"),
    XRAY("xray", "com/xray/xray/Controller.class"),
    ENERGIZEXP("energizexp", "mods/favoslav/energizexp/EnerGizeXP.class"),
    NUCLEARCRAFT("nuclearcraft", "nc/NuclearCraft.class"),
    AVARITIA("avaritia", "morph/avaritia/Avaritia.class"),
    IMMERSIVE_ENGINEERING("immersiveengineering", "blusunrize/immersiveengineering/common/blocks/TileEntityMultiblockPart.class"),
    MORE_TCON("moretcon", "com/existingeevee/moretcon/compat/jei/MoreTConJEIPlugin.class"),
    TCONSTRUCT("tconstruct", "slimeknights/tconstruct/library/tools/ToolCore.class"),
    CRAFT_TWEAKER("crafttweaker", "crafttweaker/mc1120/actions/ActionAddFurnaceRecipe.class"),
    MOD_TWEAKER("modtweaker", "com/blamejared/compat/thermalexpansion/Pulverizer$Add.class"),
    HAMMER_LIB("hammercore", "com/zeitheron/hammercore/client/witty/DaylengthSplashes.class"),
    KONKRETE("konkrete", "de/keksuccino/konkrete/localization/Locals.class"),
    CTM("ctm", "team/chisel/ctm/client/util/ResourceUtil.class"),
    STELLAR_CORE("stellar_core", "github/kasuminova/stellarcore/common/config/StellarCoreConfig.class"),
    CUSTOM_LOADING_SCREEN("customloadingscreen", "alexiil/mc/mod/load/ModLoadingListener.class"),
    ACTINIUM("actinium", "com/gtnewhorizons/angelica/glsm/GLStateManager.class"),
    ANGELICA("angelica", "com/gtnewhorizons/angelica/glsm/GLStateManager.class"),
    FLUIDLOGGED_API("fluidlogged_api", "git/jbredwards/fluidlogged_api/api/util/FluidState.class");

    public final String modId;
    public final String marker;

    OptionalMod(String modId, String marker) {
        this.modId = modId;
        this.marker = marker;
    }

    public boolean isPresent(ClassLoader loader) {
        return loader != null && loader.getResource(marker) != null;
    }
}
