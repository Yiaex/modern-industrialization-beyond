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

## 3. 扩建 MV，准备升入 HV

- **MV 阶段（128 EU/t，单线程 × 4 并行）**：铺开石油化工（聚乙烯、合成橡胶、润滑油），部署首批 **5 座 v2 建筑化大型机器**（大型组装机/粉碎机/压缩机/切割机/搅拌机），享受 100% 永久工艺记忆！
- **MV 大型机专属产物（HV 毕业前置）**：
  - 大型工业粉碎机（`研磨等级 >= 1`）→ **超细工业合金矿粉**
  - 大型工业压缩机（`工作压力 >= 1`）→ **高密度工业合金坯**
  - 大型工业组装机（`装配精度 >= 1`）→ **精密伺服执行器组件**
  - 汇总上述大型机专属产物与数字电路，合成 **HV 涡轮机器外壳**！
