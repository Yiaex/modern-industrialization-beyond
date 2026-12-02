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
4. 把氘分给原版聚变堆和另一台离心机。离心机锁定**工业氚分离**（1,000 mB 氘产 500 mB 氚）。聚变堆分别接入氘、氚，并把氢排进独立出口。将**原版氦等离子体**送入涡轮；MIB 大型聚变堆产出的**高能等离子体**是加工材料，不是这台涡轮的燃料。

启动前留出缓冲。单台电动水泵供给三批聚变所需的制氘用水，光抽水就需要至少 29 个泵送周期；涡轮铭牌功率不能当成这条生产链的持续输出。


## 为 QT 批量电解机供电

起步做三批聚变时，先将 3,000 mB 氘直接送进反应堆，再将随后 6,000 mB 全部送进制氚离心机。可以用独立缓冲罐，也可以切换两端管口的输入方向；不要指望一个普通三通自动按比例分液。用超导线缆将涡轮接到 QT 能源输入仓，QT 大型工业电解机锁定**批量 UU 物质**配方，放入一个可重复使用的奇点。

冷启动联调使用蒸汽驱动水泵、柴油驱动前段机器和聚变堆，最终在这条 QT 电网上实产 2,000 mB UU 物质。涡轮毛发电 3 亿 EU，前两批电解用去 209,715,200 EU。余下 90,284,800 EU 计入第三批加工进度，不会在能源仓里以可用电力显示。联调只切换一次氘的分流方向，并未用产出的电反供前段。
