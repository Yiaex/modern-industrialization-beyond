---
navigation:
  title: "聚变能源与大型聚变堆"
  icon: "modern_industrialization:fusion_reactor"
  position: 302
  parent: modern_industrialization:endgame.md
item_ids:
  - modern_industrialization:fusion_reactor
  - modern_industrialization:plasma_turbine
  - modern_industrialization_beyond:large_fusion_reactor
---

# 聚变能源与大型聚变堆

## 流程变更说明（防跳阶重绑）
在 **现代工业化：超越** 中，聚变技术被正式归入 **LuV → ZPM（聚变工业时代）** 核心里程碑：
- **聚变室（Fusion Chamber）** 需要 **LuV 纳米工业机器框架**、**纳米超导线材** 与 **超合金高温线圈（5400 K）**；
- **原版聚变反应堆** 需要 **ZPM 聚变工业机器框架** 与 **聚变控制核心**（组装机合成需满足 `ZPM` 阶段条件）。

<Recipe id="modern_industrialization:electric_age/machine/fusion_reactor_asbl" />

## ZPM 大型聚变反应堆（MIB 新增）
在 LuV 纳米材料制造中心解锁后，你可以建造 **ZPM 大型聚变反应堆**，安装 **极低温通量冷却模块（等级 2）**，将氘（Deuterium）与氚（Tritium）高效聚变为 **高能等离子体（High-Energy Plasma）**，这是制造抗中子合金与量子计算核心的关键原料。

<GameScene zoom="1.8" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:large_fusion_reactor" />
</GameScene>

<Recipe id="modern_industrialization_beyond:nano_manufacturing/large_fusion_reactor" />

## 等离子涡轮机
<GameScene zoom="2" interactive={true} fullWidth={true}>
    <MultiblockShape controller="plasma_turbine" />
</GameScene>

等离子涡轮机依然可将氦等离子体高效转换为 EU（100 kEU/mB）。

## 从普通水自动制取聚变燃料

1. 在电动水泵同一高度放满周围八格水源，用锡线和低压蒸汽涡轮供电。实际接管时，给水泵一端设为提取、给进料仓一端设为输入。
2. 把水送进大型工业离心机，锁定原版**重水分离**配方：1,000 mB 普通水产出 20 mB 重水。先存够一批所需的水再开机，否则宽并行核心也可能只启动小批次。同一配方不会因安装多核处理器而分给多个线程。
3. 重水接到带电极模块的大型工业电解机，锁定 MIB **工业氘富集**，每 1,000 mB 重水产 1,000 mB 氘。原版重水电解产率不同，还需要给副产氧留出口。
4. 将富集的氘送入下文的配平离心机。原版聚变堆接收配对的氘和氚，产出的氦等离子体可供原版涡轮使用。MIB 高能等离子体用于材料加工。

启动前留出缓冲。单台电动水泵供给三批聚变所需的制氘用水，光抽水就需要至少 29 个泵送周期；涡轮铭牌功率不能当成这条生产链的持续输出。

## 自动配平燃料并为 QT 电解机供电

把富集出的氘全部送进另一台大型工业离心机。在物品输入仓放一根 MI 普通流体管，将控制器锁定到下方配方。这根流体管可重复使用。每批输入 3,000 mB 氘，其中 1,000 mB 原样留给聚变堆，另外 2,000 mB 转为 1,000 mB 氚。每批在 256 EU/t 下消耗 92,160 EU。

<Recipe id="modern_industrialization_beyond:centrifuge/paired_fusion_fuel" />

安装两个流体输出仓，分别锁定氘和氚。从两个仓各拉一条独立的抽取管，分别接入聚变堆的两个输入仓。两条管道可以一直保持连接。氘输出管要与离心机进料管隔开，以免预留的氘被送回上游。聚变堆的副产氢单独收集，MI 氦等离子体送入等离子涡轮。

用超导线缆将涡轮接到 QT 能源输入仓。大型工业电解机锁定批量 UU 配方，放入可重复使用的奇点。一批聚变供电 1 亿 EU，一批电解需要 104,857,600 EU。用预备的蒸汽和柴油启动，连续三批聚变可供电 3 亿 EU，产出 2,000 mB 普通 UU，剩余 90,284,800 EU 计入下一批加工进度。

## 用同一张聚变电网带动时空合成

一台电泵为整条产线供水，一台等离子涡轮向同一张电网上的三台机器供电。实测从冷启动运行了 406,672 刻。工厂处理了 64,800,000 mB 普通水，烧掉 432,000 mB 氦等离子体。累计毛发电 432 亿 EU，从冷启动算起平均约 106,230 EU/t。水泵用汽 413,317 mB，四台上游柴油机合计用油 11,002,523 mB。

电解机做出 4 桶普通 UU。量子制造中心用这些 UU 和两枚预备的量子计算核心制出 8 个致密 UU 晶体与 2 桶致密 UU。时空制造中心接收其中 4 个晶体、致密 UU 和 8 块预备的抗中子合金板，首批产出 2 块时空合金板、500 mB 液态反物质及 500 mB 时空通量。其余电量进入加工进度和储能。共用电网时，给副产氢和停机设备的余电预留容量。
