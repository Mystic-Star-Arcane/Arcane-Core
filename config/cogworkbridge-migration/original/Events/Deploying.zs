#loader postinit crafttweaker reloadable

import crafttweaker.block.IBlock;
import crafttweaker.event.PlayerInteractBlockEvent;
import crafttweaker.item.IItemStack;
import crafttweaker.player.IPlayer;
import crafttweaker.world.IBlockPos;
import crafttweaker.world.IWorld;
import mods.jei.JEI;
import mods.randomtweaker.jei.IJeiUtils;

// ===================== 工具函数：提取方块ID =====================
function getBlockId(block as IItemStack) as string {
    return block.asBlock().definition.id;
}

// ===================== 全局配置与JEI界面注册 =====================
function initDeployingJEI() {
    JEI.createJei("Deploying_jei", "对方块使用")
        .setModid("Deploying")
        .setIcon(<botania:specialflower>.withTag({type: "rannuncarpusChibi"}))
        .setBackground(IJeiUtils.createBackground(150, 50))
        .addRecipeCatalyst(<botania:specialflower>.withTag({type: "rannuncarpusChibi"}))
        .addSlot(IJeiUtils.createItemSlot("输入方块", 16, 15, true))
        .addSlot(IJeiUtils.createItemSlot("输入物品", 56, 15, true))
        .addSlot(IJeiUtils.createItemSlot("输出方块", 120, 15, false))
        .addElement(IJeiUtils.createArrowElement(84, 16, 0))
        .addElement(IJeiUtils.createFontInfoElement("使用", 38, 20,  0x52575B))
        .addElement(IJeiUtils.createFontInfoElement("手持物品右击方块以转换", 16, 40, 0x52575B))
    .register();
}
initDeployingJEI();

// ===================== 核心封装函数 =====================
function registerDeployingRecipe(
    handItem as IItemStack,
    srcBlock as IItemStack,
    srcMeta as int,
    dstBlock as IItemStack,
    dstMeta as int,
    consumeItem as bool
) {
    val srcBlockId = getBlockId(srcBlock);
    
    events.onPlayerInteractBlock(function(event as PlayerInteractBlockEvent) {
        if (event.world.remote) return;
        
        val targetBlock = event.block;
        val heldItem = event.item;
        val pos = event.position;
        val world = event.world;
        val player = event.player;
        
        if (handItem.matches(heldItem) 
            && !isNull(targetBlock) 
            && targetBlock.definition.id == srcBlockId 
            && (srcMeta == -1 || targetBlock.meta == srcMeta)) {
            
            event.cancel();
            
            world.destroyBlock(pos, false);
            world.setBlockState(dstBlock.asBlock().definition.getStateFromMeta(dstMeta), pos);
            player.sendStatusMessage(format.red("§2转换成功！"));
            
            if (consumeItem && heldItem.amount > 0) {
                heldItem.mutable().withAmount(heldItem.amount - 1);
            }
        }
    });

    var srcBlockInput = srcBlock.mutable().withDamage(srcMeta);
    if (srcMeta == -1) {
        srcBlockInput = srcBlock.mutable().withDamage(32767);
    }

    val recipeBuilder = JEI.createJeiRecipe("Deploying_jei");
    recipeBuilder.addInput(srcBlockInput);
    recipeBuilder.addInput(handItem);
    recipeBuilder.addOutput(dstBlock.mutable().withDamage(dstMeta));
    
    val symbol = consumeItem ? "-1" : "";
    val color = consumeItem ? 0xFF0000 : 0x00FF00; // 红色表示消耗，绿色表示不消耗
    recipeBuilder.addElement(IJeiUtils.createFontInfoElement(symbol, 61, 5, color));
    
    recipeBuilder.build();
}

// ===================== 配方注册 =====================
/*
格式：registerDeployingRecipe(手持物品, 源方块, 源元数据, 目标方块, 目标元数据, 是否消耗物品);
用法：源元数据填 -1 即可忽略该方块的Meta值
registerDeployingRecipe(, , , , ,);
*/

