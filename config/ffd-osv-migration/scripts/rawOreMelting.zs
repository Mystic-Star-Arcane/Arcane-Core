import crafttweaker.liquid.ILiquidStack;
import crafttweaker.item.IItemStack;
import native.java.util.LinkedList;
import native.net.minecraft.item.ItemStack;
import native.net.minecraftforge.fluids.FluidStack;
import native.org.apache.commons.lang3.ClassUtils;
import native.org.apache.commons.lang3.reflect.FieldUtils;
import native.slimeknights.tconstruct.library.TinkerRegistry;
import native.slimeknights.tconstruct.library.smeltery.MeltingRecipe;

// ModTweaker's removeRecipe only cancels future registrations; it does not
// remove recipes already in this list. Access the installed TConstruct list so
// exclusive old recipes can actually be removed without deleting shared ones.
// The installed TConstruct version initializes this field with LinkedList.
// Refer to its concrete type: CraftTweaker treats java.util.List as an array.
val meltingRecipes = FieldUtils.readStaticField(TinkerRegistry.class, "meltingRegistry", true) as LinkedList;
var removed = 0;
var added = 0;

for entry in oreDict.entries {
    val oreName = entry.name;
    var material = "";
    var amount = 96;
    if (oreName.startsWith("raw") && oreName.length > 3) {
        material = oreName.substring(3).toLowerCase();
    } else if (oreName.startsWith("blockRaw") && oreName.length > 8) {
        material = oreName.substring(8).toLowerCase();
        amount = 864; // A block contains nine raw ores.
    }

    if (material != "") {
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
            if (!isNull(liquid) && isNull(chosen)) {
                chosen = liquid;
            }
        }

        // Register immediately: FFD checks getMelting() at load-complete and
        // skips its own 288/2592 mB recipes when a recipe already exists.
        if (!isNull(chosen)) {
            val output = (chosen * amount) as FluidStack;
            for rawItem in entry.items {
                // A wildcard could also match unrelated metadata of the item.
                if (rawItem.damage != 32767) {
                    val stack = rawItem as ItemStack;
                    // Keep the old recipes if another mod cancels registration.
                    val previousRecipes = TinkerRegistry.getAllMeltingRecipies();
                    val oldSize = meltingRecipes.size();
                    TinkerRegistry.registerMelting(stack, output.getFluid(), amount);
                    if (meltingRecipes.size() > oldSize) {
                        val exactRecipe = meltingRecipes.get(meltingRecipes.size() - 1) as MeltingRecipe;
                        // The snapshot excludes the new recipe and is safe to
                        // traverse while removing from the live registry.
                        for oldValue in previousRecipes {
                            val old = oldValue as MeltingRecipe;
                            if (old.matches(stack)) {
                                val inputs = old.input.getInputs();
                                val matchType = ClassUtils.getShortClassName(old.input, "");
                                if (inputs.length == 1 && (matchType == "RecipeMatch.ItemCombination" || matchType == "RecipeMatch.Item")) {
                                    val oldInput = (inputs[0] as ItemStack) as IItemStack;
                                    if (oldInput.damage != 32767) {
                                        meltingRecipes.remove(old);
                                        removed += 1;
                                    }
                                }
                            }
                        }
                        // Shared/ore-dictionary recipes remain available for
                        // other inputs, while this exact recipe takes priority.
                        meltingRecipes.remove(exactRecipe);
                        meltingRecipes.add(0, exactRecipe);
                        added += 1;
                    } else {
                        print("[rawOreMelting] Melting registration was cancelled: " + rawItem.displayName);
                    }
                }
            }
        }
    }
}

print("[rawOreMelting] Removed " + removed + " exclusive old recipes; registered " + added + " raw ore/block recipes.");
