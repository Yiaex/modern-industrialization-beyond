# Modern Industrialization: Beyond — 0.2.4-alpha UI、三维交互与 MI 原生机器体系验收报告

- **当前版本**：`0.2.4-alpha`（Interactive 3D Block Picking, Real Structure Replacement Inspector & MI Native Single-Block Machine Architecture）
- **实测运行环境**：Minecraft `1.21.1` / NeoForge `21.1.267`（要求 `[21.1.238,)`）/ Java 21 / Modern Industrialization `2.5.13` / GuideME `21.1.22` / 可选 AE2 `19.2.20` / 可选 JEI `19.25.0.322`
- **构建产物**：
  - modern_industrialization_beyond-0.2.4-alpha.jar（1,606,688 bytes）
  - modern_industrialization_beyond-0.2.4-alpha-sources.jar（997,843 bytes）

---

## 一、四大核心目标完成与实测状态总表

> **诚实分级标准**：严格区分「已完成并经过实机服务端自动化验收（GameTestServer + JUnit 5）」与「已完成客户端渲染/交互代码与编译验证，但因无头 CLI 环境无法启动 OpenGL 窗口截图而待本地目视抽检」。

| 模块 | 实现内容与代码入口 | 自动化实机验证状态 | 客户端 OpenGL 视觉状态 |
|---|---|---|---|
| **P0：三维预览扩展 & 包围盒自适应** | JEI 画布由 `176×174`（视口 `168×84`）扩大至 **`264×212`**（视口 **`164×132`**，高度放大 1.57×）；全屏 [MultiblockPreviewScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/MultiblockPreviewScreen.java) 最大化中央视口；[Multiblock3DRenderer.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/Multiblock3DRenderer.java) 改用**旋转后 8 顶点精确投影包围盒**计算缩放（约占可用宽高 **82%–84%**，适配 3×3×3 至 11×9×11+，不裁切）；切换 Y 层严格保留用户手动缩放 | 客户端全量编译通过、核心逻辑接入统一注册表 | 待本地 `runClient` 实机截图确认 |
| **P1：真 3D 射线方块拾取 & 真实结构替换查询 & BOM↔3D 双向联动** | 1. `Multiblock3DRenderer.pickBlock` 使用与渲染完全相同的 `ModelView` 逆矩阵进行**正交 3D 射线—AABB Slab 相交检测**（支持旋转/缩放/平移/分层/透视/真实 VoxelShape 与前后遮挡）；<br>2. [StructureReplacementResolver.java](../../src/main/java/com/mib/modern_industrialization_beyond/structure/StructureReplacementResolver.java) 直接读取 `UnifiedMultiblockDefinition` / `StructureCell` / MI `SimpleMember.matchesState` / `HatchFlags` / `BuiltInRegistries.BLOCK`，零手工维护假列表：列出全部合法替代外壳/线圈/核心/处理器/真实功能仓，严格固定方块明确标示「不可替换」；<br>3. 右侧双标签面板（BOM / 替换详情）：点击 3D 方块高亮轮廓+微透覆层并分页展示候选方块网格（右键候选方块直达 JEI 合成）；点击 BOM 材料行高亮全部匹配坐标、自动切层并支持 `<` / `>` 逐个跳转 | **GameTest `small_07` 实机通过**：验证高炉控制器严格不可替换、加热线圈匹配 ≥5 种真实 ≥1800K 线圈、外壳位解析出全部外壳+真实功能仓、ST 11×9×11 反向 BOM 定位 ≥20 个外壳坐标且固定玻璃不可替换 | 3D 射线点击与线框高亮待本地 `runClient` 实机目视抽检 |
| **P2：工具栏全量审计（零静态假按钮）** | 1. 清理 [MIBJeiPlugin.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBJeiPlugin.java) 左侧催化剂栏：从 25 个重复机器图标精简为仅保留「工程终端 + 蓝图」（所有 24 台控制器继续通过 `setRecipe` `OUTPUT` + 隐藏 `CATALYST` 完整支持 `R`/`U` 反查）；<br>2. JEI 底部工具栏 **13 枚全功能按钮**（`Y-`/`Y+`/`All|1L`/`V1/2`/`Tier`/`XR`/`3D`/`⟲`/`⟳`/`Z-`/`Z+`/`Reset`/`Clr`）+ 右侧标签/分页/跳转按钮，每枚具备正常/悬停/按下/禁用状态、点击音效与完整双语 Tooltip；<br>3. 全屏预览左侧竖向工具栏全部 9 组按钮均具实时禁用态与 Tooltip | 全量编译通过、全部本地化键 `1,118` 组 **1:1 对齐零缺键** | 待本地 `runClient` 逐项点击抽检 |
| **P3：全面恢复 MI 原生单方块机器 GUI & 底层框架** | 彻底删除旧版自定义深色单方块 GUI（`SmallMineralMachineBlockEntity` / `Menu` / `Screen` / `Snapshot` / `SyncPacket`）。以 **`small_filter_press` 为试点并推广至全部 7 台小型机**：<br>1. 继承 MI 原生 `ElectricCraftingMachineBlockEntity`（复用 MI 原生 `MachineScreen` 钢制 UI、能源条、进度条、效率条、`SlotPanel` 红石/外壳/升级/超频槽、`AutoExtract`、槽位锁定、Shift 快捷转移、桶交互、扳手朝向与输出面）；<br>2. 新增原生 MI `GuiComponentServer` + `GuiComponentClient`（[SmallMineralTelemetryGuiComponent.java](../../src/main/java/com/mib/modern_industrialization_beyond/smallmachine/SmallMineralTelemetryGuiComponent.java) / [SmallMineralTelemetryGuiClient.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/SmallMineralTelemetryGuiClient.java)）在原生钢制界面中渲染每台机器专属运行状态条与左侧专精升级槽；<br>3. 全部 7 台小型机模型迁移至 MI 原生 `"loader": "modern_industrialization:machine"` 并注册原生 JEI 进度条点击区域 | **GameTest `small_01`–`small_06` 实机全部通过**：验证全部 7 台均 `instanceof ElectricCraftingMachineBlockEntity`、打开原生 `MachineMenuServer`、四类原生 Capability、7 条选矿产线跑通（含 `small_filter_press` 试点）、`banRecipe` 拦截 EV 配方、MI 原生 `AutoExtract` 推物至相邻箱子、NBT 延迟重载续算与全部 7 个 JEI 点击区 | 原生 MI 钢制界面与遥测条待本地 `runClient` 目视抽检 |

