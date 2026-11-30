# Modern Industrialization: Beyond (MIB) — 0.2.9-alpha 进度与交付总报告

- **当前版本**：`0.2.9-alpha`（Multiblock CTM Ownership Boundary Isolation, Industrial Engineering Terminal 4-Tab Workstation Overhaul & Live AE2 Verification, Interactive 3D/JEI Chamber Highlight System, and MI Native Multiblock $C^0$ Symmetric CTM & Vanilla Glass Support）
- **适用环境**：Minecraft `1.21.1` / NeoForge `21.1.238+`（实测 `21.1.267`）/ Java 21 / Modern Industrialization `2.5.0+`（实测 `2.5.13`）/ GuideME `21.1.22` / 可选 AE2 `19.2.20` / 可选 JEI `19.25.0.322`
- **开发状态**：`0.2.0-alpha`–`0.2.8-alpha` 全部核心功能 + 本轮 **`0.2.9-alpha` 多方块连接纹理隔离、工程终端重构、舱室高亮与 MI 原生 CTM 修复** **已全部实现并通过 57 项 JUnit 5 与双模式共 163 项实机 `GameTestServer` 验收**
- **最新构建产物**：
  - modern_industrialization_beyond-0.2.9-alpha.jar（`1,949,043` bytes，SHA-256：`DB27D954F917F5FDB0C6B5291904F88BF0E945AB1B458F561BBEFCA8496D9963`）
  - modern_industrialization_beyond-0.2.9-alpha-sources.jar（`1,210,743` bytes，SHA-256：`9878F4B0E1A5093C8925DECF88243713EDF55EF775D26F2B5D37AE234B0B22C8`）

---

## 一、0.2.9-alpha 与近期核心交付

