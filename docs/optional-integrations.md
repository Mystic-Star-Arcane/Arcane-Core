# 可选模组联动

Arcane Core 仅强制依赖 MixinBooter。其余模组在 `@Mod` 和 `mcmod.info` 中声明为可选加载顺序关系，外部 API 通过 `compileOnly` 参与编译。

## 启用规则

- `OptionalMod` 维护模组 ID 和对应的类资源标记；早期检查仅查询资源，不加载外部模组类或访问 Forge 模组列表。
- `IntegrationRequirements` 集中维护全部 106 个 Mixin 的依赖条件。跨模组功能必须满足所有参与模组的条件。
- Mixin 配置使用 `integrationMixins` 和 `integrationClient` 保存候选项，插件在创建 Mixin 信息之前筛选；客户端项目只在客户端启用。
- Forge 完成模组发现后，`ModCompat` 同时检查实际加载状态和类资源，再注册事件订阅者、调用生命周期入口。
- 神秘时代工具、Thermal 升级和终极经验转换器分别随对应模组注册。烟煤仍作为 Arcane Core 的独立物品注册。
- Botania、Botaniverse 的客户端渲染和神秘联动的 JEI 实现分开加载，避免缺少其中一个模组时解析其 API。
- 高度扩展保持 CaveBiomesAPI 优先、FFD 备用的既有规则；同时安装时不重复启用高度适配。

## 验证

本轮执行 `.\gradlew.bat build --offline` 成功，构建用时 10 秒。

以下检查均通过：

- `src/testFixtures/optional-integrations/run-smoke.ps1`：依赖声明、106 个 Mixin 的规则覆盖、客户端与服务端筛选，以及缺失模组组合下的隔离类加载。
- `src/testFixtures/startup/run-smoke.ps1`：已有启动优化检查。
- `src/testFixtures/height/run-smoke.ps1`：已有高度后端检查。
- 发布 JAR 的元数据、条件 Mixin 列表和打包内容检查。

隔离加载使用测试替身，不等同于完整 Minecraft 启动测试。本轮未启动游戏。

产物：`build/libs/arcane_core-1.0.0.jar`。

按用户要求仅保留构建产物，未替换整合包内的 JAR。
