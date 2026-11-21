import mods.nuclearcraft.Infuser;

/*流体注入
mods.nuclearcraft.Infuser.addRecipe(IIngredient itemInput, ILiquidStack fluidInput, IIngredient itemOutput, @Optional double timeMultiplier, @Optional double powerMultiplier, @Optional double processRadiation);
mods.nuclearcraft.Infuser.addRecipe(, , , , , );
*/

mods.nuclearcraft.Infuser.addRecipe(<mekanism:emptycrystals>, <liquid:ic2uu_matter> * 2000, <mekanism:cosmicmatter>, 20.0, 40.0, 0.0);
mods.nuclearcraft.Infuser.addRecipe(<ore:dirt>, <liquid:flux_goo> * 1000, <thaumcraft:taint_soil>, 1.0, 1.0, 0.0);
mods.nuclearcraft.Infuser.addRecipe(<ore:stone>, <liquid:flux_goo> * 1000, <thaumcraft:taint_rock>, 1.0, 1.0, 0.0);
mods.nuclearcraft.Infuser.addRecipe(<ore:logWood>, <liquid:flux_goo> * 1000, <thaumcraft:taint_log>, 1.0, 1.0, 0.0);