| 模块 | 交付成果与核心代码入口 |
|---|---|
| **0.2.9-alpha（补充减法调整）：默认关闭不同材质间过渡连接纹理（`cross_material_transitions = false`）** | 在 [MIBClientConfig.java](../src/main/java/com/mib/modern_industrialization_beyond/config/MIBClientConfig.java) `[visuals]` 新增独立开关 `cross_material_transitions = false`（默认关闭），并在 [VisualRelationResolver.java](../src/main/java/com/mib/modern_industrialization_beyond/visual/VisualRelationResolver.java)、[PackedVisualNeighbors.java](../src/main/java/com/mib/modern_industrialization_beyond/visual/PackedVisualNeighbors.java)、[ConnectedFrameBakedModel.java](../src/client/java/com/mib/modern_industrialization_beyond/client/visual/ConnectedFrameBakedModel.java) 与 [MIBVisualClientHandler.java](../src/client/java/com/mib/modern_industrialization_beyond/client/visual/MIBVisualClientHandler.java) 接入配置门控与热重载清缓存：<br>- **已关闭（默认）**：`METAL_SPLICE`（异材质/异颜色/异科技阶段外壳过渡）、`STRUCTURAL_FLANGE`（外壳↔框架/管道过渡）、`GLASS_WINDOW_FRAME`（外壳↔玻璃过渡）、`MODULE_MOUNT`（功能模块/线圈安装边框）、`HATCH_BEZEL`（仓室嵌边）及 `STRUCTURE_SEAM`（跨结构黑/深色接缝覆层）；不同材质相邻直接显示各自原始贴图与模型，零贴图/模型/ID 修改或删除。<br>- **完整保留**：同材质机器外壳/框架/结构玻璃/原生玻璃/MI 原生外壳的 47 态及 $C^0$ 对称 CTM、同多方块内部正常连接、多方块归属边界隔离（`ownerA != ownerB` 严禁 `FULL_CONNECT` 融合，各自保持独立外框），且未来在 `modern_industrialization_beyond-client.toml` 改为 `cross_material_transitions = true` 即可一键重新启用。 |
| **0.2.9-alpha：多方块 CTM 所有权边界隔离、工程终端四标签重构、3D/JEI 舱室高亮与 MI 原生 CTM 根治** | 1. **相邻多方块 CTM 边界隔离**：新增 [StructureOwnerId.java](../src/main/java/com/mib/modern_industrialization_beyond/visual/StructureOwnerId.java)、[MultiblockOwnershipIndex.java](../src/main/java/com/mib/modern_industrialization_beyond/visual/MultiblockOwnershipIndex.java)（双端分区 + Sodium/RenderChunkRegion 线程安全 `O(1)` 查询）与 [MultiblockOwnershipTracker.java](../src/main/java/com/mib/modern_industrialization_beyond/visual/MultiblockOwnershipTracker.java)（零 Mixin、零全图扫描同步全部 MIB 与 MI 原生多方块，拆除/卸载立即清理并外扩 `±1` 格局部重绘）；[VisualRelationResolver.java](../src/main/java/com/mib/modern_industrialization_beyond/visual/VisualRelationResolver.java) 与 [PackedVisualNeighbors.java](../src/main/java/com/mib/modern_industrialization_beyond/visual/PackedVisualNeighbors.java) 严禁跨结构 `FULL_CONNECT`；<br>2. **工业工程终端四标签工作站重构**：新增 [AE2LinkStatus.java](../src/main/java/com/mib/modern_industrialization_beyond/engineering/AE2LinkStatus.java) 四态真实检测修复虚假 `"AE2: LINKED"`，[TerminalConfigData.java](../src/main/java/com/mib/modern_industrialization_beyond/engineering/TerminalConfigData.java) 自动清理 `legacy_v1` 与非法等级，[TerminalMode.java](../src/main/java/com/mib/modern_industrialization_beyond/engineering/TerminalMode.java) 将 `MIGRATE` 严格收敛至维护页签，[EngineeringTerminalScreen.java](../src/client/java/com/mib/modern_industrialization_beyond/client/screen/EngineeringTerminalScreen.java) 重构为「结构 / 材料 / 任务与蓝图 / 维护」四标签工作站，原地热刷新任务进度与 AE2 实时状态，切换结构自动清旧全息与刷新 BOM；<br>3. **3D 预览与 JEI 舱室高亮系统**：新增单一数据源 [StructureChamberAnalyzer.java](../src/main/java/com/mib/modern_industrialization_beyond/structure/StructureChamberAnalyzer.java)（紫=核心与空腔 / 金=特殊模块与机械舱 / 青=观察窗与仓室接口），深度接入 [Multiblock3DRenderer.java](../src/client/java/com/mib/modern_industrialization_beyond/client/structure/Multiblock3DRenderer.java)、[MultiblockPreviewScreen.java](../src/client/java/com/mib/modern_industrialization_beyond/client/structure/MultiblockPreviewScreen.java) 与 [MIBMultiblockJeiCategory.java](../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiCategory.java)（支持关闭/全显/逐舱室/隔离隐藏、悬停提示与检查器详情）；<br>4. **MI 原生多方块 CTM 与原生玻璃修复**：[ConnectedFrameBakedModel.java](../src/client/java/com/mib/modern_industrialization_beyond/client/visual/ConnectedFrameBakedModel.java) 采用六面 $C^0$ 对称中心区 UV 镜像消除 MI 外壳像素 2/13 铆钉与 220→95 对角梯度断层并保留原生外框与材质包，[MIBVisualRegistry.java](../src/main/java/com/mib/modern_industrialization_beyond/visual/MIBVisualRegistry.java) 接入 `minecraft:glass` 原生 CTM 与 `bricked_bronze`/`bricked_steel`/`steel_crate`。详见 [VERIFICATION_0.2.9.md](overhaul_0_2/VERIFICATION_0.2.9.md) |
| **0.2.8-alpha：外壳/框架彻底拆分、MI 原生 CTM 补全、手持/世界材质对齐、旧 v1 清理与终端锚点统一** | 9 阶独立工业机器外壳与承重框架彻底拆分、23 个 CTM 方块手持/世界逐字节一致、公开变体全面清理 24 份 `legacy_v1` 并保留安全迁移、`StructureAnchorProfile` 统一四向旋转坐标锚点。详见 [VERIFICATION_0.2.8.md](overhaul_0_2/VERIFICATION_0.2.8.md) |
| **0.2.7-alpha：9 阶段材质防趋同、MIB+MI 全量 CTM、5 套工业过渡材质与 MI 原生多方块预览/终端兼容** | 9 阶段三层材质解耦、MIB+MI 结构 CTM 与 5 套对称工业过渡贴图、20 座 MI 原生多方块接入 3D 预览/JEI/终端与能力守卫。详见 [VERIFICATION_0.2.7.md](overhaul_0_2/VERIFICATION_0.2.7.md) |
| **0.2.6-alpha：统一机器材质、6 套可更换视觉框架、47 态 CTM 与舱室自动继承** | 7 台小型机 6 面透明外框面板、24 台大型控制器透明外框、12 个 MIB 功能仓原生 `modern_industrialization:machine` 化、6 套原地无损更换框架及多方块舱室自动外壳继承。详见 [VERIFICATION_0.2.6.md](overhaul_0_2/VERIFICATION_0.2.6.md) |
| **0.2.5-alpha / 0.2.4-alpha：小型机模型崩溃修复、扳手/管道语义、3D 射线拾取与 MI 原生单方块体系** | 根治 `MachineBakedModel.getQuads:164` 空 sprite 崩溃、补齐 `MachineBlockEntityRenderer`、扩大 JEI 与全屏 3D 视口、真 3D 射线拾取与 BOM↔3D 双向联动。详见 [VERIFICATION_0.2.5.md](overhaul_0_2/VERIFICATION_0.2.5.md) ｜ [VERIFICATION_0.2.4.md](overhaul_0_2/VERIFICATION_0.2.4.md) |

---

## 二、0.2.9-alpha 自动化验收与实测基准结果

