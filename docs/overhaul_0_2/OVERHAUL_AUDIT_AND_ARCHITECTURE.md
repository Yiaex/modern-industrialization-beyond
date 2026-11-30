# Modern Industrialization: Beyond — 0.2.0-alpha 工业革新版审计与技术架构总方案

> **当前基线**：`0.1.2-alpha`（JUnit 33/33、AE2 GameTest 34/34、无 AE2 GameTest 29/29、23/23 核心验收全绿）
> **目标版本**：`0.2.0-alpha — Industrial Overhaul`
> **核心铁律**：100% 保留现有九阶段硬门控、永久工艺记忆（100% 保留 + 指纹校验 + 防复制迁移）、LV–EV 严禁多线程、IV–ST 独立逻辑线程（最大 32 槽位、独立并行不借用、同配方唯一性锁）、64 位 `long` 安全数学、AE2 严格隔离、中英双语自动切换。

---

## 一、现有项目审计报告（0.1.2-alpha 基线核查）

### 1.1 已稳定核心系统（严禁破坏/回退）
- **核心与数学**：`SafeLongMath`、`BinomialSampler`、`MIBDataComponents`、`MIBRegistries`
- **科技与能源**：`TechTier`（LV–ST 9 阶枚举与默认并行/线程参数）、`TierGateValidator`、`MIBCableTiers`（IV/LuV/ZPM/ST + QT 复用超导）、`PowerDistributor`、`MIBEnergyHatches`
- **永久记忆与执行引擎**：`RecipeMemoryDatabase`、`RecipeMemoryEntry`、`MemorySnapshotData`、`ProcessMemoryChipItem`、`EfficiencyCalculator`、`BeyondProcessingEngine`、`ProcessingBatch`、`PendingOutputBuffer`、`InventoryBatchAccessor`、`LubricantConsumerComponent`
- **独立逻辑多线程调度**：`ThreadScheduler`、`LogicalThreadSlot`、`RecipeTaskQueue`、`IsolatedInputPool`、`SchedulingPolicy`
- **AE2 隔离模块**：`IPatternBridge`、`MIBAE2Bootstrap`、`MIBAE2Hatches`、`MEPatternHatchBlockEntity`、`PatternRecipeResolver`、`PendingMEReturnBuffer`、`StockMaintainController`
- **测试基线**：`src/test/`（10 个单元测试类，33 测试）+ 5 个实机 GameTest 类（含 AE2 34 个 / 无 AE2 29 个）。

### 1.2 核实后的现有 20 座大型机器注册 ID 清单（严禁删除或改 ID）
1. `large_industrial_assembler`（MV，现 3×3×3）
2. `large_industrial_macerator`（MV，现 3×3×3）
3. `large_industrial_compressor`（MV，现 3×3×3）
4. `large_industrial_cutting_machine`（MV，现 3×3×3）
5. `large_industrial_mixer`（MV，现 3×3×3）
6. `large_industrial_electrolyzer`（HV，现 3×4×3）
7. `large_industrial_centrifuge`（HV，现 3×4×3）
8. `large_industrial_chemical_reactor`（HV，现 3×4×3）
9. `large_fluid_solidifier`（HV，现 3×4×3）
10. `large_industrial_blast_furnace`（HV，现 3×4×3 + 线圈环）
11. `large_vacuum_freezer`（HV，现 3×4×3 + 冷却环）
12. `large_distillation_tower`（EV，现 3×5×3）
13. `industrial_assembly_line`（EV，现 5×3×3）
14. `precision_manufacturing_center`（IV，现 3×4×3 + 无尘环）
15. `nano_manufacturing_center`（LuV，现 3×4×3）
16. `plasma_processing_center`（ZPM，现 3×4×3 + 线圈环）
17. `large_fusion_reactor`（ZPM，现 3×4×3 + 冷却环）
18. `quantum_manufacturing_center`（QT，现 5×3×3）
19. `large_matter_replicator`（QT，现 3×4×3）
20. `spacetime_manufacturing_center`（ST，现 3×4×3 + 维度锚定环）

