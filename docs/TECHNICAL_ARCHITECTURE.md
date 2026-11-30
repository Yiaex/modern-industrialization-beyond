# Modern Industrialization: Beyond (MIB) — 技术实现方案与架构设计文档

> **状态**：代码编写前技术设计评审稿（已基于本机开发环境及 MI `1.21.x` / AE2 `1.21.1` 实际源码完成 100% API 核查）
> **目标平台**：Minecraft `1.21.1` · NeoForge `21.1.x` · Java `21`
> **Mod ID**：`modern_industrialization_beyond`（简称 `MIB`）

---

## 一、项目环境与依赖源码核查报告

### 1.1 本机开发环境实测

| 检查项 | 实测结果 | 适配说明 |
|---|---|---|
| 操作系统 / Shell | Windows / PowerShell | 路径与脚本均需兼容 Windows 与 UTF-8 |
| 默认 PATH Java | OpenJDK 25.0.3 (Zulu 25) | **不可直接用于编译/运行 MC 1.21.1** |
| 已安装 JDK 21 | `C:\Program Files\Java\jdk-21.0.11` 与 `C:\Program Files\Java\latest\jdk-21` | **已就绪**；`build.gradle` 固定 `JavaLanguageVersion.of(21)`，并通过 `org.gradle.java.home` 或 Toolchain 绑定 JDK 21 |
| Git | `git version 2.56.0.windows.4` | 正常可用 |
| 本地 Gradle 缓存 | `net.neoforged:moddev-gradle:2.0.148`、`neoforge:21.1.267`、`neoform:1.21.1-20240808.144430`、`jei:19.25.0.322`、`ae2`（Modrinth 缓存包）、`gradle-9.2.1-bin` | NeoForge 核心运行环境已具备本地缓存，可大幅加速初始化；注意 Gradle 8.10–8.14 或 9.x 需与 ModDevGradle 2.0.x 匹配验证 |
| 拟建项目目录 | `.` | 当前无活动工作区，第一阶段创建后建议设为活动工作区 |

### 1.2 依赖源码获取与版本核查

已拉取并审计以下官方源码仓库：
- **Modern Industrialization (`1.21.x`)**：[gradle.properties](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/gradle.properties)、[build.gradle](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/build.gradle)
  - Minecraft `1.21.1`，NeoForge `21.1.238+`，`GrandPower 3.0.0`（`dev.technici4n:GrandPower:3.0.0`），`GuideME 21.1.19`，`AE2 19.0.12-alpha+`。
  - Modrinth Project ID：`Gov5Dboq`（Maven：`maven.modrinth:modern-industrialization:<version>`）；ModMaven：`https://modmaven.dev`（`dev.technici4n`、`appeng`、`mezz.jei`）。
- **Applied Energistics 2 (`1.21.1`)**：[gradle.properties](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/67d2a9b081e1b464da8431fbfd48b11a7a36eb92/gradle.properties)
  - Minecraft `1.21.1`，NeoForge `21.1.169+`，Maven：`appeng:appliedenergistics2:<19.2.x>`（ModMaven，编译期 `compileOnly` + 开发测试 `localRuntimeOnly`）。

---

## 二、源码级 API 可行性分析（MI 1.21.1 & AE2 1.21.1）

所有接口、类名与行为均已通过源码逐行验证，结论如下：

### 2.1 MI 配方注册与工艺条件系统（✅ 完全可行）
- **已验证源码**：[MachineRecipe.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/recipe/MachineRecipe.java)、[MachineRecipeType.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/recipe/MachineRecipeType.java)、[MachineProcessConditions.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/recipe/condition/MachineProcessConditions.java)
- **关键发现**：
  1. `MachineRecipeType` 同时实现 `RecipeType<MachineRecipe>` 与 `RecipeSerializer<MachineRecipe>`，可直接复用于 MIB 新增机器配方类型（通过 MIB 自己的 `DeferredRegister` 注册），同时 MIB 通用大型机器可直接读取原版 `MIMachineRecipeTypes` 下的全部配方（支持数据包与 KubeJS 改动）。
  2. `MachineProcessConditions.register(ResourceLocation id, MapCodec<T>, StreamCodec<...>)` 为公开注册表！MIB 可原生注册 `min_tier`、`coil_temperature`、`cleanroom_tier`、`required_module` 等工艺条件，直接嵌入标准 MI 配方 JSON 并自动显示在 JEI/EMI/REI 中。
  3. **硬约束**：`MachineRecipe.eu` 与 `duration` 均为 `int`（`ExtraCodecs.POSITIVE_INT`），`getTotalEu()` 返回 `(long) eu * duration`。因此单份配方基础 EU/t 须保持在 `int` 范围内（最高至 T9 仍完全充裕），但批量并行与多线程汇总能耗必须全链路使用带溢出检测的 `long`。

### 2.2 MI 效率积累、超频公式与润滑油机制（✅ 可精确复用并修复原版局限）
- **已验证源码**：[CrafterComponent.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/components/CrafterComponent.java)、[LubricantHelper.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/components/LubricantHelper.java)
- **原版精确公式**（`CrafterComponent.java` L501–514）：
  ```java
  long baseEu = Math.max(behavior.getBaseRecipeEu(), recipeEu);
  long overclockedEu = baseEu + efficiencyTicks * totalEu / (20 * 30); // 每 1 tick 效率增加 totalEu / 600
  long recipeMaxEu = Math.min(totalEu, Math.min(overclockedEu, behavior.getMaxRecipeEu()));
  ```
  - 每完成一次配方加工周期：`efficiencyTicks = Math.min(efficiencyTicks + 1, maxEfficiencyTicks)`。
  - 润滑油（`LubricantHelper`）：每 `25 mB` `MIFluids.LUBRICANT` 提升 `1` `efficiencyTicks`。
- **源码审计发现的 3 个关键问题（决定 MIB 必须自研执行引擎）**：
  1. 原版 `CrafterComponent.readNbt()`（L531–533）**存在 `long` 写入但用 `tag.getInt()` 读取的缺陷**，当高阶配方总能量超出 `2^31 - 1` 时存档重载会截断归零或变负！
  2. 原版 `efficiencyTicks * totalEu` 无溢出保护，T7–T9 超大 `totalEu` 配方存在 `long` 乘法溢出风险。
  3. `AbstractCraftingMultiblockBlockEntity`（L115）强耦合单个 `CrafterComponent` 并在结构不匹配或待机时调用 `crafter.decreaseEfficiencyTicks()`。
