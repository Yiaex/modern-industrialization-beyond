# Modern Industrialization: Beyond — 0.2.3-alpha 综合完善验收报告

- **版本号**：`0.2.3-alpha`（Multiblock 3D Renderer, Crisp Prospector UI, GuideME Fix & Dual-Tier Small/Large Mineral Ecosystem）
- **实测运行环境**：Minecraft `1.21.1` / NeoForge `21.1.267`（要求 `[21.1.238,)`）/ Java 21 / Modern Industrialization `2.5.13` / GuideME `21.1.22` / 可选 AE2 `19.2.20` / 可选 JEI `19.25.0.322`
- **构建产物**：
  - modern_industrialization_beyond-0.2.3-alpha.jar（1,586,140 bytes）
  - modern_industrialization_beyond-0.2.3-alpha-sources.jar（998,203 bytes）

---

## 一、三大实测顽疾的字节码级根因定位与彻底修复（P0）

### 1. JEI / 全屏三维多方块结构预览黑屏 & 工具栏按钮修复
- **字节码实证根因**：
  1. 反编译 `mezz.jei.library.gui.recipes.RecipeLayout.drawRecipe` 与 `GuiGraphics.enableScissor` 确认：JEI 在调用 `IRecipeCategory.draw` 前对 `PoseStack` 执行了窗口偏移平移，而 Minecraft 1.21.1 的 `GuiGraphics.enableScissor(x0, y0, x1, y1)` 直接使用**屏幕绝对坐标**（不乘以 `PoseStack`），导致裁剪框被锁在屏幕左上角 `(5, 25, 171, 113)`，而 3D 模型渲染在屏幕中央，100% 几何体被 GPU Scissor 裁剪成纯黑。
  2. 原 3D 渲染未显式开启 `RenderSystem.enableDepthTest()` / `depthMask(true)`，且 `BlockRenderDispatcher.renderSingleBlock` 未传入 MI 的 `MachineModelClientData`，导致 MI/MIB 控制器贴图无法显示外壳与面板覆盖层。
  3. 3D 模型 Z 偏移需严格位于 GUI 背景（`z=0`）与悬停 Tooltip（`z=400`）之间，且保持与 `GuiGraphics.renderItem` 一致的 `pose.scale(zoom, -zoom, zoom)` 以抵消 GUI 正交矩阵 Y 翻转并保持 CCW 正面绕序。
- **彻底修复**：
  - 新增统一共享渲染器 [Multiblock3DRenderer.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/Multiblock3DRenderer.java)，供 JEI（[MIBMultiblockJeiCategory.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiCategory.java)）与全屏 3D 预览（[MultiblockPreviewScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/MultiblockPreviewScreen.java)）共用，自动通过 `g.pose().last().pose()` 将视口坐标换算至屏幕绝对像素再启用 Scissor，显式管理深度测试与 `MachineModelClientData`，并提供按结构三维对角线自适应缩放 `computeAutoFitZoom(...)`。
  - JEI 底部工具栏升级为 **11 枚全功能真实交互按钮**（`Y-`、`Y+`、`All/1L`、`Var`、`Tier`、`3D`、`⟲`、`⟳`、`Z-`、`Z+`、`Reset`），每枚均具正常/悬停/按下/禁用视觉状态、点击音效（`UI_BUTTON_CLICK`）与本地化 Tooltip；全屏预览同步补齐旋转与缩放按钮。

### 2. GuideME「新增工业矿物与精炼产线」页面无法打开修复
- **字节码实证根因**：
  - 反编译 MI 2.5.13 `MIRecipeTypeContributions.machine(...)` 确认：GuideME 渲染 `<Recipe>` 时遍历 `ReiMachineRecipes.categories`，必须找到同时满足 `params.recipeType == recipe.getType()` **且** `params.recipePredicate.test(recipe)` 的分类，否则抛出 `IllegalStateException("No matching REI category for recipe ...")` 导致整页打开失败。
  - `ore_processing_chains.md` 引用了 `blast_furnace/niobium_titanium_superalloy`（`type = modern_industrialization:blast_furnace`, **`eu = 256`**），而 MI 原生仅注册了 `eu <= 32`（白铜）与 `eu <= 128`（康铜）两个高炉分类，没有任何分类匹配 `eu = 256`！
