# Modern Industrialization: Beyond (MIB) — 0.2.6-alpha 验收报告

> **版本**：`0.2.6-alpha`（Unified Industrial Machine Textures, Replaceable Visual Frames, 47-State Connected Textures & Multiblock Hatch Casing Inheritance）  
> **测试基线**：Minecraft `1.21.1` / NeoForge `21.1.267` / Modern Industrialization `2.5.13` / GuideME `21.1.22` / 可选 AE2 `19.2.20` / 可选 JEI `19.25.0.322` / Java `21`  
> **最终构建产物**：
> - modern_industrialization_beyond-0.2.6-alpha.jar（`1,727,789` bytes，SHA-256：`D6B318C08FF1AEDC914A2B45AA48F2765BD9D8F69F4327FF4CCF07A8E0ACE9E6`）
> - modern_industrialization_beyond-0.2.6-alpha-sources.jar（`1,074,197` bytes，SHA-256：`012755C009EA9391784468EF2D1643BA44EDB589429C7E8858ABDB8140AEC306`）

---

## 一、架构与实现总览（零 Mixin / 零外部 CTM 依赖）

1. **统一工业材质与透明功能面板体系（P0）**
   - 根因定位：此前 MIB 新增小型机器与大型控制器贴图外圈无透明像素（`0/256` 透明），导致即使底层 `MachineCasing` 发生变化也被完全遮挡；同时 `iv/luv/zpm/st` 缺失 `assets/modern_industrialization/models/machine_casing/*.json`，12 个 MIB 功能仓仍使用静态 `cube_all`。
   - 全面重构：
     - **7 台小型选矿机器**：全部重建为 MI 原生电力机器金属外壳风格 + **6 面透明外框功能面板**（`front`/`front_active`/`side`/`top`/`back`/`bottom` 共 42 张 RGBA 16×16 贴图，外圈 2–4px 完全透明 `alpha=0`、透明像素 `>= 112/256`，保留各自极具辨识度的功能面板与活跃发光态），同时完整保留 MI 原生 `output`/`item_auto`/`fluid_auto` 叠层。
     - **24 台大型多方块控制器**：全部 96 张控制器贴图（`front`/`front_active`/`side`/`top`）升级为外圈 2–3px 透明倒角框，完整保留 24 台机器各自专属中央标识/屏幕/指示灯，底层框架与连接纹理自然透出。
     - **12 个 MIB 功能仓**（`iv/luv/zpm/st_energy_{input,output}_hatch` + `mv/ev/iv/zpm_me_pattern_hatch`）：从静态 `cube_all` 全面升级为 MI 原生 `"loader": "modern_industrialization:machine"` + 透明外框功能面板（能源闪电接口 / AE2 样板矩阵端子），完整支持成型后继承主结构外壳材质。
     - **10 个 `machine_casing/*.json` 桥接模型**：补齐 `assets/modern_industrialization/models/machine_casing/{iv,luv,zpm,st}.json` 与 `assets/modern_industrialization_beyond/models/machine_casing/{6 profiles}.json`，统一通过 `"loader": "modern_industrialization:use_block_model"` 映射到对应外壳/框架方块模型。

2. **可更换机器视觉框架系统（P1）**
   - 核心类：[VisualFrameProfile.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/VisualFrameProfile.java)、[ConnectionGroup.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/ConnectionGroup.java)、[MIBVisualFrames.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/MIBVisualFrames.java)、[VisualFrameBlock.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/VisualFrameBlock.java)、[VisualFrameBlockItem.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/VisualFrameBlockItem.java)、[VisualFrameComponent.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/VisualFrameComponent.java)。
   - 新增 **6 套独立视觉框架方块/物品**（含配方、战利品表、`mineable/pickaxe` 标签、创造模式物品栏、1:1 中英双语条目与 Tooltip）：
     - `standard_industrial_frame`（标准工业，LV 结构等级，`STANDARD_INDUSTRIAL` 组）
     - `reinforced_industrial_frame`（强化工业，HV 结构等级，`REINFORCED_INDUSTRIAL` 组）
     - `hitech_industrial_frame`（高科技工业，IV 结构等级，`HITECH_INDUSTRIAL` 组）
     - `precision_industrial_frame`（精密无尘，ZPM 结构等级，`PRECISION_INDUSTRIAL` 组）
     - `quantum_industrial_frame`（量子相位，QT 结构等级，`QUANTUM_INDUSTRIAL` 组）
     - `spacetime_industrial_frame`（时空奇点，ST 结构等级，`SPACETIME_INDUSTRIAL` 组）
   - 原地外观替换（零销毁 BlockEntity、零数值影响）：
     - 右键小型机器或大型多方块控制器原地应用/切换框架（生存模式消耗 1 个并返还旧框架）；潜行右键恢复默认外壳并返还旧框架；破坏机器自动掉落已安装框架。
     - 严格保留全部运行状态（物品/流体缓存、EU 储量、配方进度、专精/MI 升级、电压等级、扳手朝向与自动弹出），绝不拦截 `modern_industrialization:wrench`。
   - 结构合法性严格守护：[ModuleBlocks.java](../../src/main/java/com/mib/modern_industrialization_beyond/multiblock/ModuleBlocks.java) 将 6 种框架方块纳入 `tierOfCasing`，[ModularShapeMatcher.java](../../src/main/java/com/mib/modern_industrialization_beyond/multiblock/ModularShapeMatcher.java) 严格校验结构等级（低等级框架无法绕过高等级多方块校验）。