- **架构决策**：MIB 大型机器直接继承 `MultiblockMachineBlockEntity`，自研全 `long` 防溢出 `BeyondProcessingEngine`，精确复用原版 `baseEu + floor(efficiencyTicks * totalEu / 600)` 超频数学模型，但在永久工艺记忆模式下**彻底移除效率衰减逻辑**，并按单线程有效运行周期（而非并行倍率）递增 `efficiencyTicks`。

### 2.3 MI 多方块框架、仓室注册与 GUI 扩展（✅ 零 Mixin 可行）
- **已验证源码**：[MultiblockMachineBlockEntity.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/multiblocks/MultiblockMachineBlockEntity.java)、[ShapeMatcher.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/multiblocks/ShapeMatcher.java)、[HatchTypes.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/multiblocks/HatchTypes.java)、[MachineBlockEntity.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/MachineBlockEntity.java)、[MachineBlock.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/MachineBlock.java)
- **关键发现**：
  1. `ShapeMatcher` 已内置 `ChunkEventListeners` 事件监听机制，仅在结构所在方块变更或区块加载/卸载时置 `needsRematch = true`，天然满足“禁止每 tick 全量扫描”的性能要求。
  2. `MultiblockMachineBlockEntity.createShapeMatcher()` 可重写，可返回子类 `ModularShapeMatcher`，在单次 `rematch()` 中收集所有匹配的仓室、外壳等级、并行核心、多核处理器、加热线圈与冷却模块，并保留已有工艺记忆。
  3. `HatchTypes.register(id, description)` 公开可扩展，可直接注册 `me_pattern_hatch`、`lubricant_hatch`、`parallel_core_hatch`、`multicore_processor_hatch`、`module_hatch` 等专属仓室，同时完全兼容原版 MI 物品/流体/能源仓室。
  4. `MachineBlockEntity.createMenu()` 为 `final`，但 `MachineBlock.useWithoutItem()`（L90）直接调用非 `final` 的 `openMenu(ServerPlayer)`！因此 `BeyondMultiblockBlockEntity` 可在完整继承 MI 扳手旋转、模型数据、多方块预览（`ReiMachineRecipes.registerMultiblockShape`）的前提下，优雅打开 MIB 自研的 5 标签页分页工业 GUI（`BeyondMachineMenu`）。

### 2.4 MI 能源等级、电缆与高阶数值边界（✅ 可行，需注意 2 个内部细节）
- **已验证源码**：[CableTier.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/api/energy/CableTier.java)、[EnergyApi.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/api/energy/EnergyApi.java)、[ElectricityNetwork.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/pipes/electricity/ElectricityNetwork.java)、[MIPipes.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/pipes/MIPipes.java)、[MI.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/MI.java)
- **原版 5 个 `CableTier` 实测值**：
  - `LV` = `32` EU/t（maxTransfer `256`）
  - `MV` = `128` EU/t（maxTransfer `1,024`）
  - `HV` = `1,024` EU/t（maxTransfer `8,192`）
  - `EV` = `8,192` EU/t（maxTransfer `65,536`）
  - `SUPERCONDUCTOR`（`SV`，外壳 `QUANTUM_MACHINE_HULL`）= `128,000,000` EU/t（maxTransfer `1,024,000,000`）
- **关键发现与规避**：
  1. **加载时机**：MIB 作为 MI 附属（`ordering = "AFTER"`）在其构造函数中调用 `CableTier.addTier(...)` 注册 `IV`、`LuV`、`ZPM`、`ST`（而 T8 `QT` 直接复用原版 `CableTier.SUPERCONDUCTOR`，保持与原版超导缆、量子外壳、EU P2P 通道 100% 兼容）。因 MI 的 `SingleBlockSpecialMachines.init()` 已先于 MIB 执行，MIB 将在 `modern_industrialization_beyond` 命名空间下独立注册新增 4 阶的线缆（复用 `PipeNetworkType.register` + `MIPipes.INSTANCE.register` + `MIPipes.ELECTRICITY_PIPE_TIER`）、能量输入/输出仓、储能单元与各级变压器，无需 KubeJS。
  2. **外壳资源命名细节**：`new CableTier(...)`（L87）内部会调用 `MachineCasings.create(MI.id(name), shortEnglishName)`，因此 MIB 需为这 4 个自动生成的 `MachineCasing` 在 `assets/modern_industrialization/` 下提供对应外壳模型 JSON 与翻译键（或为 MIB 机器显式指定 `MIBCasings`），防止出现材质缺失。
  3. **长整型溢出安全边界**：MI `ElectricityNetwork` L64 计算 `loadedNodeCount * tier.getMaxTransfer()`，`StorageMachineBlockEntity` 计算 `100_000L * tier.eu`，`EnergyApi.WrappedMIStorage` 乘以 `forgeEnergyPerEu`。将 T9 `ST` 设为 `1,024,000,000` EU/t（1.024G EU/t）时，即使 `100,000` 节电缆或 4x FE 转换也远低于 `Long.MAX_VALUE`（`9.22 × 10^18`）。

