---
navigation:
  title: "ST 时空工业奇点"
  icon: "modern_industrialization_beyond:spacetime_manufacturing_center"
  parent: modern_industrialization:beyond_progression.md
  position: 8
---

# T9：ST 时空工业时代（32 独立线程 × 512 并行 = 16,384 并发！）
<GameScene zoom="1.0" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:spacetime_manufacturing_center" />
</GameScene>

- 建造宏伟的 **11×9×11 三环正交浑天仪时空制造中心**（`维度锚定 >= 1` + `量子算力 = 3` + `磁约束 = 3`）。
- 合成 **反物质约束单元**、**奇异物质核心**、**时空稳定合金板**、**液态反物质** 与 **时空通量**。
- 最终锻造 **ST 并行核心（512）** 与 **ST 多核处理器（32 独立逻辑线程）**，以每 tick 不足 1ms 的批量调度开销达成 16,384 并发终极毕业！

## 搭第一台 ST 整机，并接入时空电网

ST 机器框架、ST 能量输入仓、时空控制器和维度锚都能在 QT 阶段制造。正式浑天仪结构上要**另装 6 个锚**，控制器配方还会吃掉 **2 个锚**。含维度碎晶粉的配方每批做两个锚，只需 QT 制造中心；用 ST 框架制造单个锚的另一条路也保留。

在没有时空稳定合金板时，可以先用 1 个 ST 机器框架、4 个致密 UU 晶体和 4 块抗中子合金板做 **16 个 ST 起步外壳**，旧合金配方保留。机器外壳是搭多方块的方块，机器框架是小机器的升压件，也用于配方。

接线顺序：**超导线缆 → QT 至 ST 升压变压器 → 时空线缆 → ST 能量输入仓**。用扳手把标记的输出面转向时空线缆，其余面接原版超导线缆，输入与输出只能接各自电压的线路。变压器只升压，**不会增加发电量**。实测由四台原版氦等离子涡轮提供 4,194,304 EU/t，也能慢速做标称 134,217,728 和 268,435,456 EU/t 的 ST 配方，总耗不变。这不等同于有同档持续满负载电源。

时空合成先设单并行，给液态反物质和时空通量各装一个输出仓。跑 4 批可收集足够的合金、奇异物质核心、约束单元及通量，再做 **ST 并行核心**和 **ST 多核处理器**并装回整机。512 并行是每线程上限，32 是线程上限；实际吞吐还取决于配方和供电。

<Recipe id="modern_industrialization_beyond:crafting/st_industrial_casing_bootstrap" />
<Recipe id="modern_industrialization_beyond:crafting/qt_st_transformer" />
<Recipe id="modern_industrialization_beyond:crafting/spacetime_cable" />
<Recipe id="modern_industrialization_beyond:spacetime_manufacturing/spacetime_synthesis" />