- **彻底修复**：
  - 在 [MIBViewerIntegration.java](../../src/main/java/com/mib/modern_industrialization_beyond/integration/viewer/MIBViewerIntegration.java) 注册高温高炉分类 `large_industrial_blast_furnace_high_temp`（`MIMachineRecipeTypes.BLAST_FURNACE`，谓词 `recipe.eu > 128`，工作站绑定 `large_industrial_blast_furnace`）。
  - 强化 [GuideMEPageValidator.java](../../src/main/java/com/mib/modern_industrialization_beyond/guideme/GuideMEPageValidator.java) 使其对**所有** `MachineRecipe`（含 MI 原生与 MIB 自定义类型）执行 `hasMatchingReiCategory(mr)` 谓词校验，并在 [MIBSmallMachineGameTests.java](../../src/main/java/com/mib/modern_industrialization_beyond/gametest/MIBSmallMachineGameTests.java) 中对 `RecipeManager` 内**全部** MIB `MachineRecipe` 进行 100% 谓词覆盖审计。
  - 扩充中英双语 [ore_processing_chains.md](../../src/main/resources/assets/modern_industrialization/mi_guidebook/_zh_cn/beyond/mining/ore_processing_chains.md)，补全 11 种新矿物的所属矿脉、伴生矿、小型单方块路线、大型多方块路线与核心产物/副产物总表。

### 3. 矿脉探测仪 GUI 严重模糊彻底根治与可读性重构
- **字节码实证根因**：
  - Minecraft 1.21.1 的 `Screen.render(...)` 在内部自动调用 `this.renderBackground(...)`（内含全屏高斯模糊着色器 `renderBlurredBackground`）。此前 `VeinMapScreen.render(...)` 先调用一次 `renderBackground`，绘制完地图/文字/图例后，又调用 `super.render(...)`，导致第二遍高斯模糊直接覆盖在我们已绘制的前景地图、图标和文字之上！
  - 同步排查全项目所有客户端界面，确认 `EngineeringTerminalScreen`、`MultiblockPreviewScreen`、`MEPatternHatchScreen`、`BeyondMachineScreen` 均存在重复 `renderBackground` 问题。
- **彻底修复**：
  - 重构 [VeinMapScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/VeinMapScreen.java)：重写 `renderBackground` 绘制清晰暗色工业遮罩（零前景高斯模糊）+ 实色高对比度机箱面板、像素对齐 `12×12` 矿脉地图、清晰 `3×3` 区块边界线、图例色块+几何纹样+精确 `0.5×` 整数倍真实矿石图标、响应式 GUI Scale 2/3/4 布局自适应，并为受探测仪阶位限制的禁用按钮添加清晰 Tooltip 说明。
  - 同步清除 [EngineeringTerminalScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/EngineeringTerminalScreen.java)、[MultiblockPreviewScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/MultiblockPreviewScreen.java)、[MEPatternHatchScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/ae2/MEPatternHatchScreen.java)、[BeyondMachineScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/BeyondMachineScreen.java) 的重复背景模糊调用。

---

## 二、七台单方块小型选矿设备 + 五种后期升级模块 + 小大协同体系（P1 & P2）

1. **7 台单方块小型选矿设备**（[MIBSmallMachines.java](../../src/main/java/com/mib/modern_industrialization_beyond/smallmachine/MIBSmallMachines.java) / [SmallMineralMachineBlockEntity.java](../../src/main/java/com/mib/modern_industrialization_beyond/smallmachine/SmallMineralMachineBlockEntity.java) / [SmallMineralMachineScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/SmallMineralMachineScreen.java)）：
   - `small_vibrating_sifter`（小型振动筛，LV 32 EU/t）↔ `large_industrial_sifter`
   - `small_ore_washer`（小型洗矿机，LV/MV 64 EU/t）↔ `large_industrial_ore_washer`
   - `small_magnetic_separator`（小型磁选机，MV 64 EU/t）↔ `large_industrial_flotation_cell`（扩展支持 `MAGNETIC_SEPARATOR`）
   - `small_flotation_cell`（小型浮选槽，MV/HV 128 EU/t）↔ `large_industrial_flotation_cell`
   - `small_roaster`（小型焙烧炉，MV 64 EU/t）↔ `large_industrial_blast_furnace`（扩展支持 `INDUSTRIAL_ROASTER`）
   - `small_leaching_reactor`（小型浸出反应釜，MV/HV 128 EU/t）↔ `large_industrial_chemical_reactor` & `large_industrial_filter_press`（均扩展支持 `LEACHING_REACTOR`）
   - `small_filter_press`（小型压滤机，MV/HV 128 EU/t）↔ `large_industrial_filter_press`
   - 全部具备独立水平朝向与工作态（`FACING` / `ACTIVE`）、专属非缩略 16×16 功能贴图、独立交互 GUI（支持无损流体/能量同步）、双能源兼容（MI `EnergyApi.SIDED` + NeoForge `IEnergyStorage`）、流体桶右键直灌/抽取、`IItemHandler`/`IFluidHandler` 自动化接口、NBT 持久化防丢物，并严格锁定为**单方块单线程（1× 并行）**，明确拒绝 EV+ / 多方块专属条件配方。