### 2.5 AE2 1.21.1 原生样板与合成任务机制（✅ 完全可行）
- **已验证源码**：[ICraftingProvider.java](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/67d2a9b081e1b464da8431fbfd48b11a7a36eb92/src/main/java/appeng/api/networking/crafting/ICraftingProvider.java)、[PatternProviderLogic.java](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/67d2a9b081e1b464da8431fbfd48b11a7a36eb92/src/main/java/appeng/helpers/patternprovider/PatternProviderLogic.java)、[PatternContainer.java](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/67d2a9b081e1b464da8431fbfd48b11a7a36eb92/src/main/java/appeng/helpers/patternprovider/PatternContainer.java)、[AEProcessingPattern.java](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/67d2a9b081e1b464da8431fbfd48b11a7a36eb92/src/main/java/appeng/crafting/pattern/AEProcessingPattern.java)、[CraftingCpuLogic.java](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/67d2a9b081e1b464da8431fbfd48b11a7a36eb92/src/main/java/appeng/crafting/execution/CraftingCpuLogic.java)
- **关键发现**：
  1. **样板管理终端原生支持**：`PatternAccessTermMenu` 通过 `grid.getMachines(PatternContainer.class)` 自动扫描全网所有 `PatternContainer`。只要 `MEPatternHatchBlockEntity` 通过 `GridHelper.createManagedNode` 挂载网络节点并实现 `PatternContainer` + `ICraftingProvider` 服务，即可自动出现在 AE2 样板管理终端中，并按所绑定大型机器名称/图标归类显示（`PatternContainerGroup`）。
  2. **任务推送与精确取消闭环**：AE2 `CraftingCpuLogic.executeCrafting()` 调用 `provider.pushPattern(details, inputHolder)` 返回 `true` 时，CPU 立即扣除原料并将 `expectedOutputs` 记入 `waitingFor`；但**玩家取消合成任务时 AE2 不会回调 provider**，而是直接清空 `waitingFor`。因此 MIB 样板仓收到原料后所有权即刻移交 MIB 事务状态机：
     - 产物完成时通过 `grid.getStorageService().getInventory().insert(key, amount, Actionable.MODULATE, actionSource)` 真实返还（若 CPU 仍在等待，AE2 内部优先级队列会自动截留给 CPU；若已取消，真实产物安全进入 ME 存储；网络满或断网时进入持久化 `PendingReturnBuffer`，由 `IGridTickable` 唤醒续传）。
     - 若玩家在 MIB 机器界面手动取消尚未扣除原料的等待任务，则仅退还该任务在隔离输入池中**尚未被消耗**的原料至 ME 网络，绝不重复返还或刷物。
  3. **概率配方防卡死规则**：AE2 CPU 要求 `expectedOutputs` 全部到位才算完工。因此样板解析器规定：**所有作为 AE2 样板输出声明的物品/流体，必须对应真实 MI 配方中 `probability == 1.0f` 的确定产出**；概率副产物（`< 1.0f`）仍按真实离散概率生成并自动返还 ME 网络，但不允许作为 AE2 样板的承诺输出，彻底避免自动合成永久卡死或伪造期望产量。

---

## 三、核心系统技术实现方案

### 3.1 九阶段科技体系与能源/并行参数规划

> 标有 **`[可调整]`** 的参数均将暴露至服务端配置文件（`modern_industrialization_beyond-server.toml`）或数据驱动注册表中。

| 阶段 | 代号 | 名称 | CableTier 映射 | 单线基础 EU/t `[可调整]` | 网络最大传输 (8x) | 单线程最大并行 `[可调整]` | 最大逻辑线程 `[可调整]` | 理论综合上限 | 核心工业突破 |
|---|---|---|---|---:|---:|---:|---:|---:|---|
| T1 | **LV** | 基础电气时代 | `CableTier.LV` (复用) | `32` | `256` | `2` | `1` | `2` | 电气化、单方块产线、基础电机电路 |
| T2 | **MV** | 高级工业时代 | `CableTier.MV` (复用) | `128` | `1,024` | `4` | `1` | `4` | 石油化工、初级大型多方块、工艺记忆入门、初级 ME 样板仓 |
| T3 | **HV** | 重工业时代 | `CableTier.HV` (复用) | `1,024` | `8,192` | `8` | `1` | `8` | 钛/重工大型化（电解/离心/化反/冶炼/冷冻/固化）、高温线圈 |
| T4 | **EV** | 核工业时代 | `CableTier.EV` (复用) | `8,192` | `65,536` | `16` | `1` | `16` | 钨耐热合金、核裂变、大型蒸馏塔、工业装配流水线（仍严禁多线程） |
| T5 | **IV** | 精密工业时代 | `MIBCableTiers.IV` (新增) | `65,536` | `524,288` | `32` | **`2`** | `64` | **首次解锁多线程**；高纯硅→单晶→晶圆→光刻/刻蚀→微处理器、无尘室 |
| T6 | **LuV** | 纳米工业时代 | `MIBCableTiers.LUV` (新增) | `524,288` | `4,194,304` | `64` | **`4`** | `256` | 石墨烯、碳纳米管、CVD、分子组装、高温超导 |
| T7 | **ZPM** | 聚变工业时代 | `MIBCableTiers.ZPM` (新增) | `8,388,608` | `67,108,864` | `128` | **`8`** | `1,024` | 同位素分离、等离子冶炼/加工、粒子加速器、**分级聚变反应堆（重绑 MI 原版聚变至此阶）** |
| T8 | **QT** | 量子工业时代 | `CableTier.SUPERCONDUCTOR` (复用) | `128,000,000` | `1,024,000,000` | `256` | **`16`** | `4,096` | 量子计算核心、重构 MI 量子装备、高级 UU 物质与大型物质复制工厂 |
| T9 | **ST** | 时空工业时代 | `MIBCableTiers.ST` (新增) | `1,024,000,000` | `8,192,000,000` | `512` | **`32`** | `16,384` | 反物质捕获/反应堆、奇异物质、引力压缩、物质重构、维度资源提取 |

#### 原版 MI 进度防绕过审查表
1. **聚变反应堆（`fusion_reactor` / `fusion_chamber`）**：通过数据包覆盖原版配方，将其前置材料绑定至 LuV/ZPM（纳米超导线圈、中子耐受合金、同位素分离产物），禁止 EV 末期直接跳至聚变。
2. **量子系列（`quantum_circuit` / `quantum_machine_hull` / `quantum_machine_casing` / `quantum_upgrade` / 量子装备 / `replicator`）**：通过数据包重绑至 ZPM 末期→QT 阶段（依赖等离子产出与量子计算核心）。
3. **UU 物质复制限制**：将所有 ST 关键材料、时空稳定合金、反物质容器、高阶多核处理器及工艺记忆芯片写入 `modern_industrialization:replicator_blacklist`（物品与流体双标签），并在 MIB 大型物质复制工厂中额外执行 `TierGateValidator` 拦截。
4. **禁止升级卡绕过**：MIB 大型多方块不接收原版 `UpgradeComponent`（`quantum_upgrade`）突破结构阶段与线程上限；功率/并行/线程严格由实体多方块部件等级决定。

### 3.2 永久工艺记忆系统架构

```mermaid
flowchart TD
    A["实际加工配方请求 (RecipeHolder)"] --> B["提取 RecipeKey = recipeId + RecipeFingerprint"]
    B --> C{"控制器 RecipeMemoryDatabase 查询"}
    C -- "首次遇到" --> D["创建新记录: accumulatedTicks = 0"]
    C -- "已有记录且指纹一致" --> E["恢复 100% accumulatedTicks"]
    C -- "已有记录但配方被修改(指纹失配)" --> F["隔离旧记录并标记失效, 按新配方从 0 起算"]
    D & E & F --> G["计算有效上限: effectiveTicks = min(accumulatedTicks, maxEfficiencyTicks(当前结构功率上限))"]
    G --> H["套用 MI 原版超频公式 (SafeLongMath 防溢出)"]
    H --> I["单批次实际完工后: accumulatedTicks += 1 (绝不乘以并行数)"]
    I --> J["回写控制器数据库 (永久保留, 0 衰减, 全线程共享)"]
```

