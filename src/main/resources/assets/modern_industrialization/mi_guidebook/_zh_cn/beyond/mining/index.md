---
navigation:
  title: "工业矿脉与地质资源"
  icon: "modern_industrialization_beyond:industrial_geological_analyzer"
  position: 7
---

# 工业矿脉与全新地质资源体系

现代工业化：超越全面重构了原版与 MI 的零散矿物生成，建立以 **3×3 区块（48×48 方块）为固定生成单元** 的确定性大型工业矿脉体系，并与青铜蒸汽至 ST 的十一阶段工业产线深度绑定。

<GameScene zoom="2.2" interactive={true} fullWidth={true}>
    <Block id="minecraft:deepslate" x="0" y="0" z="0" />
    <Block id="modern_industrialization_beyond:deepslate_spodumene_ore" x="1" y="0" z="0" />
    <Block id="modern_industrialization_beyond:deepslate_spodumene_ore" x="2" y="0" z="0" />
    <Block id="modern_industrialization:deepslate_bauxite_ore" x="0" y="0" z="1" />
    <Block id="modern_industrialization_beyond:deepslate_spodumene_ore" x="1" y="0" z="1" />
    <Block id="modern_industrialization:quartz_ore" x="2" y="0" z="1" />
    <Block id="modern_industrialization_beyond:deepslate_spodumene_ore" x="1" y="1" z="0" />
    <Block id="modern_industrialization:deepslate_tin_ore" x="2" y="1" z="1" />
    <Block id="modern_industrialization_beyond:deepslate_bastnasite_ore" x="0" y="1" z="1" />
    <Block id="modern_industrialization_beyond:deepslate_coltan_ore" x="1" y="1" z="1" />
</GameScene>

## 核心地质原理
- **3×3 区块矿脉单元（48×48 格）**：每 9 个对齐区块共享同一份由世界种子、维度和向下取整区域坐标确定的矿脉与地下流体定义（负坐标完全一致，且不受区块加载顺序影响）。
- **不规则多团块矿体**：每座矿脉由 3–6 个倾角椭球矿体团块与三维噪声边界构成，核心富集主矿、边缘伴生次矿与副矿，并镶嵌小型高品位稀有富集核。
- **双层级小大协同工业生态**：前期利用 **7 台单方块小型选矿设备（LV–HV）**快速建起分散式矿物产线；中期升级至 **大型模块化多方块工厂（HV–ST）**承担海量主干产能；后期通过单方块升级模块让小型设备常驻**矿脉前哨预处理、药剂辅助补给与废水尾矿闭环回收**。
- **旧存档安全保护**：绝不自动破坏旧档区块。管理员可在 `modern_industrialization_beyond-common.toml` 中手动开启 `enableRetrogenCommand = true` 并执行 `/mib_retrogen <区域半径>`。

## 本章目录
1. [18 座工业矿脉地质图鉴（主世界 / 下界 / 末地）](vein_atlas.md)
2. [四阶工业勘探工具、勘探报告与深层矿脉开采](prospecting_and_drilling.md)
3. [11 种新增工业矿物与完整加工精炼产线](ore_processing_chains.md)
4. [地下流体储层与深层钻井精炼体系](underground_fluids.md)
5. [七台小型单方块选矿设备与后期升级模块](small_mineral_machines.md)
6. [三阶段工业园区规划：小型前哨与大型主厂协同](industrial_park_layouts.md)
