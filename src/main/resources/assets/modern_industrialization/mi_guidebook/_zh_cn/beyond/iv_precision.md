---
navigation:
  title: "IV 精密工业与首次多线程"
  icon: "modern_industrialization_beyond:precision_manufacturing_center"
  parent: modern_industrialization:beyond_progression.md
  position: 4
---

# T5：IV 精密工业时代（2 独立线程 × 32 并行）
<GameScene zoom="1.4" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:precision_manufacturing_center" />
</GameScene>

## 第一间无尘室怎么开机

先用 EV 工业装配线制作控制器和过滤模块。7×5×7 的 IV 结构要装 **16 个无尘过滤模块**，不包括制作控制器时用掉的两个。屋顶先用另一个 **EV 并行核心**，处理器位置放同档 IV 外壳，先跑单线程；IV 多核处理器是升级件，不是开机材料。

可用 MI 原版大型柴油发电机，经退火铜缆接原版 **EV 能量输入仓**。精密制造中心仍用 IV 外壳；输入仓的接线档位不改变配方对外壳和无尘等级的要求。

## 从硅锭做出首颗芯片

1. 用 4 个硅锭跑两批 512 EU/t 提纯，做出 2 个高纯硅锭。
2. 用这 2 个高纯硅锭和 100 mB 光刻胶，跑 1,024 EU/t 晶圆配方，得到 4 片单晶硅晶圆。
3. 用其中 2 片晶圆，加 2 个处理单元和 200 mB 焊料，跑 **2,048 EU/t** 基础配方得到 1 颗光刻微处理器，不需要刻蚀剂。不超频时这三步共用 1,064,960 EU，余 2 片晶圆；实测用 1,332 mB 柴油供电。

另一个 **4,096 EU/t** 刻蚀配方使用相同固体用料，改用 250 mB 光刻胶和 250 mB 电子级刻蚀剂，要求装配精度 2，一次出 2 颗。光刻胶来自 EV 大型蒸馏塔，刻蚀剂来自 HV 大型化学反应釜。

<Recipe id="modern_industrialization_beyond:precision_manufacturing/high_purity_silicon_ingot" />
<Recipe id="modern_industrialization_beyond:precision_manufacturing/monocrystalline_silicon_wafer" />
<Recipe id="modern_industrialization_beyond:precision_manufacturing/photolithography_microprocessor" />
<Recipe id="modern_industrialization_beyond:precision_manufacturing/photolithography_microprocessor_etch" />

## 解锁第二条线程

IV 多核处理器用 4 颗光刻微处理器、4 个处理单元、1 个 IV 框架和 500 mB 焊料。若四颗芯片也走基础焊料配方，两步合计用 8 片晶圆、12 个处理单元和 1,300 mB 焊料。

把处理器装到背面的处理器槽，换下此前放的 IV 外壳。每条线程各跑一种不同配方，并分别应用并行上限。实测并行限为 2 时，晶圆和芯片各同时加工两份；只供晶圆配方时，第二线程仍空闲。想让两条线同时启动，记得提前给芯片线程准备晶圆。

推进 LuV 时控制器会消耗一个 IV 多核处理器；想保留 IV 的双线程就另做一个。

<Recipe id="modern_industrialization_beyond:precision_manufacturing/iv_multicore_processor" />
