# 黄铜板纹理覆盖

实例文件：`D:\new\.minecraft\versions\Mystic Star_Arcane\resources\thaumcraft\blockstates\plate.json`。

Thaumcraft 为物品 `thaumcraft:plate:0` 注册的模型是 `thaumcraft:plate#brass`。
保留原始模型定义，仅将 brass 的 `layer0` 改为 `create:item/brass_sheet`。
这是 Cogwork Bridge 的黄铜板实际使用的纹理地址，无需复制 PNG。

## 旧纹理仍然显示的原因

2026-11-21 的日志显示 StellarCore 读取了
`config/stellarcore_blockstate_cache_a025001a97406274.dat`。
解压检查确认其中 `thaumcraft:blockstates/plate.json` 只有原版定义，
仍引用 `thaumcraft:items/plate_brass`。

该版本 StellarCore 的 `EnvironmentFingerprint.collectTrackedFiles` 只检查
资源包根目录中的 `assets/<namespace>/...`，未检测
Resource Loader 使用的 `<namespace>/...` 布局，导致模型文件修改后仍命中旧缓存。

本次将这份旧的 blockstate 缓存移至实例的 `resource-cache-backups` 目录保存，
让下次资源重载重新读取定义；保留 vanilla model 缓存及现有优化配置。
游戏运行中需执行一次 F3+T，或重启游戏，才能替换内存中已经烘焙的模型。