### 1.3 已识别的 10 项核心短板（本轮 0.2.0 重点攻坚）
1. 原版 MI 蒸汽→EV 工业流程改动过浅，缺乏跨产线深度互依。
2. 20 座大型机器仅共用 5 种简单立方体模板（3×3×3 / 3×4×3 / 3×5×3 / 5×3×3），缺乏工业建筑轮廓与专属结构功能属性。
3. 缺少统一多方块结构定义层，导致验证、预览、投影、材料统计与施工无法同源复用。
4. 缺少交互式 3D 预览、世界内分状态全息投影与精确定位错误诊断。
5. 缺少手持式**工业工程终端**（多来源取材建造、补全、修复、安全拆除、批量升级、旧存档迁移、蓝图）。
6. 20 个控制器贴图采用同一底板+单一色块，辨识度不足。
7. 大量控制器、模块、能源仓、样板仓与高阶门槛材料缺少默认 + Shift 详细动态 Tooltip。
8. GuideME 任务书目前仅 26 份双语简介页，不足以承担完整蒸汽→ST 流程教学与百科查询。
9. `StockMaintainController` 仅有底层雏形，尚未接入玩家配置界面、事件驱动低频巡检与同配方防死锁合流。
10. 缺乏大规模多机（100 机待机/加工）及工程终端分批施工/拆除专项性能基准。

---

## 二、20 座大型机器建筑重构与专属属性清单（v2 结构）

> 所有 20 座机器保留原始注册 ID，结构版本号升至 **v2**（同时保留 **v1** 兼容识别，进入待迁移状态并保留 100% 工艺记忆与数据，见第六节旧存档迁移方案）。
> 新增工业建筑与功能结构方块：`industrial_glass`（强化工业玻璃观察窗）、`structural_frame`（重型工业承重框架）、`precision_conveyor_frame`（精密导轨/输送框架）、`grinding_gearbox`（重载研磨齿轮箱）、`hydraulic_press_cylinder`（液压加压缸）、`electrode_array`（工业电极阵列）、`centrifuge_rotor_casing`（离心转子外壳）、`reaction_vessel_glass`（耐压反应釜视窗）、`vacuum_chamber_module`（高真空舱模块）、`magnetic_confinement_coil`（磁约束线圈）、`quantum_compute_matrix`（量子计算矩阵块）。