- **核心不变量**：
  - 归属控制器 BE（`RecipeMemoryDatabase`），所有线程共用读写，切换配方或跨线程执行同一配方 100% 保留。
  - **保存原始积累值** `accumulatedEfficiencyTicks`（不截断旧上限），结构升级提高功率上限后自动发挥历史积累或继续积累至更高上限。
  - **配方内容指纹（`RecipeFingerprint`）**：对 `recipeTypeId + eu + duration + sorted(itemInputs, fluidInputs, itemOutputs, fluidOutputs, conditions)` 计算 64 位确定性哈希。数据包/KubeJS 修改配方内容后，避免错误继承不再适用的旧效率；仅修改 AE2 样板倍数、名称、槽位或重编码不影响 `recipeId` 与 `RecipeFingerprint`，100% 共享同一份记忆。
  - **润滑油联动**：支持专用润滑油输入（或常规流体输入仓中的 `modern_industrialization:lubricant`），每消耗 `25 mB` 润滑油为当前正在实际运行的活跃线程加速 `+1` 效率 tick（仅在实际消耗能量加工时生效，空转/缺料/堵塞不消耗润滑油也不涨效率）。
  - **拆除迁移与防复制** `[可调整]`：默认采用 **“绑定式工业工艺记忆芯片”**——玩家可用空白芯片右键控制器单向导出（导出时清空原控制器记忆，确保全服唯一份），或直接将控制器纳入 `replicator_blacklist` 并在拆除掉落的方块物品 `DataComponent` 中携带单次消费的 `memory_snapshot`（创造中键复制时剥离该组件）。

### 3.3 独立逻辑线程并行与调度架构

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> RESERVING: 调度器分配唯一 recipeId 任务
    RESERVING --> RUNNING: 原子扣除批量原料 (记录批次消耗)
    RESERVING --> IDLE: 原料不足/输出不可预留 (立即释放线程防占坑)
    RUNNING --> PAUSED_NO_POWER: 本 tick 可用功率为 0 (保留进度与效率)
    PAUSED_NO_POWER --> RUNNING: 能源恢复
    RUNNING --> PAUSED_STRUCTURE: 多方块结构破坏/区块卸载 (安全冻结)
    PAUSED_STRUCTURE --> RUNNING: 结构重新匹配成功
    RUNNING --> PRODUCING: usedEnergy >= batchTotalEu
    PRODUCING --> DELIVERING: 一次结算批量真实产物写入 pendingOutputs (持久化)
    DELIVERING --> DELIVERING: 输出仓/ME 空间不足 (暂停交付, 绝不重复生成)
    DELIVERING --> IDLE: pendingOutputs 清空, efficiencyTicks += 1, 触发重调度
```

- **严格执行的核心规则**：
  1. **零 OS 线程**：纯游戏服务端主线程状态机，每台机器最多维护 `maxThreads`（最大 32）个 `LogicalThreadSlot` 实例；即使 `ST` 阶段 32 线程 × 512 并行（理论 16,384），内存中也只有 **32 个活跃 `ProcessingBatch` 对象**。
  2. **独立并行上限**：每个 `LogicalThreadSlot` 独立读取 `effectiveParallelLimit = min(machineTier.maxParallel, parallelCore.maxParallel, userConfig.maxParallel)`；线程 B 的空闲并行不可转移给线程 A。
  3. **配方唯一性锁**：调度器维护 `BiMap<ResourceLocation, Integer> activeRecipeToThread`。若某 `recipeId` 已在线程 `k` 中运行，新提交的同配方任务（无论来自物理输入仓还是多张不同 AE2 样板）必须合并至该配方的 `RecipeTaskQueue`，其余线程仅可拉取**其他不同 `recipeId`** 的任务，无其他配方时保持 `IDLE`。
  4. **单线程与多线程阶段硬锁**：LV–EV 阶段 `machineTier.maxThreads == 1`，在 `StructureCapabilityCalculator` 中强制 `min(tierMaxThreads, processorMaxThreads)`，即使强行安装高阶多核处理器或挂接多个 ME 样板仓，在低阶外壳下也无法突破阶段线程上限。
  5. **公平能源调度算法（`PowerDistributor`）**：
     - 收集所有 `RUNNING` 线程本 tick 的需求功率 `req_i = min(batchMaxEuPerTick_i, remainingBatchEu_i)`（注：批量功率 `batchMaxEuPerTick = SafeLongMath.mulClamped(singleRecipeOverclockedEu, batchParallelCount)`）。
     - 计算本 tick 可用能量上限 `budget = min(structureMaxEuPerTick, availableEnergyInHatches)`。
     - 若 `sum(req_i) <= budget`，全额满足；若 `sum(req_i) > budget`，按比例分配 `alloc_i = floor(budget * req_i / sumReq)`，余数按轮询索引分摊，并严格保证 `sum(alloc_i) <= budget`，再一次性从能源输入仓扣除 `sum(alloc_i)`。电力为 0 时进入 `PAUSED_NO_POWER`，不扣效率、不丢料、不丢进度。
  6. **批量概率与消耗保真（`BinomialSampler`）**：
     - 对于 `probability < 1.0f` 的输入消耗与副产物产出，在 `batchSize = N`（最高 512）时进行真实离散二项分布采样 $X \sim \text{Binomial}(N, p)$（小 $N$ 直接精确伯努利循环，大 $N$ 采用精确二项采样算法，耗时 $O(1)$–$O(\log N)$），确保批量结果严格符合真实概率语义，绝不伪造固定期望值。
  7. **防饥饿重调度策略**：支持 `ROUND_ROBIN`（默认：单批完成后按队列等待年龄重排，避免超大订单独占线程导致小订单饿死或上下游合成死锁）、`HIGHEST_EFFICIENCY`、`SHORTEST_JOB_FIRST`、`FIFO`。

### 3.4 AE2 原生样板自动化架构（可选隔离模块）

```mermaid
sequenceDiagram
    participant CPU as AE2 CraftingCPU
    participant Hatch as MEPatternHatchBlockEntity
    participant Hub as Controller PatternHub
    participant Sched as ThreadScheduler & IsolatedInputPool
    participant Grid as AE2 ME Storage

    CPU->>Hatch: pushPattern(patternDetails, inputHolder)
    Hatch->>Hub: submitPatternTask(resolvedRecipe, patternMultiplier, inputs)
    Hub->>Hub: 校验结构有效 / 科技等级 / 队列缓冲上限
    alt 校验通过且缓冲未满
        Hub->>Sched: 按 recipeId 合并入 RecipeTaskQueue + 写入独立 IsolatedInputPool
        Hub-->>Hatch: accepted = true
        Hatch-->>CPU: return true (原料所有权安全移交 MIB)
    else 缓冲满/条件不符
        Hub-->>Hatch: accepted = false
        Hatch-->>CPU: return false (AE2 CPU 自动回退原料)
    end
    Note over Sched: 调度线程执行批次 (遵守配方唯一性与独立并行上限)
    Sched->>Hatch: enqueueReturn(realOutputs + byproducts)
    Hatch->>Grid: MEStorage.insert(key, amount, MODULATE, actionSource)
    alt 网络满或断开
        Hatch->>Hatch: 保留至持久化 PendingReturnBuffer, IGridTickable 恢复后续传
    end
