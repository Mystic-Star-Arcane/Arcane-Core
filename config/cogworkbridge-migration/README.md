# Deploying 配方迁移

将 `scripts/Events/Deploying.zs` 的 41 条方块应用配方迁移到
`scripts/Cogworkbridge/Deploying.zs`，使用 Cogwork Bridge 的
`mods.cogworkbridge.Recipes.addApplication("item_application", ...)`。

部署实例：`D:\new\.minecraft\versions\Mystic Star_Arcane`。

- `original/Events/Deploying.zs` 保存旧脚本的完整内容，供回退使用。
- `scripts/Cogworkbridge/Deploying.zs` 是部署到实例的新脚本。
- 实例中的旧 `Events/Deploying.zs` 已删除，避免事件和配方重复执行。
- 新配方 ID 前缀为 `cogworkbridge:mystic_star/deploying/`。
- 25 条消耗材料的配方使用 `keepHeld = false`，每次消耗 1 个；
  16 条不消耗材料的配方使用 `keepHeld = true`，保留手持物。
- 保留源/目标方块元数据、3 处源方块元数据通配、
  螺丝刀耐久通配，以及 2 份调谐水晶的 NBT 匹配条件。
- 使用普通 `crafttweaker` 加载器，配方展示交由 Cogwork Bridge 的 JEI 联动。
- 修改后重启游戏；该接口不提供 `/ct reload` 的配方回滚或 JEI 动态重建。
- 创造模式下材料消耗遵循 Cogwork Bridge 的原生规则（不消耗）。

API 依据：`D:\codex\2026-10-21\q-wai\Create-Retro\docs\crafttweaker.md`
及 `CTRecipes.addApplication` 实现；已核对实例中安装的 JAR 提供该方法。
