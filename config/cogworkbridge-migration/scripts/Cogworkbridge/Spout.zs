#loader crafttweaker

import mods.cogworkbridge.Recipes;
import mods.cogworkbridge.Assembly;
import mods.cogworkbridge.AssemblyStep;

// 保留原流体转置机配方的输入、产物、元数据和总液量，每次消耗 1 个输入物品。
// 单次注液最多 1000 mB；超出时使用原生流水线分步注液，全部完成后才产出成品。
// 流水线以输入物品作为带进度 NBT 的中间物品，可继续送入注液器完成。
// 注液器接口没有 RF 耗能参数；本文件不改变原热力转置机配方。
// 修改后重启游戏加载，不使用 /ct reload。

// 水晶、控制棒与材料
Recipes.addFilling(
    "mystic_star/spout/plasma",
    <contenttweaker:plasma>,
    <mekanism:emptycrystals>,
    <liquid:plasma_> * 1000
);
// 总计 1440 mB，分 2 次注液。
Assembly.add(
    "mystic_star/spout/control_rod_assembly",
    <contenttweaker:null_control_rod_assembly>,
    <contenttweaker:null_control_rod_assembly>,
    [
        AssemblyStep.fill(<liquid:californium_252> * 1000),
        AssemblyStep.fill(<liquid:californium_252> * 440)
    ],
    1,
    [<contenttweaker:control_rod_assembly>],
    [1.0]
);
Recipes.addFilling(
    "mystic_star/spout/fluxed_electrum_ingot",
    <redstonearsenal:material:32>,
    <thermalfoundation:material:161>,
    <liquid:redstone> * 200
);

// Valasium 海绵
Recipes.addFilling(
    "mystic_star/spout/valasium_sponge_2",
    <moretcon:itemvalasiumsponge:2>,
    <moretcon:itemvalasiumsponge:1>,
    <liquid:liquidfusionite> * 288
);
Recipes.addFilling(
    "mystic_star/spout/valasium_sponge_3",
    <moretcon:itemvalasiumsponge:3>,
    <moretcon:itemvalasiumsponge:2>,
    <liquid:liquidgallium> * 576
);
// 总计 1296 mB，分 2 次注液。
Assembly.add(
    "mystic_star/spout/valasium_sponge_4",
    <moretcon:itemvalasiumsponge:3>,
    <moretcon:itemvalasiumsponge:3>,
    [
        AssemblyStep.fill(<liquid:liquidgravitonium> * 1000),
        AssemblyStep.fill(<liquid:liquidgravitonium> * 296)
    ],
    1,
    [<moretcon:itemvalasiumsponge:4>],
    [1.0]
);
// 总计 5184 mB，分 6 次注液。
Assembly.add(
    "mystic_star/spout/valasium_sponge_5",
    <moretcon:itemvalasiumsponge:4>,
    <moretcon:itemvalasiumsponge:4>,
    [
        AssemblyStep.fill(<liquid:cobalt> * 1000),
        AssemblyStep.fill(<liquid:cobalt> * 1000),
        AssemblyStep.fill(<liquid:cobalt> * 1000),
        AssemblyStep.fill(<liquid:cobalt> * 1000),
        AssemblyStep.fill(<liquid:cobalt> * 1000),
        AssemblyStep.fill(<liquid:cobalt> * 184)
    ],
    1,
    [<moretcon:itemvalasiumsponge:5>],
    [1.0]
);
// 总计 5184 mB，分 6 次注液。
Assembly.add(
    "mystic_star/spout/valasium_sponge",
    <moretcon:itemvalasiumsponge:5>,
    <moretcon:itemvalasiumsponge:5>,
    [
        AssemblyStep.fill(<liquid:steel> * 1000),
        AssemblyStep.fill(<liquid:steel> * 1000),
        AssemblyStep.fill(<liquid:steel> * 1000),
        AssemblyStep.fill(<liquid:steel> * 1000),
        AssemblyStep.fill(<liquid:steel> * 1000),
        AssemblyStep.fill(<liquid:steel> * 184)
    ],
    1,
    [<moretcon:itemvalasiumsponge>],
    [1.0]
);

// Solarsteel 海绵
Recipes.addFilling(
    "mystic_star/spout/solarsteel_sponge_2",
    <moretcon:itemsolarsteelsponge:2>,
    <moretcon:itemsolarsteelsponge:1>,
    <liquid:liquidfusionite> * 288
);
// 总计 1296 mB，分 2 次注液。
Assembly.add(
    "mystic_star/spout/solarsteel_sponge_3",
    <moretcon:itemsolarsteelsponge:2>,
    <moretcon:itemsolarsteelsponge:2>,
    [
        AssemblyStep.fill(<liquid:liquidhydrogen> * 1000),
        AssemblyStep.fill(<liquid:liquidhydrogen> * 296)
    ],
    1,
    [<moretcon:itemsolarsteelsponge:3>],
    [1.0]
);
Recipes.addFilling(
    "mystic_star/spout/solarsteel_sponge",
    <moretcon:itemsolarsteelsponge>,
    <moretcon:itemvalasiumsponge:3>,
    <liquid:steel> * 576
);