registerDeployingRecipe(<contenttweaker:meowmur>, <botania:pool>, 0, <botania:pool>, 3, false);

registerDeployingRecipe(<contenttweaker:nilfheimupgradeincremental>, <botania:pool>, 3, <botaniverse:morepool>, 0, true);
registerDeployingRecipe(<contenttweaker:muspelheimupgradeincremental>, <botaniverse:morepool>, 0, <botaniverse:morepool>, 1, true);
registerDeployingRecipe(<contenttweaker:alfheimupgradeincremental>, <botaniverse:morepool>, 1, <botaniverse:morepool>, 2, true);
registerDeployingRecipe(<contenttweaker:asgardupgradeincremental>, <botaniverse:morepool>, 2, <botaniverse:morepool>, 3, true);
registerDeployingRecipe(<contenttweaker:godupgradeincremental>, <botania:pool>, 0, <botaniverse:morepool>, 3, true);
registerDeployingRecipe(<contenttweaker:godupgradeincremental>, <botania:pool>, 3, <botaniverse:morepool>, 3, true);
registerDeployingRecipe(<contenttweaker:godupgradeincremental>, <botaniverse:morepool>, 0, <botaniverse:morepool>, 3, true);
registerDeployingRecipe(<contenttweaker:godupgradeincremental>, <botaniverse:morepool>, 1, <botaniverse:morepool>, 3, true);
registerDeployingRecipe(<contenttweaker:godupgradeincremental>, <botaniverse:morepool>, 2, <botaniverse:morepool>, 3, true);

registerDeployingRecipe(<thaumcraft:filter>, <thaumcraft:condenser_lattice_dirty>, 0, <thaumcraft:condenser_lattice>, 0, true);

registerDeployingRecipe(<modularmachineryaddons:advancedmachineassembler>, <astralsorcery:blockaltar>, 1, <modularmachinery:astralsorceryblockaltar1_controller>, 0,false);
registerDeployingRecipe(<modularmachineryaddons:advancedmachineassembler>, <astralsorcery:blockaltar>, 2, <modularmachinery:astralsorceryblockaltar2_controller>, 0, false);
registerDeployingRecipe(<modularmachineryaddons:advancedmachineassembler>, <astralsorcery:blockaltar>, 3, <modularmachinery:astralsorceryblockaltar3_controller>, 0, false);
registerDeployingRecipe(<modularmachineryaddons:advancedmachineassembler>, <astralsorcery:blockattunementaltar>, 0, <modularmachinery:astralsorceryblockattunementaltar_controller>, 0 ,false);
registerDeployingRecipe(<modularmachineryaddons:advancedmachineassembler>, <astralsorcery:blockstarlightinfuser>, 0, <modularmachinery:astralsorceryblockstarlightinfuser_controller>, 0 ,false);
registerDeployingRecipe(<modularmachineryaddons:advancedmachineassembler>, <astralsorcery:blockritualpedestal>, 0,<modularmachinery:astralsorceryblockritualpedestal_controller>, 0 , false);

registerDeployingRecipe(<minecraft:stick>, <astralsorcery:blockaltar>, 1, <modularmachinery:astralsorceryblockaltar1_controller>, 0,false);
registerDeployingRecipe(<minecraft:stick>, <astralsorcery:blockaltar>, 2, <modularmachinery:astralsorceryblockaltar2_controller>, 0, false);
registerDeployingRecipe(<minecraft:stick>, <astralsorcery:blockaltar>, 3, <modularmachinery:astralsorceryblockaltar3_controller>, 0, false);
registerDeployingRecipe(<minecraft:stick>, <astralsorcery:blockattunementaltar>, 0, <modularmachinery:astralsorceryblockattunementaltar_controller>, 0 ,false);
registerDeployingRecipe(<minecraft:stick>, <astralsorcery:blockstarlightinfuser>, 0, <modularmachinery:astralsorceryblockstarlightinfuser_controller>, 0 ,false);
registerDeployingRecipe(<minecraft:stick>, <astralsorcery:blockritualpedestal>, 0,<modularmachinery:astralsorceryblockritualpedestal_controller>, 0 , false);

