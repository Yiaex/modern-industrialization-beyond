---
navigation:
  title: "LV 与 MV 工业化"
  icon: "modern_industrialization_beyond:large_industrial_assembler"
  parent: modern_industrialization:beyond_progression.md
  position: 2
---

# 从 LV 到第一条 MV 产线

## 1. 在 LV 电网上炼出第一批铝和硅

按[电力高炉](../electric_age/ebf.md)的结构图，用耐热机器外壳和两层中空的白铜线圈搭炉，装上物品输入、输出仓和**低压能量输入仓**。用锡电缆连接低压蒸汽涡轮机的电力输出面与输入仓，确认结构成型并持续供汽。

- 用 **32 EU/t** 将铝土矿粉炼成铝粒。九粒合成一锭，再把铝锭压成板。需要 MV 供电的铝土矿洗选和磁选配方是后续提效路线，不能用来起步。
- 用 **32 EU/t** 将石英粉与焦炭粉炼成硅粉。留一部分硅粉做硅电池；另一部分烧成硅锭、压成硅板，用于制作首批二极管和晶体管。起步不需要单晶硅。

<Recipe id="modern_industrialization:electric_age/machine/electric_blast_furnace_asbl" />
<Recipe id="modern_industrialization:hatches/basic/energy_input_hatch" />

## 2. 单独接一条 MV 电网

用铝板制作电子电路板，再用二极管、晶体管和模拟电路组装电子电路。**进阶机器框架**需要重型工业承重框架、电子电路、硅电池、进阶机器外壳和琥珀金电缆。至少做两个：一个做中压蒸汽涡轮机，一个做首台 MIB 的 MV 机器。琥珀金可以用金和银合金化制取。

<Recipe id="modern_industrialization:electric_age/hull/advanced_machine_hull_asbl" />
<Recipe id="modern_industrialization:electric_age/machine/mv_steam_turbine_asbl" />

给中压蒸汽涡轮机接上蒸汽，再从电力输出面铺**琥珀金电缆**连接 MIB 的 MV 机器。MI 原版部分进阶机器仍用低压锡电缆，不要只凭外观判断电压。可以先做**小型焙烧炉**：用 48 EU/t 把两份洗选铬铁矿粉焙烧成两份铬粉，另有铁粉副产物。焙烧炉不需要不锈钢；使用进阶电动马达的小型磁选机可以晚些再做。

<Recipe id="modern_industrialization_beyond:crafting/small_roaster" />

## 3. 炼出首批不锈钢

1. 在 MI 原版电动搅拌机里，用 **6 份铁粉、1 份铬粉、1 份镍粉、1 份锰粉**混合成 9 份不锈钢粉（2 EU/t）。铁粉和镍粉也符合因瓦合金配方。第一批用不锈钢粉的配方转移功能锁定搅拌机。已有不锈钢粉时也能手动设置：一格输出锁成不锈钢粉，另一格锁为空。粗镍可直接粉碎。缺锰时，可继续用小型焙烧炉焙烧洗选铬铁矿粉，每批有 **30% 概率**副产锰粉，记得留存。
2. 用前面炼铝的**白铜线圈电力高炉**处理不锈钢粉，需 **32 EU/t**。产物是**热不锈钢锭**，还不能拿去做零件。
3. 用铝阶段的部件搭建 MI 原版[真空冷却机](../midgame/stainless_steel.md)。用防冻外壳、物品输入和输出仓、**低压能量输入仓**成型，接锡缆后，以 **32 EU/t** 冷却热锭。这道配方不用输送冷却液，也不需要 HV 大型真空冷冻机。

<Recipe id="modern_industrialization:alloy/mixer/stainless_steel/dust" />
<Recipe id="modern_industrialization:materials/stainless_steel/blast_furnace/dust" />
<Recipe id="modern_industrialization:materials/stainless_steel/vacuum_freezer/hot_ingot" />

## 4. 准备第一台 HV 涡轮机器框架

MV 大型机器为单线程、每线程最多 4 并行。优先建下列三座，再按需添置大型切割机、搅拌机及石油化工产线。

不要把**不锈钢粉**全烧成锭，留一部分做合金坯。大型工业粉碎机（研磨等级 ≥ 1）把钢粉、铝粉制成超细工业合金矿粉。大型工业压缩机（工作压力 ≥ 1）以 **64 EU/t** 把 4 份超细粉、2 份不锈钢粉压成 2 个高密度工业合金坯。

保留蒸汽时代焦炉的**杂酚油**。煤或煤粉焦化每批有 50% 概率副产 500 mB 杂酚油；在搅拌机里用 **500 mB 杂酚油 + 1 个红石**，以 **2 EU/t** 制出 500 mB 润滑剂。MI 默认配置下，还可以离心可堆肥物获得植物油，再用 1,000 mB 植物油和 1 个红石混配。两条路线都不必先造蒸馏塔。

大型工业组装机（装配精度 ≥ 1）以 **64 EU/t** 运行一次，消耗 **100 mB 润滑剂**，就能制出首个 HV 框架需要的 **2 个精密伺服执行器组件**。再配上 1 个高密度工业合金坯、1 个数字电路、2 个钠电池、1 个涡轮机器外壳和 2 根铝线缆，即可合成。工作台和组装机都不能跳过伺服组件和合金坯。

<Recipe id="modern_industrialization:materials/mixer/lubricant" />
<Recipe id="modern_industrialization_beyond:assembler/precision_servo_assembly" />
<Recipe id="modern_industrialization_beyond:compressor/high_density_alloy_billet" />
<Recipe id="modern_industrialization:electric_age/hull/turbo_machine_hull_asbl" />

## 首个 MV 机器框架的铝和硅

预留 11 块铝板和 4 份硅粉。用 8 块铝板围住基础机器框架，做出进阶机器外壳；另外 3 块铝板用于电子电路板。每块硅电池用 2 份硅粉，共做两块。用二极管、晶体管与模拟电路完成电子电路，再将它与两块电池、结构框架和琥珀金线缆装到外壳上。

<Recipe id="modern_industrialization:electric_age/circuit/craft/electronic_circuit_board_asbl" />
<Recipe id="modern_industrialization:electric_age/battery/silicon_battery_asbl" />
