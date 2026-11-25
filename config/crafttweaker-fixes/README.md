# CraftTweaker 脚本修复

部署实例：`D:\new\.minecraft\versions\Mystic Star_Arcane`。

2026-11-21：`scripts/ModularMachineryCommunityEdition/bus/ModularMachineryAddons.zs`
第 10 行灵气输入仓合成配方的两个 `<ore:ingotBrass>` 之间缺少逗号，
导致 CraftTweaker 报 `-- ] or , expected`。已补上逗号，配方材料和产物不变。

`original/` 保存修改前的脚本，`scripts/` 保存修复后的部署副本。
脚本修复需由 CraftTweaker 重新加载后生效；本次未启动或操作游戏。

2026-11-25：`scripts/Misc/Auto/rawOre.zs` 的九粒合锭仅在缺少对应配方时添加。
查询同材料锭矿辞的全部现有配方，确认产量为一个锭、九个输入均匹配所用矿粒；
有序配方还必须为 3×3。已有热力锭配方会直接保留，不再因为
`ingot.firstItem` 恰好是 IC2 锭而添加第二个配方。缺少时仍补充原来的九粒合锭。
拆锭、粗矿处理和 `crushed_raw_postinit` 的配方逻辑保持不变。
本目录保存已部署脚本的 Git 副本，无需在整合包中重复加载。