// Trichromadentium 海绵
// 总计 1152 mB，分 2 次注液。
Assembly.add(
    "mystic_star/spout/trichromadentium_sponge_2",
    <moretcon:itemtrichromadentiumsponge:1>,
    <moretcon:itemtrichromadentiumsponge:1>,
    [
        AssemblyStep.fill(<liquid:iron> * 1000),
        AssemblyStep.fill(<liquid:iron> * 152)
    ],
    1,
    [<moretcon:itemtrichromadentiumsponge:2>],
    [1.0]
);
// 总计 1152 mB，分 2 次注液。
Assembly.add(
    "mystic_star/spout/trichromadentium_sponge_3",
    <moretcon:itemtrichromadentiumsponge:2>,
    <moretcon:itemtrichromadentiumsponge:2>,
    [
        AssemblyStep.fill(<liquid:liquidirradium> * 1000),
        AssemblyStep.fill(<liquid:liquidirradium> * 152)
    ],
    1,
    [<moretcon:itemtrichromadentiumsponge:3>],
    [1.0]
);
// 总计 1152 mB，分 2 次注液。
Assembly.add(
    "mystic_star/spout/trichromadentium_sponge_4",
    <moretcon:itemtrichromadentiumsponge:3>,
    <moretcon:itemtrichromadentiumsponge:3>,
    [
        AssemblyStep.fill(<liquid:cobalt> * 1000),
        AssemblyStep.fill(<liquid:cobalt> * 152)
    ],
    1,
    [<moretcon:itemtrichromadentiumsponge:4>],
    [1.0]
);
// 总计 1152 mB，分 2 次注液。
Assembly.add(
    "mystic_star/spout/trichromadentium_sponge",
    <moretcon:itemtrichromadentiumsponge:4>,
    <moretcon:itemtrichromadentiumsponge:4>,
    [
        AssemblyStep.fill(<liquid:obsidian> * 1000),
        AssemblyStep.fill(<liquid:obsidian> * 152)
    ],
    1,
    [<moretcon:itemtrichromadentiumsponge>],
    [1.0]
);

// Sanguiseelium 海绵
Recipes.addFilling(
    "mystic_star/spout/sanguiseelium_sponge_2",
    <moretcon:itemsanguiseeliumsponge:2>,
    <moretcon:itemsanguiseeliumsponge:1>,
    <liquid:liquidhallowsite> * 576
);
Recipes.addFilling(
    "mystic_star/spout/sanguiseelium_sponge_3",
    <moretcon:itemsanguiseeliumsponge:3>,
    <moretcon:itemsanguiseeliumsponge:2>,
    <liquid:liquidgallium> * 288
);
Recipes.addFilling(
    "mystic_star/spout/sanguiseelium_sponge_4",
    <moretcon:itemsanguiseeliumsponge:4>,
    <moretcon:itemsanguiseeliumsponge:3>,
    <liquid:liquifiedsouls> * 576
);
// 总计 2000 mB，分 2 次注液。
Assembly.add(
    "mystic_star/spout/sanguiseelium_sponge",
    <moretcon:itemsanguiseeliumsponge:4>,
    <moretcon:itemsanguiseeliumsponge:4>,
    [
        AssemblyStep.fill(<liquid:blood> * 1000),
        AssemblyStep.fill(<liquid:blood> * 1000)
    ],
    1,
    [<moretcon:itemsanguiseeliumsponge>],
    [1.0]
);

// Atronium 海绵
Recipes.addFilling(
    "mystic_star/spout/atronium_sponge_2",
    <moretcon:itematroniumsponge:2>,
    <moretcon:itematroniumsponge:1>,
    <liquid:liquidgallium> * 288
);
Recipes.addFilling(
    "mystic_star/spout/atronium_sponge_3",
    <moretcon:itematroniumsponge:3>,
    <moretcon:itematroniumsponge:2>,
    <liquid:liquidfusionite> * 144
);
Recipes.addFilling(
    "mystic_star/spout/atronium_sponge_4",
    <moretcon:itematroniumsponge:4>,
    <moretcon:itematroniumsponge:3>,
    <liquid:liquidrunesteel> * 576
);
// 总计 1152 mB，分 2 次注液。
Assembly.add(
    "mystic_star/spout/atronium_sponge",
    <moretcon:itematroniumsponge:4>,
    <moretcon:itematroniumsponge:4>,
    [
        AssemblyStep.fill(<liquid:gold> * 1000),
        AssemblyStep.fill(<liquid:gold> * 152)
    ],
    1,
    [<moretcon:itematroniumsponge>],
    [1.0]
);

// 类星体
Recipes.addFilling(
    "mystic_star/spout/quasar",
    <contenttweaker:quasar>,
    <mekanism_extras:alloy_radiance>,
    <liquid:pyrotheum> * 1000
);
