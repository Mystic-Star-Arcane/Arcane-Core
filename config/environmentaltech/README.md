# 虚空资源采掘机石材配置

部署位置：`D:\new\.minecraft\versions\Mystic Star_Arcane\config\environmentaltech\recipes\void_miner\resource\tier_1.json` 至 `tier_6.json`。

六个等级均使用石头当前的权重 `32`：

| 产物 | 透镜颜色 target | 权重 |
| --- | --- | --- |
| `cogworkbridge:ochrum` | `yellow` | 32 |
| `farmers_future_delight:deepslate` | `black` | 32 |
| `cogworkbridge:crimsite` | `red` | 32 |
| `cogworkbridge:veridium` | `green` | 32 |
| `cogworkbridge:limestone` | `white` | 32 |
| `cogworkbridge:cut_dripstone` | `brown` | 32 |
| `cogworkbridge:cut_asurine` | `blue` | 32 |
| `farmers_future_delight:calcite` | `white` | 32 |
| `minecraft:stone:3` | `white` | 32 |
| `minecraft:stone:5` | `silver`（淡灰色） | 32 |
| `minecraft:stone:1` | `pink` | 32 |
| `farmers_future_delight:basalt` | `gray` | 32 |
| `farmers_future_delight:tuff` | `silver`（淡灰色） | 32 |

闪长岩、安山岩从 `remove` 列表中移出，并通过 `add` 设置颜色和权重。
花岗岩默认配方的权重由 `add` 覆盖为 32，其余现有配置保留。

这些文件已直接部署到整合包，重启游戏后由模组读取。
`tier_*.effective.json` 是模组每次启动生成的生效清单，不作为配置编辑。
