#loader crafttweaker

import mods.cogworkbridge.Recipes;

// 动力搅拌器：每次消耗 1000 mB 水，以及下列两种物品各 1 个。
// 超级加热；产出 1000 mB 故障奇点液体，无物品产物。
Recipes.addBasin(
    "mixing",
    "mystic_star/mixing/fault_singularity_liquid",
    [<appliedenergistics2:material:47>, <deepmoblearning:glitch_fragment>],
    [<liquid:water> * 1000],
    null,
    <liquid:fault_singularity_liquid> * 1000,
    2
);

// 参数顺序：类型、唯一配方名、物品输入数组、流体输入数组、物品产物、流体产物、热量。
// 热量：0 = 无需加热，1 = 普通加热，2 = 超级加热。
// 不使用的产物填 null；物品产物与流体产物至少填写一种。
// 无物品输入或无流体输入时，对应数组填 []。
// 单个流体输入/产物最多 1000 mB；流体输入最多两种。
// 以下为注释模板；复制到注释外，填写唯一配方名、输入和产物后使用。

/*
// 无需加热
Recipes.addBasin(
    "mixing",
    "mystic_star/mixing/",
    [],   // 物品输入，例如 [<minecraft:iron_ingot> * 2]
    [],   // 流体输入，例如 [<liquid:water> * 250]
    null, // 物品产物，例如 <minecraft:gold_ingot>
    null, // 流体产物，例如 <liquid:water> * 250
    0
);

// 普通加热
Recipes.addBasin(
    "mixing",
    "mystic_star/mixing/",
    [],   // 物品输入
    [],   // 流体输入
    null, // 物品产物
    null, // 流体产物
    1
);

// 超级加热
Recipes.addBasin(
    "mixing",
    "mystic_star/mixing/",
    [],   // 物品输入
    [],   // 流体输入
    null, // 物品产物
    null, // 流体产物
    2
);
*/
