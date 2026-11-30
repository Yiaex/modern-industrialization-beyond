# Modern Industrialization: Beyond (MIB) — `0.2.8-alpha` 验收报告

- **版本**：`0.2.8-alpha`（工业结构材质系统深化、机器外壳与框架彻底拆分、手持/世界材质对齐、旧版 v1 结构清理与多方块建造终端坐标锚点统一重构）
- **实测基线**：Minecraft `1.21.1` / NeoForge `21.1.267` / Java `21` / Modern Industrialization `2.5.13` / GuideME `21.1.22` / 可选 AE2 `19.2.20` / 可选 JEI `19.25.0.322`
- **构建产物**：
  - modern_industrialization_beyond-0.2.8-alpha.jar（`1,886,121` bytes，SHA-256：`8302B5B541CBB0BE63968CCDC412583718ACFE158EC3EC483B6DAA289094AF18`）
  - modern_industrialization_beyond-0.2.8-alpha-sources.jar（`1,186,912` bytes，SHA-256：`780E817C63D9313D78120A1DEA7BA4E551AF07DC45F3A364CF24AA3B15B7BC91`）

---

## 一、五阶段核心改造与根因修复摘要

### 1. MI 原生结构方块连接纹理补全
- **实际结构定义审计**：直接解析 MI `2.5.13` 字节码（`MultiblockMachines`、`LargeTankMultiblockBlockEntity`、`NuclearReactorMultiblockBlockEntity`、`ElectricBlastFurnaceBlockEntity`、`FusionReactorBlockEntity`、`DistillationTowerBlockEntity`）及运行时 `ReiMachineRecipes.multiblockShapes` 全部 **20 座原生多方块**。
- **补齐遗漏**：
  - [MIBVisualRegistry.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/MIBVisualRegistry.java) 补录 MI `fusion_chamber`（聚变堆核心结构块）、`modern_industrialization:bricks` 焦炉舱室键，并在 `profileAt(...)` 中为 `#c:glass_blocks` 提供邻接玻璃回退识别（大型储罐 `steel_machine_casing` 与原版/模组玻璃自动生成 `GLASS_WINDOW_FRAME` 过渡边框，不篡改原版玻璃模型）。
  - [MIBVisualClientHandler.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/visual/MIBVisualClientHandler.java) 自动为 MI 原生及 MIB 全部 `HatchBlockEntity` 舱室包装 `NATIVE_SPRITE_TRANSITION_ONLY`（仅包裹舱室、严格不包裹控制器和单方块机器），并通过 [ConnectedFrameBakedModel.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/visual/ConnectedFrameBakedModel.java) 先调用 `original.getModelData(...)` 完整保留 MI `MachineBakedModel` 外壳继承、朝向、自动输出箭头与功能面板。
  - 新增 `data/c/tags/block/glass_blocks.json`，将 `industrial_glass` 与 `reaction_vessel_glass` 接入通用玻璃标签，可直接用于 MI 大型储罐。

### 2. 手持物品、背包/JEI 图标与世界方块材质 100% 对齐
- **根因定位**：MD5 全量审计证实 `structural_frame`（重型工业承重框架）、`precision_conveyor_frame`、`industrial_glass`、`reaction_vessel_glass` 的 `models/block/*.json` 引用旧版 `textures/block/<id>.png`，而世界中 `ConnectedFrameBakedModel` 渲染新版 `textures/block/ctm/<id>/single.png`，导致手持/JEI/背包与世界方块不一致。
- **彻底修复**：
  - 将上述 4 个方块的 `textures/block/<id>.png` 与 `textures/block/ctm/<id>/single.png` 逐字节同步。
  - 新增 9 阶工业机器外壳方块模型直接引用 `block/ctm/casing_<tier>/single`，物品模型直接继承方块模型。
  - [ConnectedFrameBakedModel.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/visual/ConnectedFrameBakedModel.java) 覆写 `getParticleIcon()` / `getParticleIcon(ModelData)` 返回对应 `SINGLE` 贴图，破坏粒子同步一致。
  - 在 [VisualFrameAndCtmTest.java](../../src/test/java/com/mib/modern_industrialization_beyond/VisualFrameAndCtmTest.java) 中加入全量 **23 个 `DEDICATED_5TILE_CTM` 方块逐字节一致性测试**（`assertArrayEquals`），杜绝任何旧材质残留。

