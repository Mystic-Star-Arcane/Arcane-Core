# 神秘时代元素结晶负层生成

神秘时代 BETA26 的 `ThaumcraftWorldGenerator.generateOres` 使用 `random.nextInt(...)` 选择元素结晶的 Y 坐标，下限固定为 0。`BlockCrystal` 的附着与存活规则没有同样的负高度限制：它接受邻接的、有实体面的 `Material.ROCK`，FFD 深板岩和凝灰岩均符合。

新增 `ThaumcraftNegativeCrystalsMixin`，在原生成器的结晶分支内增加负层生成。注入点为读取 `generateCrystals` 之后的第一个 `Math.round(float)` 调用，也就是结晶数量上限的计算位置。它位于原来的维度、群系黑名单与结晶生成 / 重新生成开关之后；已安装 ThaumcraftFix 的 `shouldGenerateCrystals` 过滤同样在此位置之前。因此禁用原结晶生成或不允许该区块生成时，也不会额外生成负层结晶。

生成行为：

- 正层原有代码与随机数序列保留。负层使用世界种子和区块坐标派生的独立随机数，不改变原有矿石、结晶的位置。
- 复用神秘时代原生规则：默认每区块 8 次结晶簇尝试，每次检查中心周围 3×3×3 的位置，结晶大小为 1～3。密度和数量上限沿用 `oreDensity`；元素选择保留随机及群系要素偏好。
- 中心高度从世界最低高度加 1 到 Y=-2，结晶簇覆盖世界最低高度至 Y=-1，不写入 Y≥0 的方块。FFD 为 -64～-1，CaveBiomesAPI 按其实际最低高度生成。
- 仅放置于非液体的空气或可替换方块，必须邻接有实体面的岩石。不会把完整深板岩、凝灰岩或其他岩石替换成结晶。
- FFD 的旧高度生成环境会屏蔽负层，新增生成期间临时进入 `ExtendedWorldgenScope`，成功、提前退出和异常时都恢复原高度模式。每区块有固定尝试次数，不增加逐帧、逐 tick 或旧区块扫描。
- `mixins.arcane_core.thaumcraft.json` 使用 MixinBooter 后期加载，只有 Forge 发现 `thaumcraft` 后才入队，不新增强制依赖。不改动生成器的原有矿石或世界高度实现。

验证：`.\gradlew.bat build --offline` 成功，用时 9 秒，构建由 180 秒超时重启脚本管理。`src/testFixtures/thaumcraft-crystals/run-smoke.ps1` 检查已安装神秘时代的注入位置处于生成及重新生成条件之后，并执行编译后的负层生成代码。内存世界替身覆盖六种原生元素、深板岩和凝灰岩附着、负层边界、液体 / 实体地形 / 无支撑位置排除、客户端跳过、零密度、固定种子，以及 FFD 成功与失败时的高度模式恢复；同时检查原版、FFD、CaveBiomesAPI 和两者共存。可选联动与既有 Botania 蘑菇检查通过。

这些检查没有启动 Minecraft，也不等同于在完整整合包中实际应用 Mixin 的游戏测试。自然生成需要在新生成区块验证；旧区块沿用神秘时代本身的重新生成设置。本轮仅保留构建产物，未替换游戏 JAR。