| # | 注册 ID | v2 包围尺寸 (宽×高×深) | 差异化工业建筑特征 | 专属结构属性 | 绑定配方工艺条件 |
|---|---|---:|---|---|---|
| 1 | `large_industrial_assembler` | **5×4×5** | 开放龙门框架、两侧工业观察窗、顶部机械臂跨梁、内置并行/处理器芯柱 | `assemblyPrecision` (装配精度 1–3) | `assembly_precision` |
| 2 | `large_industrial_macerator` | **5×4×5** | 阶梯漏斗顶进料口、双侧重型齿轮箱外露、底部排料基座 | `grindingTier` (研磨等级 1–3) | `grinding_tier` |
| 3 | `large_industrial_compressor` | **5×5×5** | 四角承重立柱、顶部液压加压缸体、中部透明压力视窗 | `pressureTier` (工作压力 1–3) | `pressure_tier` |
| 4 | `large_industrial_cutting_machine` | **5×4×5** | 长条导轨工作台、顶部精密加工横梁、侧面切割视窗 | `cuttingPrecision` (切割精度 1–3) | `cutting_precision` |
| 5 | `large_industrial_mixer` | **5×5×5** | 十字支撑腿、中部八角/玻璃搅拌反应筒、中心垂直搅拌轴 | `pressureTier` (搅拌混合等级 1–2) | `pressure_tier` |
| 6 | `large_industrial_electrolyzer` | **5×4×5** | 双排电极阵列外露、透明电解液槽、顶部汇流排 | `electrodeTier` (电极导电等级 1–3) | `electrode_tier` |
| 7 | `large_industrial_centrifuge` | **5×5×5** | 十字对称切角圆筒外框、内置离心转子核心、顶底轴承座 | `rotorSpeedTier` (转速等级 1–3) | `rotor_tier` |
| 8 | `large_industrial_chemical_reactor` | **5×6×5** | 底层管路底座、双层高压反应釜玻璃筒、四柱承重骨架与顶盖 | `pressureTier` (高压耐腐蚀 1–3) | `pressure_tier` |
| 9 | `large_fluid_solidifier` | **5×4×5** | 阶梯浇铸平台、顶部冷却导流罩、观察窗模具槽 | `coolingLevel` (冷却固化等级 1–2) | `cooling_level` |
| 10 | `large_industrial_blast_furnace` | **5×6×5** | 重型炉底、双层耐高温线圈环、切角承重柱、顶部烟道排气口 | `coilTemperatureK` (1800K–9000K) | `coil_temperature` |
| 11 | `large_vacuum_freezer` | **5×5×5** | 隔热底盘、冰蓝冷却模块环、高真空透明舱、顶置冷媒管架 | `coolingLevel` + `vacuumTier` | `cooling_level` |
| 12 | `large_distillation_tower` | **5×(5/7/9/11)×5** | **可变高度**切角圆塔（支持 1–4 级分馏塔节扩展）、透明液相观测带 | `towerHeight` (塔节 1–4 级) | `tower_height` |
| 13 | `industrial_assembly_line` | **(5/7/9/11)×4×5** | **可变长度**连续龙门装配流水线（支持 1–4 级工位延伸）、全景观察窗与精密导轨 | `assemblyStations` (工位 1–4 级) | `assembly_stations` |
| 14 | `precision_manufacturing_center` | **7×5×7** | 洁净室双区大厅、四面无尘过滤墙、透明光刻室与精密工作台 | `cleanroomLevel` (1–3) | `cleanroom_level` |
| 15 | `nano_manufacturing_center` | **7×6×7** | 切角八边形真空分子反应室、双层真空舱模块、中央纳米阵列柱 | `vacuumTier` (1–3) | `vacuum_tier` |
| 16 | `plasma_processing_center` | **7×6×7** | 磁约束高能反应腔、双层 5400K/9000K 线圈与耐热玻璃观察带 | `coilTemperatureK` + `magneticConfinement` | `coil_temperature`, `magnetic_confinement` |
| 17 | `large_fusion_reactor` | **11×5×11** | **托卡马克环形聚变结构**（中空大圆环、磁约束线圈环、极低温冷却环、中心观测空腔） | `magneticConfinement` + `coolingLevel` | `magnetic_confinement`, `cooling_level` |
| 18 | `quantum_manufacturing_center` | **7×7×7** | 阶梯量子计算矩阵阵列、中央悬浮玻璃量子舱、四向能源导柱 | `quantumComputeTier` (1–3) | `quantum_compute_tier` |
| 19 | `large_matter_replicator` | **7×6×7** | 双层 UU 约束环、中央透明物质重构舱、外置能量稳定框架 | `quantumComputeTier` + 黑名单强校验 | `quantum_compute_tier` |
| 20 | `spacetime_manufacturing_center` | **11×9×11** | **三层正交时空约束环 + 悬浮维度锚定核心**、开放式空间框架与全景玻璃穹顶 | `dimensionalAnchorLevel` (1–3) | `dimensional_anchor` |

> 注：以上尺寸均为外接包围盒，内部大量留空并采用玻璃/框架/开放式机械结构，单机方块数高效克制（MV 约 55–80 块，EV–IV 约 110–180 块，ZPM/ST 巨构约 240–380 块），兼顾视觉震撼与服务器 TPS！

---

## 三、统一多方块结构框架与多方块显示 2.0 技术方案

