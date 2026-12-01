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

## 扩建重工业
- **HV 阶段（1,024 EU/t，单线程 × 8 并行）**：建成 **大型工业冶炼炉**（1800K → 2700K → 3600K 镍铬线圈）、**大型真空冷冻机**、**大型电解机**（`电极等级 >= 1`）、**大型离心机**（`转速等级 >= 1`）与 **大型化学反应釜**（`压力等级 >= 1`，合成 IV 必需的 **电子级刻蚀剂**！）。
- **EV 阶段（8,192 EU/t，单线程 × 16 并行，严格锁定单线程）**：
  - 将 **大型蒸馏塔** 扩展至 7–11 格高（`塔节 >= 2`），一次精馏同步产出 **光刻胶流体** 与 **碳气相沉积前驱液**。
  - 将 **工业装配流水线** 扩展至 7–11 格长（`工位 >= 2`），高效总装 **IV 精密机器外壳**、**无尘过滤模块**与 **IV 精密制造中心**！