---

## 二、工具栏全量审计清单（零静态假按钮）

### 2.1 JEI「MIB 多方块结构」面板工具栏（[MIBMultiblockJeiCategory.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiCategory.java)）

| 按钮 | 位置 | 真实功能与代码入口 | 禁用条件 | Tooltip 键 |
|---|---|---|---|---|
| `Y-` | Row 1 (`4,157`) | `recipe.stepLayer(-1)` 向下切层（保留手动缩放） | `sliceMaxY <= minY` | `jei...multiblock.btn_y_down` |
| `Y+` | Row 1 (`23,157`) | `recipe.stepLayer(1)` 向上切层（保留手动缩放） | `sliceMaxY >= maxY` | `jei...multiblock.btn_y_up` |
| `All / 1L` | Row 1 (`42,157`) | `recipe.toggleSingleLayer()` 切换单层/累积显示 | 无（高亮激活态） | `jei...multiblock.btn_layer_mode` |
| `V1/2` | Row 1 (`66,157`) | `recipe.cycleVariant()` 切换结构尺寸/版本变体并重算视角 | 单变体结构禁用 | `jei...multiblock.btn_variant` |
| `Tier` | Row 1 (`93,157`) | `recipe.cycleTier()` 切换 `minTier..ST` 预览外壳并实时重算 BOM | 无 | `jei...multiblock.btn_tier` |
| `XR` | Row 1 (`120,157`) | `recipe.toggleHideCasings()` 透视隐藏外壳查看内部核心/线圈 | 无（高亮激活态） | `jei...multiblock.btn_xray` |
| `3D` | Row 1 (`147,157`) | 打开全屏可交互 `MultiblockPreviewScreen` | 无 | `jei...multiblock.btn_fullscreen` |
| `⟲` / `⟳` | Row 2 (`4,173` / `29,173`) | `recipe.rotate(±24f, 0)` 左右旋转 | 无 | `jei...multiblock.btn_rot_left/right` |
| `Z-` / `Z+` | Row 2 (`54,173` / `79,173`) | `recipe.adjustZoom(±1.4f)` 缩小/放大 | 无 | `jei...multiblock.btn_zoom_out/in` |
| `Reset` | Row 2 (`104,173`) | `recipe.resetCamera()` 重置角度、82% 自适应缩放、透视与分层 | 无 | `jei...multiblock.btn_reset` |
| `Clr` | Row 2 (`140,173`) | `recipe.clearAllSelection()` 清除选中方块与 BOM 高亮 | 无选中项时禁用 | `jei...multiblock.btn_clear` |
| `BOM / Inspect` 标签 & `<` `>` 翻页/跳转 | 右侧面板 (`171,22`) | 切换实时材料清单与方块替换详情、BOM 匹配逐个跳转、候选块翻页、右键候选块开 JEI | 首页/末页禁用翻页 | 实时 Tooltip |
| 左侧 JEI 催化剂栏 | JEI 左侧外沿 | 仅保留 `工业工程终端` 与 `工业蓝图`（清除原 24 个冗余机器图标） | 无 | JEI 原生物品 Tooltip |