```

- **物理输入模式与 AE2 模式共存**：
  - 未安装 AE2 或未挂载 ME 样板仓时，机器完全从原版 `ITEM_INPUT`/`FLUID_INPUT` 仓读取原料并输出至 `ITEM_OUTPUT`/`FLUID_OUTPUT` 仓（支持多配方同时放入不同输入仓或锁定槽位触发多线程）。
  - 挂载 1 个或多个 ME 工业样板仓时，AE2 提交的每个任务按 `recipeId` 进入隔离的 `IsolatedInputPool`，与物理仓室及不同配方间完全隔离，防止不同样板原料混用误触发错误配方；产物优先按任务来源交付（AE2 任务产物进 `MEPatternHatch` 返回缓冲回流 ME 网络，物理仓任务产物进物理输出仓）。
- **库存维持（后续拓展，阶段四/五预留接口）**：独立 `StockMaintainController` 仅在存在空闲线程且无待处理 AE2 合成任务时（可配置最高保留线程占比），按低频周期（例如每 40–100 tick）查询 `MEStorage.getAvailableStacks()`，自动生成低优先级 `STOCK_MAINTAIN` 队列任务；一旦有正常 AE2 自动合成任务到达，下一批次即刻抢占让路。

### 3.5 模块化多方块结构设计与通用大型机器规划

#### 通用大型机器复核（避免与原版重复）
对照已审计的 [MultiblockMachines.java](https://github.com/AztechMC/Modern-Industrialization/blob/685edeb4278724127f4fd91629178d53f2f2751a/src/main/java/aztech/modern_industrialization/machines/init/MultiblockMachines.java)：
- 原版 MI **仅存在单方块**、MIB 全新大型化的通用机器（MV/HV）：
  - **MV**：大型粉碎机、大型压缩机、大型组装机（阶段二核心原型）、大型切割机、大型搅拌机
  - **HV**：大型电解机、大型离心机、大型化学反应釜、大型流体固化机（新增专用配方类型或扩展成型配方）
  - **EV**：工业装配流水线（支持复杂多输入高阶装配）
  - **IV–ST 综合制造中心**：精密制造中心（IV）、纳米材料制造中心（LuV）、等离子加工中心（ZPM）、量子制造中心（QT）、时空制造中心（ST）
- 原版 MI **已有初阶多方块**、MIB 提供高阶大型并行/多线程升级版：
  - 大型工业冶炼炉（HV 起，扩展原版 EBF，支持新高温线圈阶梯 + 永久记忆 + 并行/多线程）
  - 大型真空冷冻机（HV 起，扩展原版 Vacuum Freezer）
  - 大型蒸馏塔（EV 起，扩展原版 Distillation Tower，支持大吞吐多液相分馏）
  - 大型聚变反应堆 Mk1–Mk3（ZPM，扩展原版 Fusion Reactor 路线，含启动能量、持续燃料、主动冷却与高能等离子体产出）
  - 大型物质复制工厂（QT，扩展原版 Replicator，支持阶段白/黑名单与防越阶限制）

#### 原位模块化升级机制
大型机器采用统一的**角色化槽位（Modular Slot Roles）**结构定义：
- **外壳（`CASING`）**：必须全机统一同阶工业外壳（支持 MV→ST 9 阶标签替换），决定**机器科技等级上限**与最大允许输入功率。
- **并行核心位（`PARALLEL_CORE`）**：1 个专属结构模块位，替换为 LV–ST 并行核心方块即可原位提升每线程最大并行数（受限于外壳阶段）。
- **多核处理器位（`PROCESSOR`）**：1 个专属结构模块位，IV 起可替换为 IV–ST 多核工业处理器，原位提升逻辑线程数（2→4→8→16→32，受限于外壳阶段）。
- **专用功能位（`SPECIAL_MODULE`）**：按机种可选，如高温加热线圈（冶炼炉）、无尘过滤模块（半导体制造中心）、超导冷却模块（冷冻机/聚变堆）、维度锚定模块（时空制造中心）。
- **通用仓室位（`HATCH`）**：任意替换原版物品/流体/能源输入输出仓、润滑油仓与 ME 工业样板仓。
- **原位升级保证**：玩家用扳手或稿子替换任意模块方块后，控制器仅触发 `ShapeMatcher.rematch()`，结构临时中断期间活跃批次进入 `PAUSED_STRUCTURE`，重新补齐后立即按新结构能力恢复，**工艺记忆 100% 保留**。

### 3.6 大型机器 5 标签页 GUI 与增量/分页同步

- **服务端网络同步原则**：绝不每 tick 全量同步！采用 NeoForge 1.21.1 `CustomPacketPayload` + `StreamCodec`：
  1. **状态页（Tab 0）**：打开菜单时下发一次完整快照，此后每 4 tick（可调）仅在字段发生变化时发送脏字段增量包（概览指标 + 当前视口内线程槽位摘要）。
  2. **工艺记忆页（Tab 1）**：服务端执行搜索关键字过滤、排序（效率/加工量/名称/运行中）与分页（默认每页 16 条），客户端翻页或改变筛选条件时发送 `C2SQueryMemoryPagePacket`，服务端仅回传当前页 DTO（`S2CMemoryPagePacket`）。
  3. **样板页（Tab 2）**：聚合当前多方块挂载的全部 ME 样板仓槽位（若未装 AE2 或未装样板仓则显示未连接提示），支持搜索、查看配方匹配状态（绿勾=有效、黄叹=低阶/缺模块、红叉=无匹配或含概率主输出）及对应历史效率。
  4. **任务队列页（Tab 3）**：分页展示活跃与等待队列、已隔离原料、等待原因枚举（`MISSING_INPUT`、`INSUFFICIENT_POWER`、`OUTPUT_BLOCKED`、`TIER_TOO_LOW`、`CONDITION_FAILED`、`NO_FREE_THREAD`、`RECIPE_ALREADY_ACTIVE`），支持安全取消未开始队列。
  5. **配置页（Tab 4）**：修改用户自定义线程限额、单线程并行限额、功率上限、总开关、红石模式、调度策略、专用配方锁定与库存维持策略（所有数值在服务端强制 `clamp` 至当前结构真实上限）。

---

## 四、项目目录结构设计

项目根目录：`.`

```text
modern_industrialization_beyond/
├── build.gradle
├── settings.gradle
├── gradle.properties
├── gradle/wrapper/
├── src/
│   ├── main/
│   │   ├── java/com/mib/modern_industrialization_beyond/
│   │   │   ├── MIB.java                              # Mod 主入口、总线事件注册、AE2 可选引导
│   │   │   ├── core/                                 # 核心注册表、安全数学、通用工具、DataComponent
│   │   │   │   ├── MIBRegistries.java
│   │   │   │   ├── MIBDataComponents.java
│   │   │   │   ├── MIBCapabilities.java
│   │   │   │   ├── SafeLongMath.java                 # 防溢出 long 加乘、比例分配、饱和转换
│   │   │   │   └── BinomialSampler.java              # 批量概率离散采样器
│   │   │   ├── progression/                          # 九阶段定义、阶段门槛、防绕过校验
│   │   │   │   ├── TechTier.java                     # LV..ST 九阶段枚举与默认参数
│   │   │   │   ├── TierGateValidator.java
│   │   │   │   └── ProgressionRegistry.java
│   │   │   ├── material/                             # 新增工业材料、加工形态、流体与等离子体
│   │   │   │   ├── MIBMaterials.java
│   │   │   │   ├── MIBFluids.java
│   │   │   │   └── MaterialPartSpec.java
│   │   │   ├── recipe/                               # 配方类型、自定义工艺条件、配方指纹与解析缓存
│   │   │   │   ├── MIBRecipeTypes.java
│   │   │   │   ├── RecipeFingerprint.java
│   │   │   │   ├── RecipeLookupCache.java            # 响应 /reload 失效重建
│   │   │   │   └── condition/                        # MinTier / CoilTemp / Cleanroom / Module 条件
│   │   │   ├── energy/                               # 新增 CableTier(IV/LuV/ZPM/ST)、线缆、储能、变压器、能源仓
│   │   │   │   ├── MIBCableTiers.java
│   │   │   │   ├── MIBEnergyPipes.java
│   │   │   │   ├── MIBEnergyHatches.java
│   │   │   │   └── PowerDistributor.java             # 多线程公平功率分配器
│   │   │   ├── machine/                              # 机器注册辅助、基础控制器/仓室基类、冷却/润滑组件
│   │   │   │   ├── MIBMachineRegistration.java
│   │   │   │   ├── BeyondMultiblockBlockEntity.java
│   │   │   │   ├── LubricantConsumerComponent.java
│   │   │   │   └── BeyondMachineMenu.java
│   │   │   ├── multiblock/                           # 模块化结构定义、ModularShapeMatcher、结构能力结算、具体大型机器
│   │   │   │   ├── ModularShapeMatcher.java
│   │   │   │   ├── StructureCapabilities.java
│   │   │   │   ├── MIBHatchTypes.java
│   │   │   │   ├── ModuleBlocks.java                 # 外壳、并行核心、多核处理器、线圈、冷却模块
│   │   │   │   └── machines/                         # LargeAssembler(原型) 及各通用/阶段专属大型机器
│   │   │   ├── processing/                           # 批量配方执行状态机、产物安全交付缓冲
│   │   │   │   ├── BeyondProcessingEngine.java
│   │   │   │   ├── ProcessingBatch.java
│   │   │   │   ├── BatchState.java
│   │   │   │   ├── PendingOutputBuffer.java
│   │   │   │   └── InventoryBatchAccessor.java       # 兼容 NeoForge int 限制的安全分批读写
│   │   │   ├── memory/                               # 永久工艺记忆数据库、持久化、记忆芯片迁移
│   │   │   │   ├── RecipeMemoryDatabase.java
│   │   │   │   ├── RecipeMemoryEntry.java
│   │   │   │   ├── EfficiencyCalculator.java         # 精确复用 MI 超频公式 (long 防溢出)
│   │   │   │   └── ProcessMemoryChipItem.java
│   │   │   ├── scheduler/                            # 独立逻辑线程槽、配方唯一性锁、任务队列、隔离原料池
│   │   │   │   ├── LogicalThreadSlot.java
│   │   │   │   ├── ThreadScheduler.java
│   │   │   │   ├── RecipeTaskQueue.java
│   │   │   │   ├── IsolatedInputPool.java
│   │   │   │   └── SchedulingPolicy.java
│   │   │   ├── integration/
│   │   │   │   ├── IPatternBridge.java               # 核心侧无 AE2 依赖抽象接口
│   │   │   │   ├── ae2/                              # 严格隔离：仅在 ae2 加载时触达
│   │   │   │   │   ├── MIBAE2Bootstrap.java
│   │   │   │   │   ├── MEPatternHatchBlockEntity.java
│   │   │   │   │   ├── PatternRecipeResolver.java
│   │   │   │   │   ├── PendingMEReturnBuffer.java
│   │   │   │   │   └── StockMaintainController.java
│   │   │   │   └── viewer/                           # JEI/EMI/REI 配方分类与多方块预览注册
│   │   │   ├── network/                              # NeoForge CustomPacketPayload 增量与分页协议
│   │   │   ├── config/                               # MIBServerConfig / MIBStartupConfig
│   │   │   └── datagen/                              # 方块/物品/模型/语言/标签/配方/黑名单数据生成
│   │   ├── resources/
│   │   │   ├── META-INF/neoforge.mods.toml
│   │   │   ├── assets/modern_industrialization_beyond/
│   │   │   └── data/
│   │   │       ├── modern_industrialization_beyond/
│   │   │       └── modern_industrialization/         # 原版高阶配方重绑与 replicator_blacklist 标签
│   ├── client/                                       # 客户端 GUI、5 标签页界面、线程/分页组件、模型渲染
│   │   └── java/com/mib/modern_industrialization_beyond/client/
│   │       ├── MIBClient.java
│   │       ├── screen/BeyondMachineScreen.java
│   │       └── screen/tabs/                          # StatusTab / MemoryTab / PatternTab / QueueTab / ConfigTab
│   └── test/                                         # JUnit 5 纯逻辑单元测试 + NeoForge GameTests
│       └── java/com/mib/modern_industrialization_beyond/
│           ├── unit/                                 # 数学防溢出、效率积累、唯一性锁、调度、事务状态机测试
│           └── gametest/                             # 端到端世界测试（对应 23 条验收标准）
```

---

## 五、核心类职责与交互关系

```mermaid
classDiagram
    class BeyondMultiblockBlockEntity {
        +RecipeMemoryDatabase memoryDb
        +ThreadScheduler scheduler
        +BeyondProcessingEngine engine
        +StructureCapabilities structureCaps
        +MachineUserConfig userConfig
        +tick()
        +onRematch(ShapeMatcher)
        +openMenu(ServerPlayer)
    }
    class RecipeMemoryDatabase {
        -Map~ResourceLocation, RecipeMemoryEntry~ entries
        +getOrCreate(RecipeHolder) RecipeMemoryEntry
        +recordCompletedBatch(RecipeHolder, int craftedOps)
        +validateAgainstFingerprint(RecipeHolder)
        +queryPage(filter, sort, page, pageSize)
    }
    class ThreadScheduler {
        -LogicalThreadSlot[] threads
        -BiMap~ResourceLocation, Integer~ activeRecipeToThread
        -Map~ResourceLocation, RecipeTaskQueue~ queues
        +enqueueTask(TaskRequest) boolean
        +scheduleIdleThreads(StructureCapabilities, MachineUserConfig)
        +releaseThread(int slotIndex)
    }
    class LogicalThreadSlot {
        +int index
        +ProcessingBatch activeBatch
        +BatchState state
        +long lastTickPower
        +int lastKnownEfficiencyTicks
    }
    class BeyondProcessingEngine {
        +PowerDistributor powerDistributor
        +tickAllThreads(Level, StructureCapabilities, EnergyPool)
        +handleStructureBroken()
        +handleChunkUnload()
    }
    class MEPatternHatchBlockEntity {
        +IManagedGridNode mainNode
        +AppEngInternalInventory patternInv
        +PendingMEReturnBuffer returnBuffer
        +pushPattern(IPatternDetails, KeyCounter[]) boolean
        +getTerminalGroup() PatternContainerGroup
    }

    BeyondMultiblockBlockEntity *-- RecipeMemoryDatabase
    BeyondMultiblockBlockEntity *-- ThreadScheduler
    BeyondMultiblockBlockEntity *-- BeyondProcessingEngine
    ThreadScheduler *-- LogicalThreadSlot
    BeyondProcessingEngine ..> RecipeMemoryDatabase : reads/updates 100% memory
    BeyondProcessingEngine ..> ThreadScheduler : drives batches
    MEPatternHatchBlockEntity ..> ThreadScheduler : submits isolated tasks
