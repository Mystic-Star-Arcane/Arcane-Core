import mods.cogworkbridge.Recipes;

/*
Recipes.addFilling(
    "mystic_star/spout/",
    ,
    ,

);
*/
Recipes.addFilling(
    "mystic_star/spout/plasma",
    <contenttweaker:plasma>,
    <mekanism:emptycrystals>,
    <liquid:plasma_> * 1000
);

// ME 玻璃线缆 -> 同色 ME 包层线缆（16 种染色 + 无色）。
// 注液器每次仅消耗 1 个输入：1 根 + 25 mB -> 1 根；处理 4 根合计消耗 100 mB。
// 白色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_white",
    <appliedenergistics2:part:20>,
    <appliedenergistics2:part:0>,
    <liquid:fault_singularity_liquid> * 25
);
// 橙色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_orange",
    <appliedenergistics2:part:21>,
    <appliedenergistics2:part:1>,
    <liquid:fault_singularity_liquid> * 25
);
// 品红色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_magenta",
    <appliedenergistics2:part:22>,
    <appliedenergistics2:part:2>,
    <liquid:fault_singularity_liquid> * 25
);
// 淡蓝色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_light_blue",
    <appliedenergistics2:part:23>,
    <appliedenergistics2:part:3>,
    <liquid:fault_singularity_liquid> * 25
);
// 黄色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_yellow",
    <appliedenergistics2:part:24>,
    <appliedenergistics2:part:4>,
    <liquid:fault_singularity_liquid> * 25
);
// 黄绿色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_lime",
    <appliedenergistics2:part:25>,
    <appliedenergistics2:part:5>,
    <liquid:fault_singularity_liquid> * 25
);
// 粉红色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_pink",
    <appliedenergistics2:part:26>,
    <appliedenergistics2:part:6>,
    <liquid:fault_singularity_liquid> * 25
);
// 灰色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_gray",
    <appliedenergistics2:part:27>,
    <appliedenergistics2:part:7>,
    <liquid:fault_singularity_liquid> * 25
);
// 淡灰色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_light_gray",
    <appliedenergistics2:part:28>,
    <appliedenergistics2:part:8>,
    <liquid:fault_singularity_liquid> * 25
);
// 青色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_cyan",
    <appliedenergistics2:part:29>,
    <appliedenergistics2:part:9>,
    <liquid:fault_singularity_liquid> * 25
);
// 紫色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_purple",
    <appliedenergistics2:part:30>,
    <appliedenergistics2:part:10>,
    <liquid:fault_singularity_liquid> * 25
);
// 蓝色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_blue",
    <appliedenergistics2:part:31>,
    <appliedenergistics2:part:11>,
    <liquid:fault_singularity_liquid> * 25
);
// 棕色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_brown",
    <appliedenergistics2:part:32>,
    <appliedenergistics2:part:12>,
    <liquid:fault_singularity_liquid> * 25
);
// 绿色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_green",
    <appliedenergistics2:part:33>,
    <appliedenergistics2:part:13>,
    <liquid:fault_singularity_liquid> * 25
);
// 红色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_red",
    <appliedenergistics2:part:34>,
    <appliedenergistics2:part:14>,
    <liquid:fault_singularity_liquid> * 25
);
// 黑色
Recipes.addFilling(
    "mystic_star/spout/covered_cable_black",
    <appliedenergistics2:part:35>,
    <appliedenergistics2:part:15>,
    <liquid:fault_singularity_liquid> * 25
);
// 无色（福鲁伊克斯）
Recipes.addFilling(
    "mystic_star/spout/covered_cable_fluix",
    <appliedenergistics2:part:36>,
    <appliedenergistics2:part:16>,
    <liquid:fault_singularity_liquid> * 25
);
