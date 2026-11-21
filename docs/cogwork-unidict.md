# Cogwork Bridge 与 UniDict

Arcane Core 在同时安装 `cogworkbridge` 和 `unidict` 时启用此联动。
两者均为可选模组；通过 MixinBooter 延迟加载 Cogwork 专用的配方产物注入。
UniDict 在 init 阶段收集并统一资源，联动在下一全局阶段 postInit 接入。
加载顺序使用 `before:unidict`，与 UniDict 的 `after:*` 相容。

Cogwork Bridge 已注册下列标准矿辞：

| 材料 | 矿辞 |
| --- | --- |
| 黄铜锭、锌锭 | `ingotBrass`、`ingotZinc` |
| 黄铜粒、锌粒、铜粒 | `nuggetBrass`、`nuggetZinc`、`nuggetCopper` |
| 金板、铁板、铜板、黄铜板 | `plateGold`、`plateIron`、`plateCopper`、`plateBrass` |
| 坚固板、黑曜石粉 | `plateObsidian`、`dustObsidian` |
| 黄铜块、锌块 | `blockBrass`、`blockZinc` |
| 锌矿石、深层锌矿石 | `oreZinc` |

联动通过 `UniDict.getResourceHandler().getMainItemStack(...)` 获取 UniDict 实际用于
机器整合的统一结果。因此材料是否参与统一、主物品归属和黑名单都遵循当前 UniDict
配置。没有统一替代品的材料保持原样，粉碎矿继续使用其现有矿辞定义。

加工产物及相应 JEI 展示接入统一，覆盖通用加工配方、动力搅拌/压缩、动力合成、
流水线装配，以及内置搅拌、压板和机械手配方。工作台与熔炉仍由 UniDict 的原生整合处理。
材料数量、产出概率、输入材料、流体数量和加热要求均保持配方原有设置。

统一后的堆叠使用主物品元数据并保留原数量和自定义 NBT，不修改配方模板。
带 `CogworkBridgeAssembly`、`AssemblyStep` 或 `ObsidianSheetPresses` 的物品保留加工进度。
主物品查找按来源物品及元数据缓存，在加载完成时刷新缓存。

验证：`testCogworkUniDict` 检查可选依赖、数量、元数据、NBT、副产物列表、
中间产物隔离和缓存刷新，已加入 `check`，随 `gradlew.bat build --offline` 执行。
专项检查使用独立的 UniDict API 测试夹具，夹具不会打入发布 JAR。
已核对本机安装版本的 UniDict API 和 Cogwork 方法签名；本轮没有启动游戏。
