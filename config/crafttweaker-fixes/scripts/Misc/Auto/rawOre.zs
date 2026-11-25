#loader crafttweaker crushed_raw_postinit

import crafttweaker.oredict.IOreDictEntry;
import crafttweaker.item.IItemStack;
import mods.cogworkbridge.Recipes as CogRecipes;
import mods.farmersfuturedelight.BlastFurnace;
import mods.zenutils.ZenUtils;

function materialEntry(prefix as string, material as string) as IOreDictEntry {
    val entry = oreDict.get(prefix + material);
    if (entry.empty && material == "Aluminum") { return oreDict.get(prefix + "Aluminium"); }
    return entry;
}

function hasNuggetToIngotRecipe(ingot as IOreDictEntry, piece as IItemStack) as bool {
    for recipe in recipes.getRecipesFor(ingot) {
        if (recipe.output.amount != 1) { continue; }
        val inputs = recipe.ingredients1D;
        if (inputs.length != 9) { continue; }
        if (recipe.shaped) {
            val grid = recipe.ingredients2D;
            if (grid.length != 3 || grid[0].length != 3 || grid[1].length != 3 || grid[2].length != 3) { continue; }
        }
        var matches = true;
        for input in inputs {
            if (input == null || !input.matches(piece)) {
                matches = false;
                break;
            }
        }
        if (matches) { return true; }
    }
    return false;
}

if (ZenUtils.currentLoader() == "crafttweaker") {
    for entry in oreDict.entries {
        if (!entry.name.startsWith("raw") || entry.name == "rawCoal") { continue; }
        var material = entry.name.substring("raw".length);
        if (material == "Aluminium") { material = "Aluminum"; }
        if (materialEntry("ore", material).empty) { continue; }
        val shard = materialEntry("shard", material);
        val clump = materialEntry("clump", material);
        val dust = materialEntry("dust", material);
        val nugget = materialEntry("nugget", material);
        val crushed = materialEntry("crushed", material);
        val ingot = materialEntry("ingot", material);
        val dirty = materialEntry("dirty", material);

        for rawItem in entry.items {
            if (!nugget.empty) {
                if (!ingot.empty) { furnace.remove(ingot, rawItem); }
                furnace.addRecipe(nugget.firstItem * 6, rawItem);
            }
            if (!dust.empty) {
                mods.mekanism.enrichment.addRecipe(rawItem * 3, dust.firstItem * 4);
                mods.thermalexpansion.Pulverizer.addRecipe(dust.firstItem * 4, rawItem * 3, 4000);
            }
            if (!shard.empty) { mods.mekanism.chemical.injection.addRecipe(rawItem * 3, <gas:hydrogenchloride>, shard.firstItem * 8); }
            if (!clump.empty) { mods.mekanism.purification.addRecipe(rawItem, clump.firstItem * 2); }
            if (!crushed.empty) { mods.ic2.Macerator.addRecipe(crushed.firstItem * 4, rawItem * 3); }
        }
        if (!crushed.empty && !ingot.empty && !crushed.firstItem.definition.id.startsWith("cogworkbridge:crushed_raw_")) {
            furnace.addRecipe(ingot.firstItem, crushed.firstItem, 0.0);
        }
        if (!clump.empty && !dirty.empty) { mods.mekanism.crusher.addRecipe(clump.firstItem, dirty.firstItem); }
        if (!dirty.empty && !dust.empty) { mods.mekanism.enrichment.addRecipe(dirty.firstItem, dust.firstItem); }
        if (!shard.empty && !dust.empty) { mods.mekanism.purification.addRecipe(shard.firstItem * 1, dust.firstItem * 2); }
        if (!ingot.empty && !nugget.empty) {
            val piece = nugget.firstItem;
            if (!hasNuggetToIngotRecipe(ingot, piece)) {
                recipes.addShapeless(ingot.firstItem, [piece, piece, piece, piece, piece, piece, piece, piece, piece]);
            }
            recipes.addShapeless(piece * 9, [ingot.firstItem]);
        }
    }
}

if (ZenUtils.currentLoader() == "crushed_raw_postinit") {
    print("[rawOre] Replacing crushed ore washing and smelting after Cog postInit");
    for oldRecipe in furnace.all {
        if (oldRecipe.input.definition.id.startsWith("cogworkbridge:crushed_raw_")) {
            furnace.remove(oldRecipe.output, oldRecipe.input);
        }
    }
    for definition in game.items {
        val crushedId = definition.id;
        if (!crushedId.startsWith("cogworkbridge:crushed_raw_")) { continue; }
        val crushedItem = definition.makeStack(0);
        val material = crushedId.substring("cogworkbridge:crushed_raw_".length);
        val suffix = material.substring(0, 1).toUpperCase() + material.substring(1);
        var nugget = oreDict.get("nugget" + suffix);
        for entry in crushedItem.ores {
            if (nugget.empty && entry.name.startsWith("crushedRaw")) {
                nugget = oreDict.get("nugget" + entry.name.substring("crushedRaw".length));
            }
        }
        if (nugget.empty && material == "aluminum") { nugget = oreDict.get("nuggetAluminium"); }
        if (nugget.empty && material == "quicksilver") { nugget = oreDict.get("nuggetMercury"); }

        CogRecipes.removeInput("splashing", crushedItem);
        CogRecipes.removeInput("blasting", crushedItem);
        BlastFurnace.removeRecipe(crushedItem);
        if (!nugget.empty) {
            val output = nugget.firstItem * 6;
            CogRecipes.add("splashing", "mystic_star/crushed_raw/washing/" + material, output, crushedItem);
            CogRecipes.add("blasting", "mystic_star/crushed_raw/blasting/" + material, output, crushedItem);
            furnace.addRecipe(output, crushedItem, 0.1);
            BlastFurnace.addRecipe(crushedItem, output, 100, 0.1);
        } else {
            print("[rawOre] No matching nugget; removed old washing and smelting recipes for " + crushedId);
        }
    }
}