3. **GregTech 风格 47 态四象限连接纹理（CTM）引擎（P2）**
   - 核心算法：[ConnectedTextureMask.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/ConnectedTextureMask.java)（无分配 48-bit 六面×八邻域掩码、47 态规范化、4 象限×5 贴图分片解析，六面切线轴经 `javap` 逐字节码对齐 MI `ModelHelper.square` / `ModelHelper.lockUvs`）。
   - 客户端模型：[ConnectedFrameBakedModel.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/visual/ConnectedFrameBakedModel.java) + [MIBVisualClientHandler.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/visual/MIBVisualClientHandler.java) + [VisualClientBridge.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/VisualClientBridge.java)。
   - 利用 MI 原生 `MachineBakedModel` → `UseBlockModelBakedModel` → `ModelManager` 委托链，在 `ModelEvent.ModifyBakingResult` 中包装全部 15 个外壳/框架方块模型（6 个 MIB 框架 + 4 个 MIB 等级外壳 + 5 个 MI 电力外壳），零 Mixin 自动覆盖外壳方块、小型机器、大型控制器、MIB 舱室、MI 原版舱室与 MI 原版电力机器；`ConcurrentHashMap` 线程安全缓存（最多 `6×6×47 = 1,692` 组）兼顾 Sodium/Iris 多线程网格构建，资源重载自动清理；同步触发客户端邻域重绘。
   - [MIBClient.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/MIBClient.java) & [MIBAE2ClientBootstrap.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/ae2/MIBAE2ClientBootstrap.java) 为全部 7 台小型机、24 台大型控制器、8 个 MIB 能源仓与 4 个 AE2 ME 样板仓统一注册 `MachineBlockEntityRenderer`。

4. **多方块舱室自动外壳继承与三维预览联动（P3）**
   - [ModularShapeMatcher.java](../../src/main/java/com/mib/modern_industrialization_beyond/multiblock/ModularShapeMatcher.java) & [BeyondMultiblockBlockEntity.java](../../src/main/java/com/mib/modern_industrialization_beyond/machine/BeyondMultiblockBlockEntity.java)：
     - 确定性三级优先级解析主外观：控制器显式 `VisualFrameComponent` 覆写 > 结构外墙占优 `VisualFrameBlock`（平局按枚举序确定性决胜） > 结构等级默认外壳。
     - 成型/切换控制器框架时即时同步链接全部已匹配舱室（MI 物品/流体/能源仓 + MIB 能源仓 + AE2 ME 样板仓），绝不逐 tick 扫描全结构；结构破坏时即时解绑并同步恢复默认外观，全程零缓存/零能量丢失；NBT 存档重载完整保留。
   - [Multiblock3DRenderer.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/Multiblock3DRenderer.java)、[MultiblockPreviewScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/MultiblockPreviewScreen.java)、[MIBMultiblockJeiRecipe.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiRecipe.java)、[MIBMultiblockJeiCategory.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiCategory.java)：
     - 3D 预览与 JEI 均新增真实可用「框架 / `Frm`」切换按钮，实时以 48-bit CTM 与一致外壳配置渲染外壳、控制器及舱室。

---

## 二、自动化与实机服务端验收结果（实测）

