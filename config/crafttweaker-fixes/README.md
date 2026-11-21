# CraftTweaker 脚本修复

部署实例：`D:\new\.minecraft\versions\Mystic Star_Arcane`。

2026-11-21：`scripts/ModularMachineryCommunityEdition/bus/ModularMachineryAddons.zs`
第 10 行灵气输入仓合成配方的两个 `<ore:ingotBrass>` 之间缺少逗号，
导致 CraftTweaker 报 `-- ] or , expected`。已补上逗号，配方材料和产物不变。

`original/` 保存修改前的脚本，`scripts/` 保存修复后的部署副本。
脚本修复需由 CraftTweaker 重新加载后生效；本次未启动或操作游戏。