### 3. 机器外壳（Machine Casing）与机器框架（Machine Frame）彻底拆分
- **独立机器外壳体系（9 阶 LV–ST）**：
  - 新增 [IndustrialCasingBlock.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/IndustrialCasingBlock.java) 与 [MIBIndustrialCasings.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/MIBIndustrialCasings.java)，注册 9 个独立方块与物品（`lv_industrial_casing` .. `st_industrial_casing`）、9 个独立 MI `MachineCasing`（`modern_industrialization_beyond:casing_<tier>`）、45 张独立 5 块 CTM 贴图（9 阶中心色两两 RGB 距离均 `>= 48`，零阶段趋同）、9 份 `models/machine_casing/casing_<tier>.json` 桥接、9 份合成配方、9 份战利品表、`mineable/pickaxe.json` 标签、创造模式物品栏及中英双语本地化与 Tooltip。
  - [TierMaterialProfile.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/TierMaterialProfile.java) 与 [ModuleBlocks.java](../../src/main/java/com/mib/modern_industrialization_beyond/multiblock/ModuleBlocks.java) 将 `ModuleBlocks.getCasingBlock(tier)` 切换为 9 阶独立工业机器外壳作为全部 24 座 MIB 大型多方块主体外表面，同时在 `LEGACY_HULL_IDS` 中保留旧版 MI/MIB 机器机壳用于旧存档 100% 无损兼容。
  - [ModularShapeMatcher.java](../../src/main/java/com/mib/modern_industrialization_beyond/multiblock/ModularShapeMatcher.java)、[BeyondMultiblockBlockEntity.java](../../src/main/java/com/mib/modern_industrialization_beyond/machine/BeyondMultiblockBlockEntity.java)、[Multiblock3DRenderer.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/Multiblock3DRenderer.java) 与 [StructureReplacementResolver.java](../../src/main/java/com/mib/modern_industrialization_beyond/structure/StructureReplacementResolver.java) 全链路同步外壳继承与替换优先级。
- **独立机器框架骨架与多方块结构材料分配优化**：
  - [ArchitecturalShapeFactory.java](../../src/main/java/com/mib/modern_industrialization_beyond/multiblock/machines/ArchitecturalShapeFactory.java) 全部 24 座 MIB 多方块默认 `CASING` 槽切换为独立工业机器外壳，`FRAME` 槽由 `structural_frame` / `precision_conveyor_frame` 承担边角、立柱与承重骨架，并为此前缺少骨架支撑的 `large_industrial_centrifuge` 与 `large_fusion_reactor` 补齐结构承重框架节点。

### 4. 彻底清理最初版本旧多方块结构（保留安全存档迁移）
- [UnifiedMultiblockDefinition.java](../../src/main/java/com/mib/modern_industrialization_beyond/structure/UnifiedMultiblockDefinition.java) 新增 `publicVariants()` 与 `getPublicVariant(...)`，将全部 **24 份废弃 `legacy_v1` 结构** 从正式玩家内容中彻底隐藏，仅保留内部 `legacyV1Variant()` 供 `ModularShapeMatcher` 旧档识别与工程终端 `MIGRATE` 无损迁移使用。
- 同步更新 [MIBMultiblockJeiRecipe.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiRecipe.java)、[MIBMultiblockJeiCategory.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiCategory.java)、[MultiblockPreviewScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/MultiblockPreviewScreen.java)、[EngineeringTerminalScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/EngineeringTerminalScreen.java)、[HologramProjectionManager.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/HologramProjectionManager.java)、[IndustrialEngineeringTerminalItem.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/IndustrialEngineeringTerminalItem.java) 与 [ConstructionTaskManager.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/ConstructionTaskManager.java)（历史终端物品携带 `legacy_v1` 时自动重定向至正式 v2 结构）。
- 更新 42 份 GuideME 双语教程页面（全部 104 页 AST/链接/配方/多方块审计 0 错误），正式有效多方块统计：**24 座 MIB 正式多方块（30 个公开变体）+ 20 座 MI 原生多方块 = 44 座有效多方块**（0 座 MI 原生结构被误删）。