### 3.1 单一事实来源（`com.mib.modern_industrialization_beyond.structure.*`）
- `StructureSlotRole`：枚举 `CONTROLLER`, `CASING`, `PARALLEL_CORE`, `PROCESSOR`, `SPECIAL_MODULE`, `HATCH`, `GLASS`, `FRAME`, `MECHANICAL`, `REQUIRED_AIR`, `ANY`。
- `StructureCell`：记录 `(BlockPos relativePos, StructureSlotRole role, Predicate<BlockState>, Supplier<List<Block>> allowedPreviewBlocks, @Nullable HatchFlags hatchFlags, boolean requiredAir)`。
- `StructureVariant`：支持尺寸变体（如蒸馏塔高度 5/7/9/11、装配流水线长度 5/7/9/11）与结构版本（`v1` 旧版 / `v2` 新版）。
- `UnifiedMultiblockDefinition`：统一结构体，**一次定义，自动派生全部 10 个消费方**：
  1. `toMIShapeTemplate()` → 直接生成 MI `ShapeTemplate`（零重复手写）。
  2. `StructureDiagnostics.scan(level, origin, facing, variant)` → 返回精确逐格错误列表（坐标、状态 `CORRECT / MISSING / WRONG_BLOCK / WRONG_TIER / WRONG_ORIENTATION / OPTIONAL_MODULE / AIR_BLOCKED`、实际方块、允许方块列表、中文/英文原因）。
  3. `MaterialCalculator.calculate(definition, variant, targetTier, worldScan)` → 统计总需求、已放置、剩余缺失与可替换候选。
  4. `VanillaMIMultiblockAdapter` → 扫描 `ReiMachineRecipes.multiblockShapes` 将全部 MI 原版多方块（焦炉、EBF、真空冷冻、蒸馏塔、核反应堆、聚变堆、热交换器、爆破压缩机、油井、采石场等）及第三方 MI 附属自动适配为 `UnifiedMultiblockDefinition`！

### 3.2 多方块显示系统 2.0（`src/client/.../client/structure/`）
1. **交互式 GUI 三维结构预览（`MultiblockPreviewScreen`）**：
   - 使用 Minecraft 真实 `BlockRenderDispatcher` + `PoseStack` + `MultiBufferSource` 渲染真实方块模型与贴图（绝不用纯色方块替代）。
   - 支持鼠标左键拖动 360° 水平/垂直旋转、滚轮缩放、右键平移、重置视角、逐层切片（单层/累积层）、隐藏外壳透视内部模块、高亮指定方块类型、切换合法变体/尺寸/外壳等级、完整材料清单面板与错误诊断列表。
2. **世界内多方块全息投影（`WorldHologramRenderer` + `HologramState`）**：
   - 注册于 NeoForge `RenderLevelStageEvent`（`AFTER_TRANSLUCENT_BLOCKS`），纯客户端批量渲染（零实体创建、距离裁剪 + 视锥裁剪）。
   - 5 种状态分类（颜色 + 线框形态双重区分，兼顾色盲可读性）：
     - 正确（绿色淡框，可一键隐藏）
     - 缺失（蓝色半透明真实方块幽灵预览）
     - 错误方块（红色加粗脉冲线框 + X 标记）
     - 朝向/等级错误（黄色线框）
     - 可选功能模块/仓室位（紫色虚线框）
   - 支持完整投影、逐层投影、仅显示缺失/错误、调整透明度、调整朝向、锁定世界锚点与随时关闭。

---

## 四、工业工程终端（Industrial Engineering Terminal）技术方案

### 4.1 物品与分级解锁
- `industrial_engineering_terminal`（LV/MV 前期即可合成的基础便携工程工具），支持右键打开工程控制界面、Shift+滚轮或快捷键切换 **9 大模式**：
  `PREVIEW`（预览）、`SCAN`（扫描诊断）、`BUILD`（一键建造）、`COMPLETE`（补全缺失）、`REPAIR`（修复错误）、`DISMANTLE`（安全拆除）、`UPGRADE`（批量升级）、`MIGRATE`（v1→v2 旧存档迁移）、`BLUEPRINT`（蓝图管理）。
