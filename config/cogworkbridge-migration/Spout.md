# 流体转置机配方适配注液器

源文件：`D:\new\.minecraft\versions\Mystic Star_Arcane\scripts\ThermalExpansion\TE-Fluid_Transposer.zs`。

目标文件：`D:\new\.minecraft\versions\Mystic Star_Arcane\scripts\Cogworkbridge\Spout.zs`。

原热力转置机脚本保留；新增 24 条 Cogwork Bridge 配方：

- 13 条液量不超过 1000 mB，使用 `Recipes.addFilling`。
- 11 条液量超过 1000 mB，使用 `Assembly.add` 和 `AssemblyStep.fill`，
  按 1000 mB 上限分成 2–6 步注液。循环次数为 1，最终产物权重为 1.0。
- 每条配方只消耗 1 个原始输入物品。流程未完成时，输入物品带原生流水线进度 NBT；
  完成所有步骤后变成 1 个成品。每步只消耗对应的液量，累计总量等于原配方。
- 物品元数据、流体名称及总液量沿用原脚本。原脚本的 Solarsteel 成品配方使用
  `moretcon:itemvalasiumsponge:3` 作为输入，本次也按原样保留。
- 例如 5184 mB 拆为 1000 + 1000 + 1000 + 1000 + 1000 + 184 mB，
  不削减液量，不注册超过注液器容量的单次配方。
- 注液器 API 不使用 RF 耗能参数；原转置机的 RF 参数仍保留在原脚本中。
- 普通注液配方显示于注液 JEI 分类，多步配方显示于流水线装配 JEI 分类。
- 修改后重启游戏加载；该接口不提供 `/ct reload` 的动态重建。

`original/ThermalExpansion/TE-Fluid_Transposer.zs` 是原脚本的快照，
`scripts/Cogworkbridge/Spout.zs` 是目标脚本的版本化副本。
