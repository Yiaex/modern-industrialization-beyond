---
navigation:
  title: "能源工程与多能源仓平衡"
  icon: "modern_industrialization_beyond:st_energy_input_hatch"
  position: 7
---

# 能源工程与多能源仓平衡机制

## 起步供电：煤和水怎么变成电

给[青铜锅炉或钢锅炉](../steam_age/bronze_boiler.md)加水和固体燃料。锅炉要先升温，热起来才开始产汽。用[流体管](../steam_age/pipes.md)把蒸汽送到涡轮；接好管道两端后，用扳手把锅炉端设为**仅取出**，涡轮端设为**仅存入**。管口初始是仅存入模式；只开锅炉的自动输出，蒸汽不会进入 MI 流体管。给锅炉供水与给涡轮送汽要用分开的管路。再从低压涡轮标出的电力输出面铺锡电缆，接到低压机器。

<Recipe id="modern_industrialization:steam_age/bronze/boiler_asbl" />
<Recipe id="modern_industrialization:steam_age/steel/boiler_asbl" />

| 设备 | MI 默认设置的最大速率 |
| --- | ---: |
| 满温青铜锅炉 | 8 mB 蒸汽/t |
| 满温钢锅炉 | 16 mB 蒸汽/t |
| 低压蒸汽涡轮机（锡电缆） | 32 EU/t |
| 中压蒸汽涡轮机（琥珀金电缆） | 128 EU/t |

普通蒸汽每 1 mB 可产生 1 EU。一台青铜锅炉能带低耗的 LV 配方，但不能让 32 EU/t 的低压涡轮持续满发。以满温额定速率算，低压涡轮满发至少需要四台青铜锅炉或两台钢锅炉，不含预热和波动余量。先做低耗配方，或者把供汽做足再连续满载。储罐能缓冲短时波动，不能增加持续供汽量。

**涡轮名称中的高压指电压，不是蒸汽压力。**

**排查顺序：**先看锅炉有没有水和燃料，再看蒸汽有没有送到涡轮，最后检查发电面的朝向和电缆档位。如果机器能启动但反复停机，先把配方耗电和实际供汽量对上，不要只看涡轮的标称功率。

## MV 与 HV 的普通蒸汽怎么配

原版 MI 的[大型蒸汽锅炉](../electric_age/large_steam_boiler.md)满温标称 **256 mB/t**。它可以带一台中压涡轮或较低耗的 HV 负载，但不足以让 MI 原版的单方块高压蒸汽涡轮机持续发满 **512 EU/t**。

**进阶大型蒸汽锅炉**满温标称 **1,024 mB/t** 普通蒸汽。控制器用原大型锅炉加泵、大型泵和电子电路升级，结构用耐热机器外壳、青铜镶板砖和青铜管道机械外壳，不需要 HV 部件。先算持续水量、燃料和管口抽取能力。标称上限不等于涡轮实际收汽量，锅炉低负载时也会损失热量。

单方块高压蒸汽涡轮机吃的是**普通蒸汽**，不是高压蒸汽。用**铝线缆**连电力输出面和高压能量输入仓。涡轮的 512 EU/t 发电功率与 MIB 的 HV 结构配方功率上限是两回事。

把水输入仓、燃料输入仓和蒸汽输出仓放在最底层耐热外壳上。供水管单独走线。沿用青铜锅炉的管口设置：蒸汽输出仓一端设**仅取出**，涡轮一端设**仅存入**。

默认配置下，这套线路从煤和水冷启动，预热后连续完成了**两批 256 EU/t 的制氘配方**，没有预灌蒸汽或 EU。实测负载是 256 EU/t，不表示涡轮已持续满发 512 EU/t，也不表示锅炉已持续满产 1,024 mB/t。

<Recipe id="modern_industrialization:electric_age/machine/advanced_large_steam_boiler_asbl" />
<Recipe id="modern_industrialization:electric_age/machine/hv_steam_turbine_asbl" />