registerDeployingRecipe(<astralsorcery:blockcelestialcollectorcrystal>, <modularmachinery:astralsorceryblockritualpedestal_controller>, 0, <modularmachinery:astralsorceryblockritualpedestal_controllerpro_controller>, 0, false);

registerDeployingRecipe(<contenttweaker:godupgradeincremental>, <botania:spreader>, -1, <botaniverse:morespreader>, 3,true);

registerDeployingRecipe(<minecraft:redstone>, <botania:spreader>, 0, <botania:spreader>, 1,true);

registerDeployingRecipe(<astralsorcery:itemwand>, <minecraft:crafting_table>, 0, <astralsorcery:blockaltar>, 0,false);

registerDeployingRecipe(<thermalfoundation:upgrade:256>, <botania:pool>, -1, <botania:pool>, 1, true);
registerDeployingRecipe(<thermalfoundation:upgrade:256>, <botaniverse:morepool>, -1, <botania:pool>, 1, true);
registerDeployingRecipe(<thermalfoundation:upgrade:256>, <appliedenergistics2:dense_energy_cell>, 0, <appliedenergistics2:creative_energy_cell>, 0,true);
registerDeployingRecipe(<thermalfoundation:upgrade:256>, <appliedenergistics2:energy_cell>, 0, <appliedenergistics2:creative_energy_cell>, 0,true);

registerDeployingRecipe(<avaritia:resource:5>, <avaritia:double_compressed_crafting_table>, 0, <avaritia:extreme_crafting_table>, 0, true);

registerDeployingRecipe(<thermalfoundation:material:352>, <immersiveengineering:stone_decoration>, 1, <immersiveengineering:stone_decoration>, 2,true);

registerDeployingRecipe(<botania:spark>, <modularmachinery:blockmanaproviderinput>, 0, <gugu-utils:sparkmanahatch>, 0,true);
registerDeployingRecipe(<botania:spark>, <modularmachinery:blockmanaprovideroutput>, 0, <gugu-utils:sparkmanahatch>, 1,true);

registerDeployingRecipe(<contenttweaker:engineers_screwdriver:*>, <contenttweaker:base_engineering_block>, 0, <immersiveengineering:metal_decoration0>, 5,false);

registerDeployingRecipe(<contenttweaker:metallurgy_pig_golden_elixir>, <environmentaltech:litherite>, 0, <environmentaltech:void_ore_miner_cont_1>, 0,true);

registerDeployingRecipe(<astralsorcery:itemtunedrockcrystal>.withTag({astralsorcery: {crystalProperties: {size: 400, purity: 100, collectiveCapability: 100, fract: 0, sizeOverride: -1}, constellationName: "astralsorcery.constellation.mineralis"}}), <environmentaltech:void_ore_miner_cont_1>, 0, <environmentaltech:void_ore_miner_cont_2>, 0,true);

registerDeployingRecipe(<astralsorcery:itemtunedcelestialcrystal>.withTag({astralsorcery: {crystalProperties: {size: 900, purity: 100, collectiveCapability: 100, fract: 0, sizeOverride: -1}, constellationName: "astralsorcery.constellation.mineralis"}}), <environmentaltech:void_ore_miner_cont_2>,0 ,<environmentaltech:void_ore_miner_cont_3> , 0,true);

registerDeployingRecipe(<mekanism_extras:upgrade_creative>, <environmentaltech:void_ore_miner_cont_5>, 0, <environmentaltech:void_ore_miner_cont_6>, 0,true);

registerDeployingRecipe(<thaumicwonders:panacea>, <thaumcraft:crucible>, 0, <botania:altar>, 0,true);
