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
- **聚变室（Fusion Chamber）** 需要 **LuV 纳米机器外壳**、**纳米超导线材** 与 **超合金高温线圈（5400 K）**；
- **原版聚变反应堆** 需要 **ZPM 聚变机器外壳** 与 **聚变控制核心**（组装机合成需满足 `ZPM` 阶段条件）。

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
