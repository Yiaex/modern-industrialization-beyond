---
navigation:
  title: "地下流体储层与深层钻井"
  icon: "modern_industrialization_beyond:industrial_fluid_derrick"
  parent: modern_industrialization:beyond/mining/index.md
  position: 4
item_ids:
  - modern_industrialization_beyond:industrial_fluid_derrick
  - modern_industrialization_beyond:natural_gas_bucket
  - modern_industrialization_beyond:mineral_brine_bucket
  - modern_industrialization_beyond:geothermal_fluid_bucket
  - modern_industrialization_beyond:rare_gas_mixture_bucket
---

# 地下流体储层与深层钻井精炼

除固体矿脉外，每个 3×3 区块单元还独立生成确定性 **地下流体储层**（约 25% 区域无储层）。储层具备有限峰值储量，随抽取逐步衰减至低速地质补给下限，鼓励建立多井工业管网。

## 五类地下流体储层

| 储层类型 | 产出流体 | 分布维度 | 下游核心精炼路线 |
|---|---|---|---|
| 地下原油储层 | MI 原油 | 主世界 | 石油裂解与光刻溶剂链 |
| 地下天然气储层 | 地下天然气 | 主世界 | 蒸馏塔 → 甲烷 + 乙烯 + 氢气 + 氦气 |
| 地下富锂卤水层 | 地下富锂卤水 | 主世界 | 蒸馏/固化 → 盐粉 + 碳酸锂 + 氯气 |
| 深层地热流体层 | 深层地热流体 | 主世界 / 下界 | 离心机 → 高压蒸汽 + 硫粉 + 富锂卤水 |
| 地下稀有气体囊 | 地下稀有气体混合物 | 主世界 / 末地 | 塔节 >= 2 精馏 → 氮气 + 氩气 + 氦气 + 氦-3 |

## 工业深层流体钻井平台（MV+）
在勘探确认的流体储层上方部署 **工业深层流体钻井平台**，接入 MV+ 电能并补充 **工业钻探钻头**，再通过管道直接送入 **大型蒸馏塔** 与 **大型离心机** 精炼。

<Recipe id="modern_industrialization_beyond:crafting/industrial_fluid_derrick" />
<Recipe id="modern_industrialization_beyond:distillation_tower/natural_gas_fractionation" />
<Recipe id="modern_industrialization_beyond:electrolyzer/mineral_brine_electrolysis" />
<Recipe id="modern_industrialization_beyond:distillation_tower/rare_gas_mixture_fractionation" />