## 原生 EV 发电：用杂酚油起步

HV→EV 变压器只改变接线档位，不增加发电量。要新增一条 EV 电源，先做 MI 原版的**大型柴油发电机**。控制器要一台 HV 柴油发电机、一个高精密机器框架、一个处理单元、两只钛齿轮、两个进阶泵和两个进阶电动马达。

<Recipe id="modern_industrialization:electric_age/machine/large_diesel_generator_asbl" />
<Recipe id="modern_industrialization:hatches/highly_advanced/energy_output_hatch" />

结构宽 3 格、高 3 格、深 4 格。中间两片的左右侧、与控制器同高的位置可以装流体输入仓。把 **EV 能量输出仓**装在背面正中央，拿 MI 扳手潜行右击仓室朝外的一面，再用退火铜线缆接 EV 输入仓。只装这两个仓室时，除控制器外还需要 23 个实心钛机器外壳、10 个钛管道机械外壳。若发电机输出仓已有电、用电机器却没电，先检查输出面的朝向。

起步不必等炼油：蒸汽焦炉用煤粉制焦炭粉时，有概率副产 500 mB 原版杂酚油，可以收集起来供发电。MI 默认燃料数据下，大型柴油发电机用杂酚油约 **320 EU/mB**，用柴油约 **800 EU/mB**。机器会提前烧油给仓室充电；不要用刚开机的瞬时耗油量估算稳定用量。本例不等于验证了发电额定上限或自给供油。

## 炼柴油，硫酸留给铂线

用 MI **原版蒸馏塔**处理原油，分开收集含硫轻燃油和含硫重燃油。三层输出的原油配方每桶给 500 mB 含硫轻燃油、200 mB 含硫重燃油及 300 mB 含硫石脑油。按这个配方，凑够第一批需要的 12 桶含硫重燃油要 **60 桶原油**。这是配方用量，不是实测蒸馏速度。

原版 LV 化学反应釜可以做两种脱硫配方。每批用 **12,000 mB 同一种含硫燃油加 2,000 mB 氢气**，分别留存产出的 12,000 mB 净燃油和 2,000 mB 硫酸。原版搅拌机用 5,000 mB 轻燃油和 1,000 mB 重燃油制出 **6,000 mB 柴油**，剩余净燃油留作下一批。给脱硫反应釜的两种产物都留出空间，硫酸满了也会卡住产油。

铂线首批电解返还 8,100 mB 硫酸，补进 **900 mB 炼油副产硫酸**就能继续浸出第二份粗铂。轻、重油各脱硫一批共得到 4,000 mB 硫酸，补完还剩 3,100 mB。首批粗铂还没有回收酸，仍须留足 9,000 mB 起步。

<Recipe id="modern_industrialization:petrochem/distillation/crude_oil_full" />
<Recipe id="modern_industrialization:petrochem/sulfuric_purification/light_fuel" />
<Recipe id="modern_industrialization:petrochem/sulfuric_purification/heavy_fuel" />
<Recipe id="modern_industrialization:oil/mixer/diesel" />

## 能源仓与多线程

- **64 位 `long` 安全高功率体系**：从 LV（`32 EU/t`）直至 ST（`1,024,000,000 EU/t`，单仓容量超 6,000 亿 EU）全程采用防溢出 64 位整数运算。
- **多线程公平能源分配**：供电不足时，所有活跃逻辑线程按需比例公平分电，杜绝高耗能线程饿死其他产线。
- **多能源仓防绕过规则**：堆叠多个低阶能源仓（如 4 个 LV 能源仓）或在低阶外壳上安装高阶能源仓，**绝不会突破当前机器外壳阶位的单配方功率上限（`singleRecipeMaxEu`）与科技门控**；多能源仓的正当用途是在满并行 × 多线程高负载下共同供给合规总功率（上限严格钳制于 `阶位电压 × 单线程并行 × 逻辑线程数`）。
