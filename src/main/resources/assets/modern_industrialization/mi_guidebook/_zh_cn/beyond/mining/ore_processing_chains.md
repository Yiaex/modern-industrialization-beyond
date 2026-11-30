---
navigation:
  title: "新增工业矿物与精炼产线"
  icon: "modern_industrialization_beyond:niobium_titanium_ingot"
  parent: modern_industrialization:beyond/mining/index.md
  position: 3
item_ids:
  - modern_industrialization_beyond:lithium_ingot
  - modern_industrialization_beyond:cerium_ingot
  - modern_industrialization_beyond:niobium_ingot
  - modern_industrialization_beyond:tantalum_ingot
  - modern_industrialization_beyond:molybdenum_ingot
  - modern_industrialization_beyond:zirconium_ingot
  - modern_industrialization_beyond:niobium_titanium_ingot
  - modern_industrialization_beyond:hydrofluoric_acid_bucket
---

# 11 种新增工业矿物与完整双层精炼产线

全部新增矿物均经过 MI 2.5.13 严格防重审计（MI 原有的独居石、黑钨、钛、镍、铝土、铀、铂、铱均直接复用入脉）。所有矿物均采用**小大统一配方体系**：前期使用 **LV–HV 单方块小型设备**即可完整起步，中后期无缝过渡到 **HV–ST 大型多方块工厂**获得高并行、永久工艺记忆与独立多线程产能。

## 新增工业矿物—矿脉—小大设备总览表
| 矿物 | 所属矿脉与伴生矿 | 小型单方块路线（LV–HV） | 大型多方块路线（HV–ST） | 核心产物与副产 |
|---|---|---|---|---|
| **磷灰石** | 磷灰石脉（伴生萤石、煤） | 小型振动筛 → 小型浸出反应釜 | 大型筛分机 → 大型化工反应釜 | 磷粉、副产氢氟酸、选矿废水 |
| **萤石** | 萤石热液脉（伴生磷灰石、岩盐） | 小型振动筛 → 小型浸出反应釜 | 大型筛分机 → 大型化工反应釜 | 氢氟酸、硫粉、电子级刻蚀剂 |
| **石墨** | 石墨碳脉（伴生煤、钻石） | 小型振动筛 / 小型洗矿机 | 大型筛分机 → 大型化工反应釜 | 石墨粉、碳粉、5% 钻石、浮选药剂 |
| **铬铁矿** | 铬铁矿脉（伴生铁、镍、锰） | 小型洗矿机 → 小型磁选机 / 焙烧炉 | 大型洗矿机 → 大型浮选磁选厂 / 离心机 | MI 铬粉、铁粉、锰粉、选矿废水 |
| **辉钼矿** | 白钨辉钼脉（伴生铜、钨） | 小型洗矿机 → 小型焙烧炉 / 浮选槽 | 大型工业高炉 / 大型浮选磁选厂 | 钼锭、铜副产、循环回收硫酸 |
| **白钨矿** | 白钨辉钼脉（伴生辉钼、金） | 小型洗矿机 → 小型焙烧炉 / 浸出釜 | 大型浮选磁选厂 / 大型化工反应釜 | MI 钨粉、副产钼粉 |
| **锂辉石** | 铝土锂辉脉（伴生铝土、石英、锡） | 小型洗矿机 → 小型焙烧炉 / 浸出釜 | 大型压滤浸出中心 → 大型电解机 | 碳酸锂、高纯锂锭、铝副产、聚变氚 |
| **锆石** | 锆钛砂矿脉（伴生钛、石英） | 小型振动筛 → 小型洗矿机 | 大型压滤浸出中心 → 大型高炉 | 锆锭、硅副产、钛副产 |
| **氟碳铈矿** | 稀土伟晶脉（伴生独居石、萤石） | 升级版小型浮选槽 | 大型浮选磁选厂 → 大型压滤 / 离心机 | 稀土精矿、铈锭、MI 钕粉、氢氟酸 |
| **铌钽铁矿** | 铌钽锡矿脉（伴生锡、铁） | 小型磁选机 → 小型浸出反应釜 | 大型浮选磁选厂 → 大型高炉（3600K） | 铌锭、钽锭、铌钛超导合金、纳米超导线 |
| **末地维度晶** | 末地虚空晶脉（伴生铂、铱） | 小型振动筛（前哨预分选） | 大型压滤中心 → QT 量子制造中心 | 维度晶粉、铂副产、维度锚定模块 |