```

---

## 六、潜在兼容性问题与应对策略

| 编号 | 潜在风险 / 兼容性问题 | 触发原因（源码实测） | MIB 防护方案 |
|---|---|---|---|
| C1 | **Gradle/JDK 版本冲突** | 本机默认 `java` 为 JDK 25，MC 1.21.1 要求 JDK 21 | 在 `build.gradle` 显式配置 Java 21 Toolchain 并在构建命令中锁定 `JAVA_HOME=C:\Program Files\Java\jdk-21.0.11` |
| C2 | **MI `CrafterComponent` NBT 截断与溢出** | 原版 `CrafterComponent.readNbt()` 用 `getInt()` 读能量，且 `efficiencyTicks * totalEu` 无溢出检查 | MIB 大型机器不复用 `CrafterComponent`，自研全 `long` 序列化与 `SafeLongMath` |
| C3 | **自定义 `CableTier` 冲突（其他 MI 附属/KubeJS）** | `CableTier.addTier()` 会校验 `name`、`eu` 与 `itemKey` 唯一性，重复即抛 `IllegalArgumentException` | MIB 新增 4 阶的 EU/t 与 `name` 可通过 Startup Config 调整；启动时检测已有 tiers 并输出清晰诊断日志 |
| C4 | **自定义 `CableTier` 自动外壳路径** | `new CableTier(...)` 固定创建 `MI.id(name)` 的 `MachineCasing` | MIB 资源包补全对应 `modern_industrialization` 命名空间下的 4 阶外壳模型与翻译，且大型控制器显式使用 `MIBCasings` |
| C5 | **数据包 / KubeJS 热重载 (`/reload`)** | 配方可能被修改、删除或替换输入输出 | 监听 `OnDatapackSyncEvent` / `RecipesUpdatedEvent` 失效 `RecipeLookupCache` 与 `PatternRecipeResolver` 缓存；运行时通过 `RecipeFingerprint` 校验记忆兼容性，已被删除的活跃批次安全中止并按状态退还/保留产物 |
| C6 | **未安装 AE2 时的类加载崩溃** | 任何被核心类直接 `import` 或方法签名引用的 `appeng.*` 都会导致 `NoClassDefFoundError` | 仅通过 `ModList.get().isLoaded("ae2")` 反射/延迟委托进入 `integration.ae2.MIBAE2Bootstrap`，核心逻辑零引用 `appeng.*`，并在测试阶段单独运行“无 AE2 环境启动与验收测试” |
| C7 | **NeoForge `IItemHandler`/`IFluidHandler` 的 `int` 数量限制** | 高并行（512×）批次总物品/流体量可能超过单次 `int` 传参或单槽堆叠上限 | `InventoryBatchAccessor` 使用 `long` 内部计数并分批切片（每片 `<= Integer.MAX_VALUE` / `maxStackSize`）与外部仓室交互，禁止强制 `(int)` 截断 |
| C8 | **JEI / EMI / REI 配方与多方块预览** | 三大查看器接口不同 | 复用 MI 的 `ReiMachineRecipes.registerCategory` / `registerMultiblockShape` 抽象层（MI 已内置对 EMI/JEI/REI 的统一适配），并补充自定义工艺条件描述 |
| C9 | **多方块跨区块加载/卸载与服务器异常崩溃** | 仓室或控制器分处不同区块时半加载导致误判或丢物 | `ShapeMatcher` 监听全部跨越区块；任意关联区块卸载时机器安全冻结在 `PAUSED_STRUCTURE`（保留已消耗批次与未交付产物）；所有状态变更调用 `setChanged()` 确保随区块落盘 |

---

## 七、暂未确定参数的初步方案（`[可调整]` 汇总）

在正式进入第一阶段编码前，以下 6 项核心数值与规则已设定合理默认值，您可按需修改或直接沿用：

1. **新增 4 阶 `CableTier` 电压数值** `[可调整]`：
   - 推荐默认：`IV = 65,536`、`LuV = 524,288`、`ZPM = 8,388,608`、`QT = 128,000,000`（复用原版 `SUPERCONDUCTOR`）、`ST = 1,024,000,000` EU/t。
2. **各阶段单线程并行与线程上限** `[可调整]`：
   - 推荐沿用需求文档表：`LV(2/1)`、`MV(4/1)`、`HV(8/1)`、`EV(16/1)`、`IV(32/2)`、`LuV(64/4)`、`ZPM(128/8)`、`QT(256/16)`、`ST(512/32)`，支持服务端配置覆写。
3. **控制器拆除后的工艺记忆迁移方式** `[可调整]`：
   - 推荐方案：**双向保护机制**——(a) 控制器加入 `replicator_blacklist`，挖掘掉落时将工艺记忆封装为单次消费的 `DataComponent`（放置后恢复，创造模式中键复制剥离）；(b) 提供专用**工业工艺记忆芯片**支持跨控制器单向提取转移（提取同时清空源控制器），彻底杜绝复制。
4. **大型机器自动润滑油消耗规则** `[可调整]`：
   - 推荐默认：沿用原版 `25 mB = +1 efficiencyTick` 基准；若流体输入仓/润滑油仓存在润滑油且某线程正在有效加工，每 tick 至多按配置速率（默认每线程每 20 tick 抽吸 `25 mB` 额外 +1 效率 tick，加速而不替代实际加工）消耗，可由玩家在配置页开关。
5. **ME 工业样板仓分级容量与任务缓冲上限** `[可调整]`：
   - 推荐默认：MV 初级（18 样板槽 / 单仓 32 队列）、EV 高级（36 槽 / 128 队列）、IV 精密（54 槽 / 256 队列）、ZPM 量子（72 槽 / 1024 队列）；增加样板仓仅扩展样板与缓冲容量，绝不增加线程或并行上限。
6. **物理仓室多线程触发机制（无 AE2 场景）** `[可调整]`：
   - 推荐默认：IV 及以上无 AE2 运行时，机器支持从多个输入仓（不同物品/流体组合）同时识别多个**互不重叠且不同 `recipeId`** 的配方并分配至空闲线程；当存在重叠歧义时仅优先匹配已锁定槽位或等待玩家配置隔离仓。

---

## 八、分阶段开发与验收任务清单

| 阶段 | 阶段目标 | 核心交付物 | 覆盖的强制验收标准（编号） | 编译与验证门槛 |
|---|---|---|---|---|
| **阶段一** | 基础架构与依赖贯通 | NeoForge 1.21.1 工程、MI 强制依赖、AE2 可选依赖、`TechTier` 9 阶定义、`MIBCableTiers`、`SafeLongMath`、`RecipeFingerprint`、`MIBRegistries` | #19、#20 | `./gradlew compileJava test` 全绿；无 AE2 / 有 AE2 双模式可正常启动服务端 |
| **阶段二** | 大型机器核心原型（大型工业组装机） | `BeyondMultiblockBlockEntity`、`ModularShapeMatcher`、`BeyondProcessingEngine`（单线程批量并行）、`RecipeMemoryDatabase`（100% 永久保留、原位升级不丢失）、润滑油联动、基础多标签 GUI | #1、#3、#12、#13、#16、#17、#22 | 单元测试 + GameTest 验证效率与原版一致、重启恢复、结构破坏安全暂停 |
| **阶段三** | 独立逻辑多线程系统 | `LogicalThreadSlot`、`ThreadScheduler`、配方唯一性锁、共享工艺库、`PowerDistributor`、阶段线程硬锁（LV–EV=1，IV+=2..32）、并行核心与多核处理器独立升级 | #2、#5、#6、#7、#8、#9、#11、#18、#23 | JUnit + GameTest 覆盖全部 9 项多线程与能耗约束（含 ST 32×512 对象数断言） |
| **阶段四** | AE2 原生自动化联动 | `integration.ae2` 隔离层、`MEPatternHatchBlockEntity`（`ICraftingProvider` + `PatternContainer`）、`PatternRecipeResolver`、同配方合流、`IsolatedInputPool`、`PendingMEReturnBuffer`、样板/队列 GUI 页 | #4、#10、#14、#15、#20 | 有 AE2 端到端 GameTest（重编码共享记忆、取消防刷、断网续传）+ 无 AE2 启动回归测试 |
| **阶段五** | 通用大型机器矩阵 | 复用于 MV–EV 全部通用大型机器（粉碎/压缩/切割/搅拌/电解/离心/化反/流体固化/真空冷冻/工业冶炼炉/大型蒸馏塔/工业装配流水线）与模块化外观差异 | 复用框架全量回归 | 全部通用机器结构匹配、配方执行、JEI/EMI/REI 预览验证 |
| **阶段六** | 九阶段科技流程与内容拓展 | IV（半导体/光刻/无尘室）、LuV（纳米/CVD/分子组装）、ZPM（同位素/等离子/分级聚变）、QT（量子重构/大型物质复制）、ST（反物质/引力/物质重构/维度提取）、新增材料/流体/能源设备及原版高阶配方重绑 | #21 | 完整科技树连通性验证、原版防越阶与 `replicator_blacklist` 自动化测试 |
| **阶段七** | 美术资源、本地化、兼容与压力测试 | 9 阶统一视觉风格贴图/模型、中英语言文件、5 标签页 GUI 精修、JEI/EMI/KubeJS 兼容验证、32×512 多机高负载 TPS 压力测试、存档迁移与发布包构建 | **全部 23 项强制验收标准** | `./gradlew check build` + 压力测试报告 + 可运行发布 Jar |

---

> 请审阅以上技术架构与第 7 节的 **`[可调整]`** 参数方案。如无异议（或提出调整意见），我将立即进入 **第一阶段：基础架构**，在 `.` 初始化可实际编译运行的 NeoForge 1.21.1 工程并完成首轮验证。