2. **5 种后期单方块专属升级模块**（[SmallMachineUpgradeType.java](../../src/main/java/com/mib/modern_industrialization_beyond/smallmachine/SmallMachineUpgradeType.java)）：
   - 高效伺服驱动（HV，2.0× 速度）、高效能稳压（HV，-30% 能耗 / 2.0× EU 上限 / 256k 缓存）、智能物流接口（HV，自动向相邻容器/储罐推送产物 + 25% 速度）、精密选矿控制（EV，+15% 概率副产）、高精闭环回收滤芯（IV，+25% 副产与闭环回收 / -20% 能耗 / 2.0× 上限）——**绝不赋予多线程**。
3. **36 条新增合成与小大统一矿物加工配方** + **双语新增 GuideME 页面**（`small_mineral_machines.md` 与 `industrial_park_layouts.md`）+ **7 大选矿 JEI 分类同时挂载小型机与大型机工作站**。

---

## 三、自动化实测结果汇总（P3）

| 验证项目 | 实测命令与结果 |
|---|---|
| **JUnit 5 单测 + 全量编译 + `0.2.3-alpha` 打包** | `.\gradlew.bat check build --no-daemon --console=plain`：**43 / 43 通过**，0 失败，产物已生成 |
| **实机 GameTest（`AE2=true, JEI=true`）** | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=true -Pmib_runtime_jei=true`：**67 / 67 通过**（加载 **5,177** 条配方、**0 解析报错**、**0 ERROR 日志**，耗时 3.047 s） |
| **实机 GameTest（`AE2=false, JEI=false` 隔离）** | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=false -Pmib_runtime_jei=false`：**58 / 58 通过**（加载 **4,481** 条配方、**0 解析报错**、**0 ERROR 日志**，耗时 2.563 s） |
| **GuideME 2.0 真实 AST / 谓词全量审计** | **104 页（52 EN / 52 ZH）**、**110 处 `<Recipe>`**、**68 处 `<MultiblockShape>`**、**192 处链接**，**0 错误**；全 `RecipeManager` 中全部 MIB `MachineRecipe` 100% 匹配 `ReiMachineRecipes` 谓词 |
| **双语本地化键 1:1 校验** | `en_us.json` / `zh_cn.json` 共 **1,064** 组键 **1:1 精确对齐**（缺失 0） |
| **性能回归基准（受控 GameTest 服务端）** | 4× ST 满载（128 线程、65,536 并发）：**0.080–0.090 ms/tick**；100 台大型控制器：待机 **0.083–0.096 ms/tick** / 运行 **0.080–0.123 ms/tick**；矿脉图 4 次扫描总耗时 **9.59–10.43 ms** |

---

## 四、验证边界与建议本地客户端视觉抽检清单

> **诚实说明**：当前无头 CLI 自动化环境已完整验证全部 Java/客户端代码编译、43 项 JUnit 5 单测、双模式共 125 项实机 `GameTestServer` 测试、零配方解析错误与 GuideME 104 页真实 AST/谓词审计；**但无头环境无法启动本地 OpenGL 图形窗口截取真实屏幕画面**。

建议本地执行 `.\gradlew.bat runClient -Pmib_runtime_ae2=true -Pmib_runtime_jei=true` 按以下清单目视抽检：
1. 在 JEI 中搜索任一 MIB 大型机器，切换到「MIB 多方块结构」页签：确认中央 3D 多方块完整渲染（无黑屏），测试 `Y-`、`Y+`、`All/1L`、`Var`、`Tier`、`3D`、`⟲`、`⟳`、`Z-`、`Z+`、`Reset` 全部 11 枚按钮及悬停提示。
2. 打开 GuideME →「工业矿脉与地质资源」→「新增工业矿物与精炼产线」、「小型选矿设备与后期升级」、「工业园区规划与小大协同」：确认全部页面正常打开、`<Recipe>` 卡片正常渲染、无报错。
3. 在 GUI Scale 2 / 3 / 4 下分别右键四阶矿脉探测仪：确认地图格线、区块边界、矿石图标、图例和按钮边缘锐利清晰（无模糊、无重叠裁切）。
4. 放置全部 7 台单方块小型选矿设备：核对各自独立外观与工作发光动画，打开 GUI 投入矿物/水桶与 5 种升级模块体验单方块单线程加工与自动推送。
