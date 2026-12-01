---
navigation:
  title: "蒸汽时代深度重构"
  icon: "modern_industrialization_beyond:bronze_industrial_frame"
  parent: modern_industrialization:beyond_progression.md
  position: 1
---

# 从青铜蒸汽到 LV 通电

## 1. 先做焦炭粉

准备青铜加工设备和[焦炉](../steam_age/coke_oven.md)，向焦炉供蒸汽。锅炉接线与供汽量见[能源工程](energy_engineering.md)。煤粉可以直接进焦炉变成焦炭粉，也可以先用煤烧出焦炭，再把焦炭研成粉。多留一些焦炭粉，做垫片、炼第一批钢、制取粗制合成油都用得上。

## 2. 搭好第一座蒸汽高炉

用青铜板和青铜杆做青铜精密机械框架，再用耐火黏土砖和**焦炭粉**做两个耐火密封垫片。**这一步不需要橡胶。**

<Recipe id="modern_industrialization_beyond:crafting/refractory_gasket" />

用框架和垫片合成高炉控制器。完整结构和仓室摆法见[炼出第一批钢](../steam_age/steel.md)。向物品输入仓放入生钢粉，向流体输入仓通蒸汽，从物品输出仓取钢锭。

<Recipe id="modern_industrialization:steam_age/fireclay/steam_blast_furnace" />

## 3. 制橡胶，接通 LV 电网

把焦炭粉和水混成粗制合成油，给蒸汽高炉另装一个流体输入仓送入粗油，与蒸汽分开；再装一个流体输出仓收集合成油。将合成油和纸放进搅拌机做橡胶片，再给锡导线包上橡胶，做出第一批锡电缆。

用钢机器外壳、青铜框架、模拟电路、红石电池和锡电缆做 LV 基础机器外壳。一个外壳用来做 低压蒸汽涡轮机，另一个可用来做首台 LV 机器。给涡轮接上蒸汽，再用锡电缆把涡轮和机器连起来。

<Recipe id="modern_industrialization:electric_age/hull/lv_machine_hull_asbl" />
<Recipe id="modern_industrialization:electric_age/machine/lv_steam_turbine_asbl" />