### 2.2 全屏 3D 预览工作台左侧竖向工具栏（[MultiblockPreviewScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/MultiblockPreviewScreen.java)）
全部 9 排按钮（`Variant`、`Tier`、`Y-/Y+/1L|All`、`X-Ray`、`Role Filter`、`⟲/⟳/Z-/Z+`、`Reset/Clear`、`Project Hologram`、`Back`）均为真实 `Button` Widget，均绑定真实逻辑、动态禁用态与双语 Tooltip。

---

## 三、大型机器基础机制重复度审计（P3-6）

已检查 [BeyondMultiblockBlockEntity.java](../../src/main/java/com/mib/modern_industrialization_beyond/machine/BeyondMultiblockBlockEntity.java) 与 MI 原生 `AbstractCraftingMultiblockBlockEntity`：
- **已复用 MI 原生底座**：直接继承 MI `MultiblockMachineBlockEntity`，复用 MI `ShapeMatcher`、`MultiblockInventoryComponent`、`EnergyComponent`、`RedstoneControlComponent`、`IsActiveComponent`、`OrientationComponent`、`MachineBlock` 与 `MachineBakedModel`。
- **必须保留 MIB 扩展的部分**：MIB 大型机器核心机制包含**永久工艺记忆（`RecipeMemoryDatabase`）**、**IV+ 独立逻辑多线程（`BeyondProcessingEngine` / 1..32 `LogicalThreadSlot`）**、**多 `MachineRecipeType` 支持**与 **5 页签专属控制界面（`BeyondMachineScreen`）**，MI 原生单线程 `CrafterComponent` 无法承载这些核心机制，因此大型机维持现有继承 MI 底座 + MIB 扩展引擎的架构，符合「保留核心机制且仅专用大机界面独立」的原则。

---

## 四、实机自动化测试结果（P4）

| 验证项目 | 实测命令与结果 |
|---|---|
| **JUnit 5 单元测试 + 双端编译 + `0.2.4-alpha` 打包** | `.\gradlew.bat check build --no-daemon --console=plain`：**43 / 43 通过**，0 失败 |
| **实机 `GameTestServer`（`AE2=true, JEI=true`）** | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=true -Pmib_runtime_jei=true`：**68 / 68 通过**（加载 **5,177** 条配方、**0 解析报错**、**0 ERROR**，耗时 6.494 s） |
| **实机 `GameTestServer`（`AE2=false, JEI=false` 隔离）** | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=false -Pmib_runtime_jei=false`：**59 / 59 通过**（加载 **4,481** 条配方、**0 解析报错**、**0 ERROR**，耗时 6.117 s） |
| **GuideME 2.0 真实 AST / 谓词全量审计** | **104 页（52 EN / 52 ZH）**、**110 处 `<Recipe>`**、**68 处 `<MultiblockShape>`**、**192 处链接**，**0 错误** |
| **双语本地化键 1:1 校验** | `en_us.json` / `zh_cn.json` 共 **1,118** 组键 **1:1 完全一致**（缺失 0） |

---

## 五、本地客户端实机目视抽检与截图清单

因本无头 CLI 环境无法启动 OpenGL 图形客户端截取实机画面，建议在本地执行：
```powershell
.\gradlew.bat runClient -Pmib_runtime_ae2=true -Pmib_runtime_jei=true
```
并按序目视验收及留档截图：
1. **多方块预览对比 & 不同尺寸自适应**：在 JEI 中依次查看 5×4×5（大型工业筛分机）、7×5×5（大型浮选磁选厂）与 11×9×11（ST 时空制造中心），确认 3D 视口显著放大、模型约占高度 80% 无裁切，切换 `Y-`/`Y+` 时手动缩放不被重置。
2. **真 3D 点击选中 & 替换方块列表 & 不可替换提示**：在 JEI 与全屏 3D 预览中分别点击外壳、加热线圈、并行核心、控制器与玻璃，核对金/青线框高亮、坐标显示、真实替换方块网格、右键候选块直达 JEI 以及控制器/玻璃的「不可替换」明确提示。
3. **BOM ↔ 3D 双向联动**：在右侧 BOM 列表点击任意材料，确认三维结构中所有该材料高亮为绿框，点击 `<` / `>` 逐个跳转并在目标被隐藏时自动切层。
4. **工具栏全量核验**：核对 JEI 左侧不再出现 24 个冗余机器图标，底部 13 枚按钮及全屏左侧全部按钮均有清晰 Tooltip、悬停/禁用态与真实效果。
5. **MI 原生小型机器 GUI（`small_filter_press` 试点 + 全部 7 台）**：放置并打开 `小型压滤机` 及另外 6 台小型选矿设备，确认完全采用 MI 原生钢制界面、原生能源条/进度条/效率条、右侧原生红石/外壳/升级/超频抽屉、顶部自动弹出、左侧 MIB 专精升级槽与底部专属运行状态条，实测 Shift 点击、水桶灌注、MI 电缆供电与管道自动化。