## 1. 萤石与磷灰石 → 氢氟酸、磷源与电子刻蚀化工（LV–IV）
前期可直接用 [小型浸出反应釜](small_mineral_machines.md)（48 EU/t）酸浸萤石与磷灰石制取**氢氟酸**与**磷粉**，后期交由大型化工反应釜高产合成 IV **电子级刻蚀剂**。
<Recipe id="modern_industrialization_beyond:leaching_reactor/fluorite_hydrofluoric_leach" />
<Recipe id="modern_industrialization_beyond:leaching_reactor/apatite_phosphoric_leach" />
<Recipe id="modern_industrialization_beyond:chemical_reactor/electronic_etchant_hf_route" />

## 2. 铬铁矿、辉钼矿与白钨矿 → 合金金属与硫酸循环（MV–HV）
通过**洗矿机**去杂、**磁选机**富集铁锰、**焙烧炉**焙烧硫化矿并回收**硫酸**，在 MV–HV 阶段即可建立无瓶颈的铬、钼、钨金属线。
<Recipe id="modern_industrialization_beyond:ore_washer/chromite_ore_washing" />
<Recipe id="modern_industrialization_beyond:magnetic_separator/washed_chromite_magnetic_separation" />
<Recipe id="modern_industrialization_beyond:industrial_roaster/molybdenite_sulfide_roasting" />
<Recipe id="modern_industrialization_beyond:leaching_reactor/scheelite_acid_digestion" />

## 3. 锂辉石与锆石 → 高纯锂、锆合金与聚变氚增殖（MV–ZPM）
洗选锂辉石经**小型浸出反应釜**或**压滤机**制得**碳酸锂**，再电解产出**锂粉**，直供高纯锂锭与 ZPM 聚变**氚增殖**。
<Recipe id="modern_industrialization_beyond:leaching_reactor/spodumene_dilute_acid_leach" />
<Recipe id="modern_industrialization_beyond:electrolyzer/lithium_electrolysis" />
<Recipe id="modern_industrialization_beyond:centrifuge/lithium_tritium_breeding" />

## 4. 氟碳铈矿、铌钽铁矿与维度晶 → 稀土与铌钛超导合金（IV–ST）
经由**浮选磁选厂**与**高压压滤浸出中心**提纯为高品位精矿，分离产出**铈**、MI **钕**、**铌**、**钽**；在大型工业高炉（256 EU/t，3600K）冶炼**铌钛超导合金**，赋能 LuV 纳米超导线与 QT 维度锚定模块。
<Recipe id="modern_industrialization_beyond:flotation_cell/bastnasite_froth_flotation" />
<Recipe id="modern_industrialization_beyond:centrifuge/rare_earth_separation" />
<Recipe id="modern_industrialization_beyond:chemical_reactor/coltan_hf_separation" />
<Recipe id="modern_industrialization_beyond:blast_furnace/niobium_titanium_superalloy" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/nbti_superconductor_wire_batch" />
<Recipe id="modern_industrialization_beyond:quantum_manufacturing/dimensional_crystal_anchor_module" />

## 5. 零废料闭环：尾矿与选矿废水回收体系
使用专门配置升级模块的小型或大型**压滤机、磁选机与焙烧炉**处理**选矿废水**与**工业尾矿粉**，闭环回收纯净水、铁、铜、金、镍、稀土精矿与硫酸！
<Recipe id="modern_industrialization_beyond:filter_press/wastewater_closed_loop_recovery" />
<Recipe id="modern_industrialization_beyond:magnetic_separator/tailings_magnetic_recovery" />
<Recipe id="modern_industrialization_beyond:leaching_reactor/tailings_fine_leach_recovery" />
