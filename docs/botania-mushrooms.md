# 植物魔法蘑菇负高度生成

植物魔法原来的蘑菇装饰固定在 Y=4～29 选点，`BlockModMushroom.canBlockStay` 又将存活范围限制为 Y=0～255。

## 补丁加载阶段

2026-11-20 21:35～21:42 的测试中，游戏中的 JAR 与 `cd72d1a` 构建产物 SHA-256 一致，但 `logs/cleanmix.log` 和 `logs/debug.log` 均没有应用 `BotaniaMushroomWorldgenMixin` 或 `BotaniaMushroomHeightMixin` 的记录。早期清单配置在普通 Botania JAR 加入类路径之前检查类资源，把这两个补丁过滤掉了；此前改变高度或地表事件许可没有实际运行。

`ArcaneCore` 现在实现 MixinBooter 的 `ILateMixinLoader`，在 Forge 发现模组之后按实际 `botania` 加载状态加入 `mixins.arcane_core.botania.json`。这两个补丁从早期候选列表移出，避免在类资源尚不可见时被永久排除，也避免重复应用。未安装 Botania 时整个配置不入队；未新增强制依赖。它们仍使用严格注入计数，不能匹配目标时会报告错误。

## 生成行为

- 原有正高度生成保留 Y=4～29；新增负层选点范围为世界最低高度加 4 至 Y=-1。FFD 的最低高度为 -64 时，负层选点范围为 Y=-60～-1。
- 存活判断使用现有 `WorldHeightCompat` 读取世界边界，保持原来的支撑方块规则。
- FFD 会在旧高度模式下运行原版群系装饰。仅新增负层生成临时进入 FFD 扩展高度模式，正常结束或抛出异常后均恢复调用方模式；原有地表装饰沿用调用方模式。
- 植物魔法原本将蘑菇与地表 `FLOWERS` 事件许可绑定。FFD 的 `suppressLegacyMountainSurfaceDecoration` 会拒绝山地的地表花朵事件，连带跳过地下蘑菇。新增负层生成独立于这项地表许可，不改变事件结果或放行地表花朵。
- 正高度生成保持原样，负层单独使用 `mushroomQuantity` 作为尝试次数，默认每区块 40 次，保留颜色及支撑方块规则。数量设为 0 时禁用；非花朵事件和客户端均跳过。不扫描区块或补种旧区块。
- 两个 Mixin 仅在加载植物魔法时启用；兼容 CaveBiomesAPI、FFD 和无高度扩展的环境，不新增强制依赖。

深板岩和凝灰岩本身没有拒绝蘑菇的特殊实现。它们分别继承 `BlockRotatedPillar`、`Block`；植物魔法蘑菇继承的 `BlockMushroom.canSustainBush` 接受完整方块，Forge 的 `Block.canSustainPlant` 会优先使用该规则，因此不需要额外的石头白名单。

验证：离线构建 9 秒通过。`src/testFixtures/optional-integrations/run-smoke.ps1` 新增重现实际加载顺序的检查：先让早期类路径缺少 Botania，再模拟 Forge 发现 Botania，确认后期配置仍可入队；同时检查入口可被识别为 `ILateMixinLoader`、两个补丁均位于后期配置、没有 Botania 时禁用且不加载其类。108 项依赖规则、缺少联动模组时的隔离加载和整合包模组排序检查均通过。

`src/testFixtures/botania-mushrooms/run-smoke.ps1` 检查已安装 Botania 的注入位置，并执行编译后的生成和高度处理方法。测试替身覆盖花朵事件被拒绝时在两种完整石头地面上的负层放置、禁用配置、非花朵事件、客户端跳过，以及 FFD 成功和异常路径的模式恢复；同时覆盖原版、FFD、CaveBiomesAPI 和两者同时安装。这些替身检查不代表在完整游戏环境中实际应用了 Mixin 或生成了蘑菇。未启动 Minecraft，游戏内效果待测试。

自然生成仅影响尚未生成的新区块；现有区块不会自动补种。按用户此前要求，本轮仅保留构建产物，不替换游戏中的 JAR。
