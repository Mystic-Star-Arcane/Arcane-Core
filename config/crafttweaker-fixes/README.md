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

2026-11-25 后续修正：新增检查中的 `input == null` 不适用于
`IIngredient`，导致两个 loader 均报 `operator not supported` 和
`VerifyError: Bad type on operand stack`。已改用 CrT 内置的
`isNull(input)`。九粒合锭仍保持已有则跳过、缺少才添加。

`src/testFixtures/crafttweaker/run-smoke.ps1` 使用整合包已安装的
CraftTweaker 4.1.20.718 编译器和真实 API，从部署脚本提取检查函数，
先重现旧版本的编译错误，再编译并执行修复后的函数。覆盖已有有序/无序
配方、缺少配方、错误产量、不同输入、空输入、非 3×3 网格以及候选配方
顺序；测试仅模拟物品和配方数据，不启动 Minecraft。

2026-11-25：新增 `scripts/Misc/Auto/ffd_campfire_bituminous.zs`。FFD
原配方中心可用煤炭或木炭；此脚本保留原配方并添加相同 3×3 布局、
以 `<arcane_core:bituminous_coal>` 为中心的新配方。
