# Modern Industrialization: Beyond `0.2.2-alpha` 专项变更与验收报告

## 一、核心问题根因与修复总结

### 1. P0-1：ME 工业样板仓 GUI 空白与 AE2 自动化闭环
- **根因**：`MEPatternHatchBlockEntity` 继承自 MI `HatchBlockEntity` 且返回 `MIInventory.EMPTY`，未重写 `openMenu(ServerPlayer)`，右键时直接打开了 MI 默认空界面。
- **修复与新增实现**：
  - [MEPatternHatchBlockEntity.java](../../src/main/java/com/mib/modern_industrialization_beyond/integration/ae2/MEPatternHatchBlockEntity.java)：重写 `openMenu`、持久化槽位禁用集合 `disabledSlots`、实现 `toggleSlotEnabled` / `movePatternSlot` / `upsertStockRuleFromSlot` / `toggleStockRuleByIndex` / `removeStockRuleByIndex` / `forceRefreshAndFlush`，并在 `refreshPatterns` 与 `pushPattern` 中严格校验禁用状态、科技等级与工艺条件。
  - [MEPatternHatchMenu.java](../../src/main/java/com/mib/modern_industrialization_beyond/integration/ae2/MEPatternHatchMenu.java) 与 [MEPatternHatchScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/ae2/MEPatternHatchScreen.java)：固定槽位索引 + 18 槽分页（支持 18/36/54/72 槽）、编码样板过滤器、Shift 快捷存取、右侧三子标签（配方检视器 / 独立逻辑线程 / AE2 网络与库存维持）。
  - [PatternHatchSnapshot.java](../../src/main/java/com/mib/modern_industrialization_beyond/integration/ae2/PatternHatchSnapshot.java)、[S2CPatternHatchSyncPacket.java](../../src/main/java/com/mib/modern_industrialization_beyond/integration/ae2/S2CPatternHatchSyncPacket.java)、[C2SPatternHatchActionPacket.java](../../src/main/java/com/mib/modern_industrialization_beyond/integration/ae2/C2SPatternHatchActionPacket.java)、[MIBAE2ClientBootstrap.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/ae2/MIBAE2ClientBootstrap.java)：严格隔离于可选 AE2 包内，未安装 AE2 时零类加载。

### 2. P0-2：工程终端创造模式直接建造与安全保护
- **根因**：点击地面时锚点仅上移 1 格，导致 `minY = -1` 的 v2 机器底层直接与地面碰撞被跳过；且缺少空间冲突与箱子/外部机器保护，建造完成后未立即 `relinkNow()`。
- **修复与增强**：
  - [IndustrialEngineeringTerminalItem.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/IndustrialEngineeringTerminalItem.java)：依据 `variant.minY()` / `variant.maxY()` 自动计算贴地放置锚点，使底层完整落于点击表面之上。
  - [ConstructionTaskManager.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/ConstructionTaskManager.java)：新增建造前空间冲突检测与容器/外部机器/其他多方块保护；创造模式显式跳过材料扣减并单次直建至多 1024 方块立即成型；调用 `BeyondMultiblockBlockEntity.relinkNow()` 立即同步朝向并成组。
  - [TerminalConfigData.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/TerminalConfigData.java) 与 [EngineeringTerminalScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/EngineeringTerminalScreen.java)：新增朝向覆盖、特殊功能模块等级选择、结构尺寸与方块数摘要及创造模式免耗徽标。

### 3. P0-3：可选 JEI 多方块结构分类（`MIB 多方块结构`）
- [MIBJeiPlugin.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBJeiPlugin.java)、[MIBMultiblockJeiCategory.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiCategory.java)、[MIBMultiblockJeiRecipe.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiRecipe.java)：完全隔离在 `client.integration.jei`，动态读取 `UnifiedStructureRegistry.allMibDefinitions()` 全部 24 座机器，支持交互式 3D 拖拽旋转、滚轮缩放、Y 层切片、单层/累积、变体与等级切换、全屏 3D 跳转以及可点击 BOM 配方查询。

### 4. P0-4：4 座选矿大型多方块与多路线矿物加工闭环
- 在复用 MI 既有机器的前提下，新增：
  1. `large_industrial_sifter`（大型工业筛分机，LV，5×4×5，`sifter_mesh_tier`）
  2. `large_industrial_ore_washer`（大型工业洗矿机，MV，5×4×5，`washing_tier`）
  3. `large_industrial_flotation_cell`（大型工业浮选磁选厂，HV，7×5×5，`flotation_tier`）
  4. `large_industrial_filter_press`（大型工业压滤浸出中心，EV，7×5×5，`filtration_pressure`）