- 配套物品 `industrial_blueprint`（工业蓝图），仅存储纯结构方案（机器 ID、版本、变体、尺寸、朝向、外壳/模块等级与仓室布局），**严禁存储工艺记忆、库存、流体、能源、AE2 样板或网络凭证**。

### 4.2 多来源材料提取器（`IMaterialSource` 抽象链）
- 默认优先级：`玩家物品栏` → `玩家背包（通用 IItemHandler + Sophisticated Backpacks 等安全适配，最大递归深度 2，跳过装备/带记忆芯片/带重要 NBT 物品）` → `AE2 绑定 ME 网络`。
- **AE2 无线绑定（严格隔离在 `integration/ae2/TerminalAE2Bridge.java`）**：
  - 通过 `GridLinkables.register(...)` 原生支持在 AE2 无线访问点中绑定终端；
  - 每次提取/返还均在服务端验证 `IWirelessAccessPoint.isActive()`、玩家维度与实际无线覆盖范围（支持跨同网任意活跃无线接入点）、网格供电状态与真实库存，严禁绕过 AE2 安全与范围限制；未安装 AE2 时自动禁用 ME 来源，其余 8 项功能 100% 正常。

### 4.3 服务端权威分批施工引擎（`ConstructionTaskManager` — `SavedData` 持久化）
- 每 tick 严格限速（默认最多放置/拆除 `8` 方块/tick，可配置），带时间预算，支持暂停/继续/取消。
- **建造安全**：先校验玩家距离（≤32 格）、NeoForge `BlockEvent.EntityPlaceEvent` 领地权限、目标格空气/可替换性，再原子 `SIMULATE` → `EXTRACT` → 放置；放置失败立刻回退至源存储或持久化 `PendingReturnCache`（绝不吞物、绝不刷物）。
- **拆除安全**：仅拆除属于目标控制器结构的方块（自动避开外围管道/AE 线缆/被其他控制器共享的方块），触发 `BlockEvent.BreakEvent` 领地权限校验；若目标机器正在加工且无法安全挂起则拒绝拆除并提示原因；带数据的控制器/样板仓走原生 `getDrops` 单次消费快照与返还逻辑，严禁复制工艺记忆；目标存储满仓时立即暂停拆除并缓存余量。

---

## 五、美术资源重构清单（控制器差异化 + 功能模块 + 动态状态）

- **20 座大型控制器全面重绘**（每台独立 16×16 正面功能面板 + 差异化侧面/顶部 + 运行态 `_front_active.png` 发光/运行指示）：
  - 不再使用统一单色块模板，按功能分别绘制：双辊齿轮（粉碎）、液压压头与警示条（压缩）、双关节机械臂（组装）、旋转锯片导轨（切割）、涡轮搅拌视窗（搅拌）、电极排（电解）、环形转子（离心）、压力表烧瓶管路（化工）、浇铸模槽（固化）、炽红炉门（冶炼）、冰蓝冷媒管（冷冻）、分馏塔视窗（蒸馏）、连续龙门轨道（流水线）、晶圆光刻镜头（精密）、六角真空分子舱（纳米）、紫红磁约束弧（等离子）、托卡马克环（聚变）、量子栅格核心（量子）、UU 物质射线室（复制）、时空嵌套环核心（时空）。
