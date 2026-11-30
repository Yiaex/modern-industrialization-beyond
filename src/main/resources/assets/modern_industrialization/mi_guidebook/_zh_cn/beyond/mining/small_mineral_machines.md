---
navigation:
  title: "小型选矿设备与后期升级"
  icon: "modern_industrialization_beyond:small_vibrating_sifter"
  parent: modern_industrialization:beyond/mining/index.md
  position: 5
item_ids:
  - modern_industrialization_beyond:small_vibrating_sifter
  - modern_industrialization_beyond:small_ore_washer
  - modern_industrialization_beyond:small_magnetic_separator
  - modern_industrialization_beyond:small_flotation_cell
  - modern_industrialization_beyond:small_roaster
  - modern_industrialization_beyond:small_leaching_reactor
  - modern_industrialization_beyond:small_filter_press
  - modern_industrialization_beyond:small_efficiency_motor_upgrade
  - modern_industrialization_beyond:small_energy_module_upgrade
  - modern_industrialization_beyond:small_automation_interface_upgrade
  - modern_industrialization_beyond:small_precision_control_upgrade
  - modern_industrialization_beyond:small_advanced_filter_upgrade
---

# 七台小型单方块选矿设备与五种后期升级模块

MIB 为矿物加工体系补全了完整的 **LV–HV 单方块小型设备层**，并与大型模块化多方块共享同一套统一配方定义。小型设备始终严格保持**单方块、单线程（1×并行）**架构——前期负责低门槛建立完整选矿线，后期搭配升级模块常驻矿脉前哨预处理、药剂辅助补给与废水尾矿闭环回收；大型多方块则持续主宰高并行主产线、永久工艺记忆、AE2 样板仓、IV+ 独立多线程以及 EV–ST 高压高能专属反应。

## 七台小型单方块矿物加工设备
| 小型设备 | 阶段与基础上限 | 核心加工定位 | 对应大型多方块升级目标 |
|---|---|---|---|
| **小型振动筛** | LV（32 EU/t） | 干法晶体分级（磷灰石、萤石、石墨、锆石） | [大型工业筛分机](../machines/large_industrial_sifter.md) |
| **小型洗矿机** | LV/MV（64 EU/t） | 水力洗矿除杂与初级富集（产出选矿废水） | [大型工业洗矿机](../machines/large_industrial_ore_washer.md) |
| **小型磁选机** | MV（64 EU/t） | 铁/镍/铬铁/铌钽磁选富集与尾矿回收 | [大型工业浮选磁选厂](../machines/large_industrial_flotation_cell.md) |
| **小型浮选槽** | MV/HV（128 EU/t） | 镍、铬铁、辉钼等精矿泡沫浮选 | [大型工业浮选磁选厂](../machines/large_industrial_flotation_cell.md) |
| **小型焙烧炉** | MV（64 EU/t） | 硫化矿低温焙烧、氧化脱硫与硫酸回收 | [大型工业高炉](../machines/large_industrial_blast_furnace.md) |
| **小型浸出反应釜** | MV/HV（128 EU/t） | 酸浸（氢氟酸/磷/锂/钨）与浮选药剂辅助制备 | [大型化工反应釜](../machines/large_industrial_chemical_reactor.md) / [大型压滤中心](../machines/large_industrial_filter_press.md) |
| **小型压滤机** | MV/HV（128 EU/t） | 矿盐卤水脱水与废水/尾矿闭环滤清回收 | [大型工业压滤浸出中心](../machines/large_industrial_filter_press.md) |

## 合成配方（LV–MV 起步即可制作）
<Recipe id="modern_industrialization_beyond:crafting/small_vibrating_sifter" />
<Recipe id="modern_industrialization_beyond:crafting/small_ore_washer" />
<Recipe id="modern_industrialization_beyond:crafting/small_magnetic_separator" />
<Recipe id="modern_industrialization_beyond:crafting/small_flotation_cell" />
<Recipe id="modern_industrialization_beyond:crafting/small_roaster" />
<Recipe id="modern_industrialization_beyond:crafting/small_leaching_reactor" />
<Recipe id="modern_industrialization_beyond:crafting/small_filter_press" />

## 五种后期单方块专属升级模块（HV–IV）
将任意一枚升级模块装入小型设备 GUI 右下角金色**升级槽**即可激活对应专精能力（**永不赋予多线程**）：
- **高效伺服驱动模块（HV）**：**2.0× 处理速度**、2× 能量缓存——专为偏远矿脉前哨预处理站打造。
- **高效能稳压模块（HV）**：**能耗 -30%**、**配方 EU/t 上限 2.0×**、4× 能量缓存（256k EU）——低功耗解锁高品位单方块选矿任务。
- **智能物流接口模块（HV）**：每 5 tick **自动向相邻箱子/储罐/管道推送产物物品与流体**，并附带 **+25% 速度**——大幅简化辅助工位布管。
- **精密选矿控制模块（EV）**：**概率副产物产出率直接 +15%**、+25% 速度、1.5× EU 上限——最大化铂、金与稀土副产收率。
- **高精闭环回收滤芯（IV）**：**副产与闭环回收率直接 +25%**、能耗 -20%、2.0× EU 上限——让小型压滤机与小型磁选机在后期成为不可替代的零废料回收专机！

<Recipe id="modern_industrialization_beyond:crafting/small_efficiency_motor_upgrade" />
<Recipe id="modern_industrialization_beyond:crafting/small_energy_module_upgrade" />
<Recipe id="modern_industrialization_beyond:crafting/small_automation_interface_upgrade" />
<Recipe id="modern_industrialization_beyond:crafting/small_precision_control_upgrade" />
<Recipe id="modern_industrialization_beyond:crafting/small_advanced_filter_upgrade" />

## 后期辅助药剂与零废料闭环专精配方
<Recipe id="modern_industrialization_beyond:leaching_reactor/flotation_reagent_auxiliary_synthesis" />
<Recipe id="modern_industrialization_beyond:filter_press/mineral_brine_dewatering" />
<Recipe id="modern_industrialization_beyond:filter_press/tailings_slurry_dewatering" />