- 新增 10 种选矿中间矿粉（洗选矿粉 / 高品位精矿粉 / 可回收尾矿粉）、2 种选矿流体（工业浮选药剂 / 选矿工艺废水）、37 条完整多路线与闭环回收配方，以及 8 页双语 GuideME 百科页面。

### 5. P1-1：12×12 可视化矿脉探测地图 GUI
- [VeinMapSnapshot.java](../../src/main/java/com/mib/modern_industrialization_beyond/prospecting/VeinMapSnapshot.java)、[VeinMapScanner.java](../../src/main/java/com/mib/modern_industrialization_beyond/prospecting/VeinMapScanner.java)、[VeinMapScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/VeinMapScreen.java) 及三枚同步包（`S2COpenVeinMapPacket`、`C2SRequestVeinMapPacket`、`C2SSaveVeinSurveyPacket`）：
  - 默认 `12×12` 网格（每格 4×4 方块 = 48×48 区域），清晰标注 3×3 区块界线、玩家位置与北向指针。
  - 独立矿物配色 + 几何图纹符号 + 图例 + 富集热点金紫高亮 + 悬停详表 + 动态 Y 层切片/垂直投影 + 多级缩放 + 地下流体状态 + 刷新探测与一键保存勘探报告。
  - 严格未加载区块检查（`hasChunk`），未加载区块标记 `CELL_UNKNOWN`，绝不强制加载区块；服务端严格执行 T1–T4 探测精度门控。

---

## 二、实测验收矩阵

| 测试套件 | 运行命令 | 结果 | 关键实测指标 |
|---|---|---|---|
| **JUnit 5 + 客户端编译 + 打包** | `.\gradlew.bat check build --no-daemon` | **43 / 43 PASS** | 999/999 中英 1:1 键对齐；0 越界 `appeng.*`/`mezz.jei.*` 导入；24 座机器独立机制全覆盖 |
| **GameTest（全栈 AE2 + JEI）** | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=true -Pmib_runtime_jei=true --no-daemon` | **61 / 61 PASS** | 5,141 配方 **0 解析报错**；GuideME 100 页 **0 错误**；4×ST 0.030 ms/t；100 机运行 0.066 ms/t |
| **GameTest（隔离 无 AE2 / 无 JEI）** | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=false -Pmib_runtime_jei=false --no-daemon` | **52 / 52 PASS** | 4,445 配方 **0 解析报错**；4 次矿脉图扫描共 3.65 ms；远端未加载区块 0 强加载且 144/144 `UNKNOWN` |

---

## 三、本地客户端视觉抽检步骤（无头 CLI 边界说明）

由于本环境为无头 CLI，无法直接截取 OpenGL 客户端窗口图像。请在本地执行以下命令进行实机界面抽检：

```powershell
.\gradlew.bat runClient -Pmib_runtime_ae2=true -Pmib_runtime_jei=true
```

进入创造测试存档后依次核验：
1. **矿脉地图**：手持任一勘探工具（T1–T4）右键，检查 `12×12` 网格、3×3 区块边界、Y 层切换、缩放、矿物图纹与悬停详表。
2. **ME 样板仓 GUI**：将 MV/IV ME 工业样板仓接入大型工业组装机与 AE2 网络，右键打开确认 18 槽分页、放入编码样板、启停/排序、配方检视器、线程页与库存维持页均正常渲染和联动。
3. **工程终端创造直建**：手持工业工程终端，右键打开界面选定 `BUILD` 模式、目标机器（如大型工业冶炼炉 EV + 3600K 线圈），右键空旷地面确认机器落于地表之上且立即成型；在占地内放一个箱子再次右键，确认拒绝建造并保护箱子不被覆盖。
4. **JEI 多方块结构**：按 `R` / `U` 查询任意 MIB 控制器，进入 `MIB 多方块结构` 分类测试 3D 拖拽旋转、滚轮缩放、Y 层切片、变体/等级切换及点击底部 BOM 材料跳转配方。
5. **GuideME 指南**：打开 MI 指南或执行 `/mib_audit_guideme`，确认 100 页 0 错误且 4 座新选矿机器与新矿脉地图说明完整显示。