- **新增 11 种专用建筑与功能方块贴图/模型**（工业玻璃透明渲染层、重型框架、研磨齿轮箱、液压缸、电极阵列、离心转子壳、耐压玻璃、真空舱、磁约束线圈、量子矩阵、精密导轨）。
- **既有模块与工具重绘**：9 阶并行核心（随等级演化散热片与算力环）、5 阶多核处理器（2/4/8/16/32 核心矩阵密度递进）、工艺记忆芯片、4 阶 ME 样板仓（MI 工业壳 + 浅蓝网络总线纹理，不抄袭 AE2 原资产）、工业工程终端与工业蓝图物品图标。
- **客户端性能与配置**：提供 `MIBClientConfig` 允许开关动态运行状态渲染效果；运行态通过 `MachineModelClientData.active` / 方块状态切换，零额外独立方块实体开销。

---

## 六、旧存档迁移方案（0.1.x v1 → 0.2.0 v2）

1. **双版本结构识别**：每台 `BeyondMultiblockBlockEntity` 持久化保存 `mib_structure_version`（旧存档默认为 `1`，新放置默认为 `2`）。
2. **无损兼容状态**：旧存档加载后，原 v1（3×3×3 / 3×4×3 / 3×5×3 / 5×3×3）机器仍可被识别为 `LEGACY_V1` 状态——**所有永久工艺记忆、内部物品、流体、已完成/暂存产物与已安装模块 100% 完整保留，绝不自动销毁或清空**。
3. **两步平滑迁移**：
   - 玩家既可手动按新版全息投影改建结构（完成后控制器自动升级为 `v2` 并继承全部工艺记忆），
   - 也可使用 **工业工程终端「迁移模式」**：终端自动对比 v1 与 v2 差异，安全回收多余旧方块、补齐新结构所需材料，保留控制器原位（不拆不刷，记忆零丢失）并在完成后切换至 `v2`。

---

## 七、8 阶段实施路线与验收清单

| 阶段 | 对应目标 | 核心验收标准 |
|---|---|---|
| **阶段 1（已完成）** | 审计 + 10 项架构与配方依赖设计文档 | `docs/overhaul_0_2/` 两份完整文档落地，核对全部 20 座机器与上游 API |
| **阶段 2** | 统一多方块结构框架 + MI 原版适配器 | `UnifiedMultiblockDefinition`、`StructureDiagnostics`、`MaterialCalculator`、`VanillaMIMultiblockAdapter` 单元测试 + GameTest 全绿 |
| **阶段 3** | 20 座大型机器 v2 建筑重构 + 11 种建筑方块 + 专属属性 + 美术重绘 + v1/v2 迁移 | 20 座机器全部脱离普通立方体，全部专属工艺条件生效，旧 v1 存档兼容迁移无记忆丢失，全新差异化贴图与激活态落地 |
| **阶段 4** | 多方块显示 2.0（GUI 3D 真实模型预览 + 世界内 5 状态全息投影）+ 工业工程终端 9 模式 | 物品栏/背包/AE2 多来源取材、分批建造/补全/修复/安全拆除/升级/迁移/蓝图 + 权限/防复制/断网安全全部通过实机 GameTest |
| **阶段 5** | 青铜蒸汽 → ST 九阶段全流程工业与配方深度重构 | 蒸汽→ST 多产线互依闭环、无循环依赖、无原版跳阶漏洞、全物品生存可达审计测试通过 |
| **阶段 6** | GuideME 任务书 2.0（10 大板块完整中英双语教程）+ 动态 Shift Tooltip + GUI 2.0 | 覆盖蒸汽+9 阶段详尽教程、20 座机器独立百科、故障排查、动态参数 Tooltip、0 失效链接/引用自动校验 |
| **阶段 7** | 智能 ME 库存维持系统 + 多能源仓平衡 + 高级资源工业衔接 | 玩家可配置库存维持（低频事件检查、让路正常合成、同配方合流防死锁）、多能源仓防低阶堆叠绕过校验 |
| **阶段 8** | 全量回归、大规模性能测试与 `0.2.0-alpha` 发布验收 | 原有 23 项 + 新增 0.2.0 全量验收标准全绿、100 机待机/运行与多机建造性能报告输出、`0.2.0-alpha` JAR 发布 |