| 验证项 | 执行命令 / 范围 | 实测结果 |
|---|---|---|
| **双端编译 + JUnit 5 + 打包** | `.\gradlew.bat check build --no-daemon --console=plain` | **48 / 48 通过**（0 失败，0 跳过；含新增 [VisualFrameAndCtmTest.java](../../src/test/java/com/mib/modern_industrialization_beyond/VisualFrameAndCtmTest.java) 4 项全面数学/像素/模型/双语审计） |
| **最终 `0.2.6-alpha` JAR 资产核对** | 校验 `build/libs/modern_industrialization_beyond-0.2.6-alpha.jar` | 30/30 CTM PNG、7/7 小型机模型、12/12 MIB 舱室模型、4+6 个 `machine_casing` 桥接、6/6 框架方块/配方/战利品表、14 主视觉类 + 4 客户端视觉类全部入包 |
| **实机 `GameTestServer`（模式 1：`AE2=true, JEI=true`）** | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=true -Pmib_runtime_jei=true --no-daemon --console=plain` | **75 / 75 通过**（耗时 `3.094 s`，加载 **5,183** 条配方，**0 ERROR / 0 配方解析报错**；含新增 `visual_01`、`visual_02`、`visual_03` 全链路实机验证，且在真实 AE2 环境下验证了 `mv_me_pattern_hatch` 继承与解绑） |
| **实机 `GameTestServer`（模式 2：`AE2=false, JEI=false`）** | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=false -Pmib_runtime_jei=false --no-daemon --console=plain` | **66 / 66 通过**（耗时 `2.907 s`，加载 **4,487** 条配方，**0 ERROR / 0 配方解析报错**） |
| **双语本地化键 1:1 校验** | `en_us.json` / `zh_cn.json` | **1,140 / 1,140** 组键 1:1 完全对齐，0 缺失 |
| **受控性能回归基准** | GameTestServer 实测 | 4× ST 满载（128 线程、65,536 并发）：**0.030–0.240 ms/tick**；100 台大型控制器：待机 **0.078–0.098 ms/tick** / 运行 **0.069–0.291 ms/tick** |

---

## 三、验收项逐条状态与诚实边界声明

> **重要诚实边界声明**：当前执行环境为无头 CLI，**无法启动真实图形化 OpenGL Minecraft 客户端窗口，因此无法在游戏内截取 12 张实机视觉截屏，也未在真实图形客户端、Sodium/Iris 整合包或独立服务端+客户端联机环境下做肉眼目视检查**。下方严格区分「已通过自动化/实机服务端/字节码验证」与「已实现但待真实图形客户端目视截屏」。

| 验收条目 | 逻辑/数据/服务端验证状态 | 真实图形客户端目视截屏状态 |
|---|---|---|
| 1. MIB 小型机器与 MI 原生机器并排统一金属外壳风格 | **已实现并经透明外框像素审计 + 模型/字节码验证** | 待真实图形客户端目视截屏 |
| 2. 小型机器更换框架前后的外观变化与无损状态保留 | **已实现并通过 `visual_01` 全部 7 台小型机实机服务端验证** | 待真实图形客户端目视截屏 |
| 3. 同组不同小型机器之间的 47 态连接纹理 | **已实现并通过 `visual_02` + 47 态数学单元测试验证** | 待真实图形客户端目视截屏 |
| 4. 不同/不兼容框架之间不错误连接 | **已实现并通过 `visual_02` + `ConnectionGroup` 单元测试验证** | 待真实图形客户端目视截屏 |
| 5. 大型多方块外墙连续连接纹理（边/角/内转角/平面） | **已实现并通过 6 面切线轴 `ModelHelper` 字节码对齐 + 拓扑单测验证** | 待真实图形客户端目视截屏 |
| 6. 多方块成型前舱室保持默认外观 | **已实现并通过 `visual_03` 实机服务端验证** | 待真实图形客户端目视截屏 |
| 7. 多方块成型后各舱室（物品/流体/能源/AE2 样板仓）自动匹配外壳 | **已实现并通过 `visual_03`（含 AE2 样板仓）实机服务端验证** | 待真实图形客户端目视截屏 |
| 8. 舱室与周围外壳及控制器的连接纹理 | **已实现并通过 `visual_03` CTM 邻域掩码 + 原生 `MachineBakedModel` 链验证** | 待真实图形客户端目视截屏 |
| 9. 多方块更换框架后控制器与舱室同步更新且无损 | **已实现并通过 `visual_03` 实机服务端验证（物品/流体/EU 全保留）** | 待真实图形客户端目视截屏 |
| 10. 破坏多方块后舱室恢复默认外观且无损 | **已实现并通过 `visual_03` 实机服务端验证** | 待真实图形客户端目视截屏 |
| 11. 三维预览与 JEI 切换框架及连接纹理效果 | **已实现并通过客户端编译与 48-bit 预览掩码接线验证** | 待真实图形客户端目视截屏 |
| 12. 机器运行中活跃态贴图与自动输出面叠层清晰可读 | **已实现并通过 `SmallMachineModelOverlayTest` + `VisualFrameAndCtmTest` + BER 全量注册验证** | 待真实图形客户端目视截屏 |