### 5. 多方块建造终端坐标与高度锚点统一重构
- 新增 [StructureAnchorProfile.java](../../src/main/java/com/mib/modern_industrialization_beyond/structure/StructureAnchorProfile.java)，附加至每一个 [StructureVariant.java](../../src/main/java/com/mib/modern_industrialization_beyond/structure/StructureVariant.java)，完整定义宽度、高度、深度、控制器相对坐标、建造原点、默认锚点模式、基准层高度（`baseLayerY = minY`）、Y 轴偏移（`yOffset = -minY`）、默认朝向、允许旋转方向、非对称标志及变体信息。
- 与 MI `2.5.13` `ShapeMatcher.toWorldPos` 字节码四向旋转符号严格 1:1 对齐（`NORTH: (-x, y, z)`, `SOUTH: (x, y, -z)`, `EAST: (-z, y, -x)`, `WEST: (z, y, x)`）。
- 统一驱动终端地面/顶面/侧墙点击定位（零穿墙、零陷地、零浮空）、3D 预览世界全息投影定位（修复原硬编码 `.above()` 导致陷地/浮空问题）及 `ConstructionTaskManager` 自底向上分层建造排序。

---

## 二、自动化与实机服务端验收结果

| 验证项目 | 结果 | 说明 |
|---|---|---|
| **Gradle 双端编译 + 打包（`check build`）** | **PASS** | `main` + `client` + `test` 0 编译错误，产出 `0.2.8-alpha` 主包与源码包 |
| **JUnit 5 自动化测试** | **54 / 54 PASS** | 含 23 方块手持/世界逐字节一致、9 阶外壳独立与 RGB 对比度、4 类高度与 16 组合墙面/旋转锚点求解、GuideME 验证 |
| **JAR 最终资源包审计** | **PASS** | 115 张 CTM 贴图、21 张过渡/内角贴图、19 份 `machine_casing` 桥接、9 份外壳模型与配方、1 份 `c:glass_blocks` 标签 |
| **实机 `GameTestServer`（`AE2=true, JEI=true`）** | **82 / 82 PASS**（`3.253 s`） | 加载 **5,192** 条配方，同步 **24 MIB + 20 MI 原生**，0 错误；含新增 `visual_07`–`visual_10` 实机验收 |
| **实机 `GameTestServer`（`AE2=false, JEI=false`）** | **73 / 73 PASS**（`2.876 s`） | 加载 **4,496** 条配方，AE2/JEI 缺省完全隔离，0 错误 |
| **GuideME 2.0 实机全量 AST/注册表审计** | **PASS** | **104 页（52 EN / 52 ZH）**、110 `<Recipe>`、68 `<MultiblockShape>`、192 链接，**0 错误** |
| **双语本地化键对齐** | **PASS** | `en_us.json` / `zh_cn.json` 各 **1,171** 键，1:1 精确对齐 |
| **性能回归基准（受控 GameTest 服务端）** | **PASS** | 4× ST（128 线程、65,536 并发）：`0.060–0.150 ms/tick`；100 控制器：待机 `0.120–0.121 ms/tick` / 运行 `0.088–0.143 ms/tick` |

---

## 三、诚实验证边界与尚未完成项（无头环境说明）

本执行环境为**无头 CLI / 服务端环境**，不具备交互式 OpenGL 图形客户端窗口，因此：
- **已完成实证验证**：双端编译、54 项 JUnit 5、最终 JAR 逐字节/像素审计、双模式共 **155 项实机 Minecraft 1.21.1 `GameTestServer`** 逻辑/注册表/配方/GuideME/多高度多旋转建造拆除/外壳与框架成型继承测试。
- **尚未在本环境完成（需在本地图形化客户端手动抽检与截图）**：用户最终交付清单中要求的 **7 张图形化客户端游戏内实际截图**（MI 原生多方块连接纹理、9 阶机器外壳视觉对比、外壳/框架/玻璃过渡效果、手持与世界实景对比、不同高度结构预览、自动建造完成实景、大型多方块整体外观）及 Sodium/Iris 着色器实屏观感抽检。
