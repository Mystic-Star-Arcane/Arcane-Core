import crafttweaker.liquid.ILiquidStack;

// Raw ore melts to two thirds of an ingot. Skip materials without a fluid.
for entry in oreDict.entries {
    val oreName = entry.name;
    if (oreName.startsWith("raw") && oreName.length > 3) {
        val material = oreName.substring(3).toLowerCase();
        var names as string[] = [material, "molten_" + material, "molten" + material, "liquid" + material];

        // Match FFD's fluid choices and the modpack's nonstandard fluid names.
        if (material == "aluminium" || material == "aluminum") {
            names = ["aluminium", "aluminum", "molten_aluminium", "molten_aluminum"];
        } else if (material == "gallium" || material == "irradium" || material == "octine"
                || material == "syrmorite" || material == "gravitonium" || material == "zracohlium") {
            names = ["liquid" + material, material, "molten_" + material, "molten" + material];
        } else if (material == "palladium") {
            names = ["palladium_fluid", "palladium", "molten_palladium", "moltenpalladium"];
        } else if (material == "cerulean" || material == "moonstone") {
            names = ["tamolten" + material, material, "molten_" + material, "molten" + material];
        } else if (material == "rosegold") {
            names = ["rosegold", "rose_gold", "molten_rosegold", "molten_rose_gold"];
        } else if (material == "astralstarmetal") {
            names = ["starmetal", "astral_starmetal", "astralstarmetal", "molten_starmetal", "liquidstarmetal", "molten_astral_starmetal"];
        }

        var chosen as ILiquidStack = null;
        for name in names {
            val liquid = game.getLiquid(name);
            if (!isNull(liquid)) {
                if (isNull(chosen)) {
                    chosen = liquid;
                }
                // FFD registers its default after scripts have run. Cancel only
                // the competing fluid+raw-item pairs, not other melting recipes.
                for rawItem in entry.items {
                    mods.tconstruct.Melting.removeRecipe(liquid, rawItem);
                }
            }
        }
        if (!isNull(chosen)) {
            for rawItem in entry.items {
                mods.tconstruct.Melting.addRecipe(chosen * 96, rawItem);
            }
        }
    }
}
