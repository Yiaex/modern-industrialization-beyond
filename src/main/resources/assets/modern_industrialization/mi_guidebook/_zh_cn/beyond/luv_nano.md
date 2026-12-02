---
navigation:
  title: "LuV 纳米工业时代"
  icon: "modern_industrialization_beyond:nano_manufacturing_center"
  parent: modern_industrialization:beyond_progression.md
  position: 5
---

# T6：LuV 纳米工业时代（4 独立线程 × 64 并行）
<GameScene zoom="1.3" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:nano_manufacturing_center" />
</GameScene>

## 搭第一台纳米制造中心

7×6×7 切角八边形结构需要 **28 个真空舱模块**，可在 IV 精密制造中心每批做两个。屋顶先装另一个 **IV 并行核心**，可选处理器位置用同档 LuV 外壳填上。控制器合成要消耗 IV 核心和多核处理器，想保留 IV 设备就额外备件。

## 把 EV 蒸馏副产液留给石墨烯

七格 EV 大型蒸馏塔用 2,000 mB 原油，可同时做出 **500 mB 碳气相沉积前驱液**和 **500 mB 光刻胶**。把前驱液留给 LuV 起步，不必等后续化学反应釜配方。

8 份碳粉加 250 mB 上述前驱液可做 2 片石墨烯。单份、不超频时需 **16,384 EU/t × 200 刻**。实测原版大型柴油发电机可通过退火铜线缆和 **EV 能量输入仓**直接给这批配方供电，结构仍须使用 LuV 外壳。首批石墨烯实耗 4,096 mB 柴油，不含前面的蒸馏。

纳米超导线是下一档用电负载：4 片石墨烯和 1 颗 IV 光刻微处理器做出 2 份碳纳米管纤维及 2 根纳米超导线，基础功率 **32,768 EU/t**，不能按一台大型柴油发电机的持续输出估算。

## 先充满 EV 仓，再做第一批纳米超导线

单台原版大型柴油发电机加满电的 EV 输入仓可以完成**一批**，不是持续产能。先不放 IV 芯片，由发电机把输入仓充到 **4,915,200 EU**；从空仓起实耗 **6,144 mB 柴油**。再放芯片，同时补 **4,916 mB 柴油**。这批配方 240 刻每刻用 32,768 EU，发电机同期提供 16,384 EU/t，缺口由输入仓补齐，实测结束时输入仓还剩 983,680 EU。下一批开机前先回充，或扩大发电能力。

## 做第一颗 LuV 多核处理器

并行上限设为 1，功率上限设为 **65,536 EU/t**，以原速加工 **320 个耗电刻**。每批用 1 个 IV 多核处理器、1 个 LuV 机器框架、4 根纳米超导线、4 份碳纳米管纤维和 **500 mB 碳气相沉积前驱液**。纳米制造中心不必先装多核处理器。

用退火铜缆连接 **两个 EV 能量输入仓**。实测三台大型柴油发电机各用 4,096 mB 柴油，可先把两座仓分别充到 **4,915,200 EU**。再加前驱液，并给每台发电机补 6,554 mB 柴油，就能做完一批。三台只发 **49,152 EU/t**，缺口由输入仓补。要连续跑，用四台接同一条 EV 线路，实测加工时维持 **65,536 EU/t**；从空仓起每台各备 13,200 mB 柴油可连做两批。这组数字不包括自动补油。

<Recipe id="modern_industrialization_beyond:nano_manufacturing/luv_multicore_processor" />

<Recipe id="modern_industrialization_beyond:precision_manufacturing/vacuum_chamber_module" />
<Recipe id="modern_industrialization_beyond:distillation_tower/high_purity_lithography_cracking" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/graphene_sheet" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/nano_superconductor_wire" />
