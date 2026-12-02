---
navigation:
  title: "大型模块化机器矩阵"
  icon: "modern_industrialization_beyond:large_industrial_assembler"
  position: 210
  parent: modern_industrialization:midgame.md
item_ids:
  - modern_industrialization_beyond:large_industrial_assembler
  - modern_industrialization_beyond:large_industrial_blast_furnace
  - modern_industrialization_beyond:industrial_assembly_line
---

# 大型模块化机器矩阵（MV–EV）

进入 **MV（高级工业时代）** 后，你可以开始建造 **现代工业化：超越** 的模块化大型多方块机器，彻底告别满屋子铺满单方块机器的卡顿布局！

## 五大结构槽位角色
所有 MIB 大型机器均遵循统一的模块化角色槽位设计，支持**原位升级且 100% 保留工艺记忆**：
1. **统一机器外壳（CASING）**：采用 MIB 独立的 **9 阶工业机器外壳（LV–ST 工业机器外壳）** 作为多方块主体外表面（与小机器用来升压的机器框架、用于换外观的外观框架分开），支持 47 态无缝连接纹理并决定机器电压上限与功率上限；历史存档中用作结构的旧版机器框架仍保持无损兼容。
2. **机器框架骨架（FRAME）与观察窗（GLASS）**：重型工业承重框架、精密传送带框架与工业/反应釜玻璃承担边角骨架、承重支撑和透明观察窗角色，与机器外壳衔接处自动生成法兰与金属窗框过渡材质。
3. **并行核心位（PARALLEL_CORE）**：安装 `LV–ST 工业并行核心`，决定单线程最大并行数（受限于外壳阶段）。
4. **多核处理器位（PROCESSOR）**：位于控制器正后方，LV–EV 放置同阶外壳保持单线程；**IV 起**可原位替换为 `IV–ST 工业多核处理器`，解锁 2→4→8→16→32 独立逻辑线程。
5. **专用功能位（SPECIAL_MODULE）与通用仓室（HATCH）**：按机种安装加热线圈、冷却模块、无尘过滤模块或维度锚定模块，仓室位可安装 MI/MIB 各类输入输出仓与可选 **ME 工业样板仓**（成型后自动继承所属机器外壳材质）。

## 核心代表机器预览

### 大型工业组装机（MV 起）
<GameScene zoom="2" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:large_industrial_assembler" />
</GameScene>

<Recipe id="modern_industrialization_beyond:crafting/large_industrial_assembler" />

### 工业装配流水线（EV 起，通往 IV 时代的桥梁）
<GameScene zoom="1.5" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:industrial_assembly_line" />
</GameScene>

<Recipe id="modern_industrialization_beyond:crafting/industrial_assembly_line" />

MV–EV 完整矩阵还包括：大型粉碎机、大型压缩机、大型切割机、大型搅拌机、大型电解机、大型离心机、大型化学反应釜、大型流体固化机、大型工业冶炼炉（支持铜镍/康泰尔/镍铬/超合金/等离子线圈阶梯）、大型真空冷冻机与大型蒸馏塔。
