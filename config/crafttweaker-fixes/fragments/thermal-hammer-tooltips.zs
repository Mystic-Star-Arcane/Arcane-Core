import crafttweaker.item.IItemStack;

val thermalHammerCompressionTooltipHammers as IItemStack[] = [
    <thermalfoundation:tool.hammer_copper:*>,
    <thermalfoundation:tool.hammer_tin:*>,
    <thermalfoundation:tool.hammer_silver:*>,
    <thermalfoundation:tool.hammer_lead:*>,
    <thermalfoundation:tool.hammer_aluminum:*>,
    <thermalfoundation:tool.hammer_nickel:*>,
    <thermalfoundation:tool.hammer_platinum:*>,
    <thermalfoundation:tool.hammer_steel:*>,
    <thermalfoundation:tool.hammer_electrum:*>,
    <thermalfoundation:tool.hammer_invar:*>,
    <thermalfoundation:tool.hammer_bronze:*>,
    <thermalfoundation:tool.hammer_constantan:*>,
    <thermalfoundation:tool.hammer_iron:*>,
    <thermalfoundation:tool.hammer_diamond:*>,
    <thermalfoundation:tool.hammer_gold:*>
];

for hammer in thermalHammerCompressionTooltipHammers {
    hammer.addTooltip("手持锤子右键打开锤子压缩 GUI");
    hammer.addTooltip("手持锤子时自动压缩");
}
