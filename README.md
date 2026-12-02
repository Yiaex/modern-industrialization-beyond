# Modern Industrialization: Beyond

[English](README.en.md) · [下载模组](https://github.com/Yiaex/modern-industrialization-beyond/releases)

**Modern Industrialization: Beyond（MIB）** 是 Minecraft 1.21.1 上的 Modern Industrialization（MI）附属模组。用煤和水烧起第一座青铜锅炉，让蒸汽涡轮带动锡缆尽头的研磨机。到了量子时代，水依然是工厂的原料，只是这一次，你要从中提取聚变燃料，为生产 UU 物质的大型电解机供电。

**0.4.5-alpha 加快了 ME 工业样板仓的大额订单。** 保留原有的 1 倍加工样板即可。一次下单多份时，合成 CPU 可以把这笔订单里已备好的材料成批送入样板仓。用 Just Dire Things 时间手杖右键大型机器控制器，也能加速已入队的加工。[样板仓与库存维持](src/main/resources/assets/modern_industrialization/mi_guidebook/_zh_cn/midgame/permanent_memory_and_ae2.md)

九个电压阶段各有一款汇流输入仓和一款定向耦合仓。汇流仓能接入多张独立电网，耦合仓能跨越最远 16 格的直线空隙取电。默认 ST 耦合仓可接收 **134,217,728,000,000 EU/t**。[各档额定输入、配方与接法](src/main/resources/assets/modern_industrialization/mi_guidebook/_zh_cn/beyond/energy_engineering.md)

## 从蒸汽到时空

蒸汽之后是九个电压等级：**LV → MV → HV → EV → IV → LuV → ZPM → QT → ST**。游戏内的 MI 指南提供中英文工艺说明、配方和多方块结构图。

| 工业阶段 | 可以搭建的产线 |
| --- | --- |
| 蒸汽至 HV | 用焦炉和蒸汽高炉取得首批钢，搭建低压电力高炉冶炼铝、生产硅粉，再用离心机和化工设备加工不锈钢与润滑剂所需的原料。 |
| EV 至 LuV | 用蒸馏塔和脱硫设备制柴油，把副产硫酸送回铂浸出线。在洁净环境中把高纯硅制成晶圆、光刻出芯片，再生产纳米超导线和多核处理器。 |
| ZPM 至 ST | 用托卡马克和等离子加工中心制造抗中子合金与聚变控制核心。进入 QT 后可生产普通 UU、浓缩为致密 UU，再用时空合成设备制造时空合金。 |

**0.4.3-alpha 的大型机器超频**让满组量子升级在 ST 也能提高产量。单条基础并行能在 1 tick 完成一份配方后，超过外壳单条功率上限的升级加成可继续加工同一配方。量子升级在 QT 解锁，每枚 **+2,048,000,000 EU/t**，每槽最多 **64 枚**。每多做一份，都要有对应的原料、输出空间和电量。[超频阶梯、安装方法与 ST 实例](src/main/resources/assets/modern_industrialization/mi_guidebook/_zh_cn/beyond/overclock_upgrades.md)

**0.4.0-alpha 的聚变产线**可以持续从普通水制取燃料。大型离心机配一根可重复使用的流体管和两个锁定的输出仓，每批将 3,000 mB 氘配成供聚变堆使用的 1,000 mB 氘和 1,000 mB 氚。涡轮经超导线缆为 QT 电解机和量子制造中心供电，再经变压器驱动 ST 合成。在外供蒸汽和柴油的一次连续运行中，432 批聚变累计发电 **432 亿 EU**，工厂依次制出普通 UU、致密 UU 和首批 **2 块时空合金板**。

## 建造与自动化

- **大型机器**可以同时运行多个配方，各线程独立加工。并行核心提高单个线程的吞吐量，永久工艺记忆可迁移到其他控制器。
- **工业工程终端**提供结构蓝图、用料清单、全息投影和分批施工。安装 JEI 后，还能分层查看多方块、定位指定方块，并高亮输入输出舱室。
- **AE2 集成**可通过 ME 工业样板仓下单、自动补货。若要按整座结构发配建材，可在客户端和服务端加装 Multiblock Viewer 0.2.9，将结构清单编码成加工样板，由 ME 网络送到接收容器。[Multiblock Viewer 下载](https://github.com/Yiaex/multiblock-viewer/releases/tag/v0.2.9)

## 安装与升级

1. 准备 Minecraft **1.21.1**、Java **21** 和 NeoForge。0.4.5-alpha 建议使用 NeoForge **21.1.267** 和 Modern Industrialization **2.5.13 或 2.5.14**。MI 2.5.0 通过了能源仓和超频专项测试，部分蒸汽和聚变产线未通过整线验证。
2. 安装 Modern Industrialization、GrandPower 和 GuideME，将 **MIB 安装 JAR** 放入 `mods` 目录。联机时客户端与服务端使用同一版 MIB。JEI 和 AE2 按需安装。
3. 从 **0.2.12-alpha 或更早版本**升级时，先备份存档，并在旧版完成 AE2 工业样板仓中的待处理订单。[AE2 订单迁移说明](docs/overhaul_0_2/AE2_ORDER_OWNERSHIP.md)

<details>
<summary>使用 JEI 和 AE2 按结构发配建材</summary>

MIB 自带 JEI 结构预览。点击模型可检查格位，点击材料名称可定位方块。使用材料发配功能时，搭配 Multiblock Viewer 0.2.9 和 AE2 19.2.19 或更高的 19.x 版本。从 ME 样板编码终端打开结构页，选定变体与档位，点 JEI 的 **＋** 填入加工样板，再在终端编码。把样板放入供应器，将容器接到输出面后即可下单。

从 Viewer 0.2.8 或更早版本升级时，先在旧版取出发配器暂存的材料，完成或取消订单并备份存档，再将接收容器移到供应器输出面。

</details>

使用 JDK 21 构建源码：运行 `./gradlew build`（Windows 下为 `.\gradlew.bat build`），成品位于 `build/libs/`。[MIT 许可](LICENSE) · [Modern Industrialization 许可与署名](src/main/resources/META-INF/LICENSE-Modern-Industrialization.txt)
