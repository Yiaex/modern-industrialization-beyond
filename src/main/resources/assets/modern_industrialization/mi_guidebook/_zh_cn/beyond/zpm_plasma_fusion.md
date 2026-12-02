---
navigation:
  title: "ZPM 托卡马克聚变与等离子"
  icon: "modern_industrialization_beyond:large_fusion_reactor"
  parent: modern_industrialization:beyond_progression.md
  position: 6
---

# T7：ZPM 聚变与等离子工业时代（8 独立线程 × 128 并行）
<GameScene zoom="1.0" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:large_fusion_reactor" />
</GameScene>

## 从 LuV 起步进入 ZPM

在 LuV 纳米制造中心设单并行，功率上限 **65,536 EU/t**。先做 LuV 多核处理器（320 刻），再做 ZPM 机壳（300 刻，这步不耗液）。把这两件实产部件转回进料仓，加 4 根纳米超导线、2 个超合金线圈和 500 mB 碳气相沉积前驱液，即可做出等离子加工中心控制器（400 刻）。

三道配方合计备 **2 个 LuV 机壳、1 个 IV 多核处理器、12 根纳米超导线、8 份碳纳米管纤维、2 个超合金线圈及 1,000 mB 前驱液**，不含新多方块本身用料。原速实付 1,020 个耗电刻、共 **66,846,720 EU**。实测从空仓起，用四台原版大型柴油发电机、共用退火铜缆及两个原版 EV 能量输入仓，每台供 **21,200 mB 柴油**。造出控制器不等于完成整机；结构和后续用电另算。

<Recipe id="modern_industrialization_beyond:nano_manufacturing/zpm_machine_hull" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/plasma_processing_center" />

## 聚变制等离子体，不是发电


- 建造标志性的 **11×5×11 中空托卡马克大型聚变反应堆**（`磁约束 >= 1` + `极低温冷却 >= 2`），将氘与氚持续聚变为海量 **高能等离子体**。
- 在 **ZPM 等离子加工中心**（`线圈 >= 5400K` + `磁约束 >= 1`）中锻造 **抗中子合金板**、**聚变控制核心**、**9000K 等离子线圈**、**量子计算矩阵块** 与 **量子计算核心**（解锁原版重绑后的量子科技！），同时解锁等离子深层稀有矿物合成产线！

## 制取首批高能等离子体

成型还需在结构上装 **16 个低温磁通冷却模块**和 **39 个磁约束线圈**，不含合成控制器已经消耗的部件。低档冷却模块不能替代。首批可用 **LuV 并行核心**；可选处理器位置用同档 ZPM 外壳填上。

没有 ZPM 发电设施时，可在底部外壳环装 **11 个 EV 能量输入仓**，用退火铜缆接四台大型柴油发电机。锁定基础高能等离子体配方，并行上限设 1，功率上限设 **524,288 EU/t**。先别加齐两种同位素，将每仓自然充到 **4,915,200 EU**。实测空仓起步，每台发电机消耗 **16,896 mB 柴油**，无需其他电源。

用两个独立的流体输入仓给足 **500 mB 氘和 500 mB 氚**。配方原速实付 100 个耗电刻、共 **52,428,800 EU**，产 **1,000 mB 高能等离子体**，输入仓合计余 1,638,400 EU。实测开工时柴油已用尽，靠输入仓完成单批。下一批开机前先回充；这不等于能跑高产量配方，也不是净发电。

<Recipe id="modern_industrialization_beyond:large_fusion/high_energy_plasma" />
