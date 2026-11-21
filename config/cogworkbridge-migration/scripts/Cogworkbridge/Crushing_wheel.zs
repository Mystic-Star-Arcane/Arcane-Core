import mods.cogworkbridge.Recipes;

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/cinnabar",
    <thaumcraft:ore_cinnabar>,
    [<thermalfoundation:material:866>, <nuclearcraft:gem_dust:2>],
    [1.0, 0.2], 200
);

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/ancient_debris",
    <farmers_future_delight:ancient_debris>,
    [<contenttweaker:dustdebris> * 2, <nuclearcraft:gem_dust:2>],
    [1.0, 0.2], 200
);

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/netherite_ingot",
    <farmers_future_delight:netherite_ingot>,
    [<contenttweaker:dustnetherite>],
    [1.0], 100
);

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/ender_pearl",
    <minecraft:ender_pearl>,
    [<appliedenergistics2:material:46>],
    [1.0], 100
);

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/infinity_cell_cobblestone",
    <extendedae:infinity_cell>.withTag({r: {Craft: 0 as byte, Cnt: 1 as long, Count: 1, id: "minecraft:cobblestone", Damage: 0 as short, Req: 0 as long}, t: "i"}),
    [<extendedae:infinity_cell>.withTag({r: {Craft: 0 as byte, Cnt: 1 as long, Count: 1, id: "minecraft:gravel", Damage: 0 as short, Req: 0 as long}, t: "i"})],
    [1.0], 200
);

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/infinity_cell_gravel",
    <extendedae:infinity_cell>.withTag({r: {Craft: 0 as byte, Cnt: 1 as long, Count: 1, id: "minecraft:gravel", Damage: 0 as short, Req: 0 as long}, t: "i"}),
    [<extendedae:infinity_cell>.withTag({r: {Craft: 0 as byte, Cnt: 1 as long, Count: 1, id: "minecraft:sand", Damage: 0 as short, Req: 0 as long}, t: "i"})],
    [1.0], 200
);

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/immersiveengineering_coke",
    <immersiveengineering:material:6>,
    [<immersiveengineering:material:17>],
    [1.0], 100
);

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/thermalfoundation_coke",
    <thermalfoundation:material:802>,
    [<immersiveengineering:material:17>],
    [1.0], 100
);

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/ic2_coke",
    <ic2:coke>,
    [<immersiveengineering:material:17>],
    [1.0], 100
);

Recipes.addRecipe(
    "crushing", "mystic_star/crushing_wheel/amethyst_shard",
    <farmers_future_delight:amethyst_shard>,
    [<hexcasting:amethyst_dust>],
    [1.0], 100
);
