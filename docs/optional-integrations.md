# 可选模组联动

Arcane Core 仅强制依赖 MixinBooter。其余模组在 `@Mod` 和 `mcmod.info` 中声明为可选加载顺序关系，外部 API 通过 `compileOnly` 参与编译。

## 启用规则

- `OptionalMod` 维护模组 ID 和对应的类资源标记；早期检查仅查询资源，不加载外部模组类或访问 Forge 模组列表。
- `IntegrationRequirements` 集中维护全部 109 个 Mixin 的依赖条件。跨模组功能必须满足所有参与模组的条件。
- Mixin 配置使用 `integrationMixins` 和 `integrationClient` 保存候选项，插件在创建 Mixin 信息之前筛选；客户端项目只在客户端启用。
- Botania 蘑菇的两个补丁通过 `ILateMixinLoader` 加载 `mixins.arcane_core.botania.json`，由 Forge 发现后的 `botania` 状态决定是否入队。它们不在早期资源筛选中，避免普通模组 JAR 尚未加入类路径时被跳过。
- 神秘时代的负层元素结晶补丁使用独立的后期配置 `mixins.arcane_core.thaumcraft.json`，仅在加载 `thaumcraft` 时入队；它与 Botania 的后期配置独立判断，可以同时启用。
- Forge 完成模组发现后，`ModCompat` 同时检查实际加载状态和类资源，再注册事件订阅者、调用生命周期入口。
- 神秘时代工具、Thermal 升级和终极经验转换器分别随对应模组注册。烟煤仍作为 Arcane Core 的独立物品注册。
- Botania、Botaniverse 的客户端渲染和神秘联动的 JEI 实现分开加载，避免缺少其中一个模组时解析其 API。
- 高度扩展保持 CaveBiomesAPI 优先、FFD 备用的既有规则；同时安装时不重复启用高度适配。

## 盔甲材料加载顺序

2026-11-20 20:37 的崩溃发生在 Moar TCon 预初始化：它为盔甲注册 `core` 属性时，Construct's Armory 尚未注册默认材料属性。Moar TCon 自身未声明这条联动顺序，之前新增的 `after:moretcon` 暴露了该问题。

Arcane Core 现声明 `after:conarm;before:moretcon`，使顺序固定为 Construct's Armory → Arcane Core → Moar TCon。两项均为可选顺序关系，移除任一模组不会新增强制依赖。

## 验证

本轮执行 `.\gradlew.bat build --offline` 成功，构建用时 9 秒。

以下检查均通过：

- `src/testFixtures/optional-integrations/run-smoke.ps1`：依赖声明、109 个 Mixin 的规则覆盖、客户端与服务端筛选，以及缺失模组组合下的隔离类加载。
- 后期配置检查重现早期 Botania / Thaumcraft 资源不可见、随后 Forge 发现模组的时序，验证两个生成补丁独立启用和共存，且不初始化缺失模组的类。
- `ModLoadOrderSmoke`：读取整合包中 282 个模组的声明，使用 Forge 排序器及隔离的模组列表检查加载顺序；打乱发现顺序，并检查移除盔甲模组、Moar TCon 或两者时均无依赖循环。该检查不加载外部模组类，也不执行游戏生命周期。
- `src/testFixtures/startup/run-smoke.ps1`：已有启动优化检查。
- `src/testFixtures/height/run-smoke.ps1`：已有高度后端检查。
- 发布 JAR 的元数据、条件 Mixin 列表和打包内容检查。

隔离加载使用测试替身，不等同于完整 Minecraft 启动测试。本轮未启动游戏。

产物：`build/libs/arcane_core-1.0.0.jar`。

按用户要求仅保留构建产物，未替换整合包内的 JAR。