| 验证项 | 实测结果 |
|---|---|
| **JUnit 5 单元测试 + 双端编译 + 打包（`check build`）** | **57 / 57 通过**（0 失败，含跨结构边界隔离对称性、$C^0$ 对称 UV 镜像数学与 `structure_seam` 资产、`MIGRATE` 隔离与 `AE2LinkStatus` 四态、23 方块手持/世界逐字节一致、9 阶外壳对比度、多高度旋转锚点与 GuideME 校验） |
| **最终 `0.2.9-alpha` JAR 资产审计** | 主包 `1,949,043` bytes（1,986 条目），源码包 `1,210,743` bytes；115 张 CTM 贴图 + 25 张过渡贴图（全部无损保留未删除）+ 5 个 0.2.9 核心类全量入包 |
| **Minecraft 1.21.1 实机 `GameTestServer`（`AE2=true, JEI=true`）** | **86 / 86 通过**（加载 **5,192** 条配方、动态同步 **24 MIB + 20 MI 原生** 多方块、**0 错误**，耗时 `3.129 s`；含 `cross_material_transitions = false` 全 8 项相邻组合与机器成型回归） |
| **Minecraft 1.21.1 实机 `GameTestServer`（`AE2=false, JEI=false` 隔离）** | **77 / 77 通过**（加载 **4,496** 条配方、**0 错误**，耗时 `3.132 s`） |
| **GuideME 2.0 真实 AST / 配方谓词 / 结构 / 链接全量扫描** | **104 页（52 EN / 52 ZH）**、**110 处 `<Recipe>`**、**68 处 `<MultiblockShape>`**、**192 处链接**，**0 错误** |
| **双语本地化键 1:1 对齐** | `en_us.json` / `zh_cn.json` 共 **1,218** 组键 **1:1 精确一致**，缺失 0 |
| **性能回归基准（受控 GameTest 服务端）** | 4× ST 满载（128 线程、65,536 并发）：**0.150–0.270 ms/tick**；100 台 MIB 大型控制器：待机 **0.127–0.152 ms/tick** / 运行 **0.142–0.264 ms/tick** |

> **诚实验证边界（待人工图形客户端核验项）**：本无头 CLI 环境已完成双端全量编译、57 项 JUnit 5、最终 JAR 审计与双模式共 163 项实机服务端 `GameTestServer`，**但无法启动图形化 OpenGL 客户端窗口截取 7 张游戏内实际画面截图或进行 Sodium/Iris 肉眼实屏抽检**。详见 [VERIFICATION_0.2.9.md](overhaul_0_2/VERIFICATION_0.2.9.md)。

---

## 三、完整设计与验证文档索引

- `0.2.9-alpha` 多方块边界隔离、工业工程终端重构、舱室高亮与 MI 原生 CTM 修复验收报告：[VERIFICATION_0.2.9.md](overhaul_0_2/VERIFICATION_0.2.9.md)
- `0.2.8-alpha` 外壳/框架拆分、MI 原生 CTM 补全、旧结构清理与终端锚点统一验收报告：[VERIFICATION_0.2.8.md](overhaul_0_2/VERIFICATION_0.2.8.md)
- `0.2.7-alpha` 全面工业视觉重构、9 阶段防趋同、过渡材质与 MI 原生多方块兼容验收报告：[VERIFICATION_0.2.7.md](overhaul_0_2/VERIFICATION_0.2.7.md)
- `0.2.6-alpha` 统一机器材质、可更换视觉框架、47 态 CTM 与舱室继承验收报告：[VERIFICATION_0.2.6.md](overhaul_0_2/VERIFICATION_0.2.6.md)
- `0.2.5-alpha` 七台小型机崩溃修复、扳手与自动化验收报告：[VERIFICATION_0.2.5.md](overhaul_0_2/VERIFICATION_0.2.5.md)
- `0.2.4-alpha` UI、3D 交互与 MI 原生机器验收报告：[VERIFICATION_0.2.4.md](overhaul_0_2/VERIFICATION_0.2.4.md)
- `0.2.3-alpha` 综合完善验收报告：[VERIFICATION_0.2.3.md](overhaul_0_2/VERIFICATION_0.2.3.md)
- `0.2.2-alpha` 专项验收报告：[VERIFICATION_0.2.2.md](overhaul_0_2/VERIFICATION_0.2.2.md)
- `0.2.1-alpha` 补充验证报告：[SUPPLEMENT_VERIFICATION_REPORT.md](overhaul_0_2/SUPPLEMENT_VERIFICATION_REPORT.md)
- MI/MIB 矿物与世界生成防重审计：[RESOURCE_AND_WORLDGEN_AUDIT.md](overhaul_0_2/RESOURCE_AND_WORLDGEN_AUDIT.md)
- 0.2.0 架构与流程审计：[OVERHAUL_AUDIT_AND_ARCHITECTURE.md](overhaul_0_2/OVERHAUL_AUDIT_AND_ARCHITECTURE.md) ｜ [PROGRESSION_AND_RECIPE_AUDIT.md](overhaul_0_2/PROGRESSION_AND_RECIPE_AUDIT.md)
