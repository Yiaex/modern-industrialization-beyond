---
navigation:
  title: "HV 与 EV 重工业"
  icon: "modern_industrialization_beyond:industrial_assembly_line"
  parent: modern_industrialization:beyond_progression.md
  position: 3
---

# T3 HV 与 T4 EV 重工业与核能装配

## 搭好第一条能做工作的 HV 电网

先用 MV 的伺服组件和合金坯制作[涡轮机器框架](lv_mv_industrial.md)。要多备几个：原版高压蒸汽涡轮机和高压能量输入仓各用一个；大型工业电解机控制器自己用一个，内部的 HV 并行核心再用一个。以上还没算搭结构的外壳。

给原版高压蒸汽涡轮机送[普通蒸汽](energy_engineering.md)，从标出的发电面铺**铝线缆**，接到**高压能量输入仓**。可以拿大型工业电解机试载：在组件位装**电极阵列**，接好流体输入仓和输出仓。先只跑单份配方，留出出液空间。MIB 重水富集配方消耗 1,000 mB 重水，以 **256 EU/t** 产出 1,000 mB 氘。原版单方块电解机另有低耗路线，产率不同。

先攒重水再搭大机器。用原版电动离心机以 **32 EU/t** 处理普通水，每桶只出 20 mB 重水；提前留出运行时间及储罐。

<Recipe id="modern_industrialization:electric_age/machine/hv_steam_turbine_asbl" />
<Recipe id="modern_industrialization:hatches/turbo/energy_input_hatch" />
<Recipe id="modern_industrialization_beyond:crafting/large_industrial_electrolyzer" />
<Recipe id="modern_industrialization_beyond:crafting/electrode_array" />
<Recipe id="modern_industrialization:materials/centrifuge/heavy_water" />
<Recipe id="modern_industrialization_beyond:electrolyzer/industrial_deuterium_enrichment" />

## 准备第一个 EV 机器框架

- **镉：** 用 MI 原版电动离心机处理独居石粉。三批消耗 27 份，产出 9 份镉粉，另有钕粉和钇粉。每个镉电池实际需要**两份**镉粉。
- **线缆和电池：** 走原版处理单元电路板路线，做一个 EV 框架至少备 **19 根退火铜线缆**、4 个镉电池、4 块铂板和 1,500 mB PVC。这个预算含电池和电路板，不含机器、外部布线以及处理单元的其他零件。
- **PVC：** 用原版化学反应釜把乙炔和盐酸制成氯乙烯，再用小撮铬粉聚合。三批消耗 1,500 mB 氯乙烯和三份小撮铬粉，产出 2,100 mB PVC。铬粉可以走前面已经搭好的铬铁矿产线。
- **铂：** 粗铂可从镍–铬铁矿脉或钨–辉钼矿脉的稀有矿拿到。用硫酸浸出，离心提纯溶液，再电解。记得回收电解输出的硫酸。铂粉在电力高炉炼成热锭，经原版真空冷却机冷却后再压成板。
- 做出处理单元，配上镉电池、外壳、电极阵列、离心机转子外壳和退火铜线缆，按工作台配方合成 EV 框架。

<Recipe id="modern_industrialization:materials/centrifuge/mozanite_dust" />
<Recipe id="modern_industrialization:electric_age/battery/cadmium_battery_asbl" />
<Recipe id="modern_industrialization:oil/chemical_reactor/vinyl_chloride" />
<Recipe id="modern_industrialization:petrochem/polymerization/vinyl_chloride_chromium" />
<Recipe id="modern_industrialization:electric_age/circuit/assembler/processing_unit_board" />
<Recipe id="modern_industrialization:electric_age/hull/highly_advanced_machine_hull_asbl" />

## 用 HV 电网启动 EV 负载

用原版 **HV→EV 变压器**连接已有 HV 电网。HV 侧接**铝线缆**，标记的 EV 输出面接**退火铜线缆**，另一头接 EV 能量输入仓。升压只改变电压档，不会凭空多发电。原版单台高压蒸汽涡轮即使供汽足够，发电也最多 512 EU/t。

大型蒸馏塔的塔节等级达到 2 后，可以按 **512 EU/t** 的配方，把 2,000 mB 原油变成 500 mB 光刻胶流体和 500 mB 碳气相沉积前驱液。先跑单份，给两种产物各留足出液位置。

<Recipe id="modern_industrialization:electric_age/transformer/hv_ev/up_asbl" />
<Recipe id="modern_industrialization_beyond:distillation_tower/high_purity_lithography_cracking" />

## 扩建重工业
- **HV 阶段（1,024 EU/t，单线程 × 8 并行）**：建成 **大型工业冶炼炉**（1800K → 2700K → 3600K 镍铬线圈）、**大型真空冷冻机**、**大型电解机**（`电极等级 >= 1`）、**大型离心机**（`转速等级 >= 1`）与 **大型化学反应釜**（`压力等级 >= 1`，合成 IV 必需的 **电子级刻蚀剂**！）。
- **EV 阶段（8,192 EU/t，单线程 × 16 并行，严格锁定单线程）**：
  - 将 **大型蒸馏塔** 扩展至 7–11 格高（`塔节 >= 2`），一次精馏同步产出 **光刻胶流体** 与 **碳气相沉积前驱液**。
  - 将 **工业装配流水线** 扩展至 7–11 格长（`工位 >= 2`），高效总装 **IV 精密机器外壳**、**无尘过滤模块**与 **IV 精密制造中心**！
