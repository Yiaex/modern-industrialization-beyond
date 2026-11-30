# Modern Industrialization: Beyond (MIB) — `0.2.9-alpha` 验收报告

- **版本**：`0.2.9-alpha`（多方块连接纹理所有权边界隔离、工业工程终端正式工作站重构、3D/JEI 舱室高亮系统、MI 原生多方块 CTM 渲染根治与原生玻璃过渡支持）
- **实测基线**：Minecraft `1.21.1` / NeoForge `21.1.267` / Java `21` / Modern Industrialization `2.5.13` / GuideME `21.1.22` / 可选 AE2 `19.2.20` / 可选 JEI `19.25.0.322`
- **架构约束遵守情况**：**0 Mixin**、**不在普通外壳上新增 BlockEntity**、**无每 tick 全世界方块扫描**、**不全局篡改 MI 原生贴图**、**未新建平行重复系统**
- **原验收构建产物**：
  - modern_industrialization_beyond-0.2.9-alpha.jar（`1,949,043` bytes，SHA-256：`DB27D954F917F5FDB0C6B5291904F88BF0E945AB1B458F561BBEFCA8496D9963`）
  - modern_industrialization_beyond-0.2.9-alpha-sources.jar（`1,210,743` bytes，SHA-256：`9878F4B0E1A5093C8925DECF88243713EDF55EF775D26F2B5D37AE234B0B22C8`）
- **GitHub 发布构建**于 2026-12-01 重新编译和打包，主 JAR 内含 MIB 与 Modern Industrialization 的 MIT 许可。主 JAR 为 `1,950,594` bytes（`1,988` 条目），SHA-256 为 `711692805153B69EBFD03ED658FC0A7E5E344DFB26A8D5B137B6A2F7A3B9DD59`。复跑的 57 项单元测试及两轮服务端 GameTest 全部通过。

---

## 一、四大专项问题的根因定位与核心修复

### 1. 相邻多方块结构之间的连接纹理边界隔离（CTM Ownership Isolation）
- **问题根因**：旧版 `VisualRelationResolver.resolve(a, b)` 仅依据两个相邻方块的 `SurfaceMaterialProfile.materialId` 与 `TransitionGroup` 决定连接关系，完全没有区分「两个方块是否属于同一座已成型的多方块结构」。当两台 MIB 机器、两台 MI 原生机器或一台 MIB 与一台 MI 机器紧贴放置时，只要接触面外壳材质相同就会触发 `FULL_CONNECT` 错误融合，外边框消失。
- **三层判定规则重构**：
  1. **材质标识层**（`SurfaceMaterialProfile.materialId`）
  2. **跨材质过渡兼容层**（`TransitionGroup`）
  3. **多方块结构归属层**（[StructureOwnerId.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/StructureOwnerId.java)：记录 `controllerPos`、`machineId` 与 `miNative`）
- **核心类与生命周期同步**：
  - 新增 [MultiblockOwnershipIndex.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/MultiblockOwnershipIndex.java)：按 `(isClientSide, ResourceKey<Level>)` 严格隔离客户端/服务端表，并维护 `volatile activeClientIndex` 供 Vanilla `RenderChunkRegion` 与 Sodium `WorldSlice` 异步区块网格线程零分配 `O(1)` 查询。
  - 新增 [MultiblockOwnershipTracker.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/MultiblockOwnershipTracker.java)：零 Mixin、零全图扫描，仅通过 `ChunkEvent.Load/Unload`（仅遍历 `chunk.getBlockEntities()`）、`LevelEvent.Unload`、`BlockEvent.EntityPlaceEvent/BreakEvent`、控制器变更回调与轻量已发现控制器列表同步 MIB（`BeyondMultiblockBlockEntity`）与全部 MI 原生（`MultiblockMachineBlockEntity`）多方块的空间占用；结构变更或拆除时立即注销残留归属，并对边界外扩 `±1` 格触发局部重网格化。
  - 更新 [TransitionGroup.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/TransitionGroup.java)（新增 `Style.STRUCTURE_SEAM`，编码 `6` 复用现有 3-bit 边槽位，不扩张位宽）与 [VisualRelationResolver.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/VisualRelationResolver.java) / [PackedVisualNeighbors.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/PackedVisualNeighbors.java)：只要 `ownerA != ownerB`（不同多方块相接，或成型多方块贴合外部无归属方块），严禁 `FULL_CONNECT`，两侧均保留完整独立外框并生成对称工业隔离接缝 `STRUCTURE_SEAM`（配套 4 张 16×16 RGBA 边饰贴图 `textures/block/transitions/structure_seam/{top,bottom,left,right}.png`，透明像素 224/256）。
  - 实时测试发现并修复的真实竞态缺陷：MI 原生 `MultiblockMachineBlockEntity.link()` 先执行 `onRematch()` 再更新 `shapeValid.shapeValid`，导致 MIB 控制器在 `onRematch()` 中读取旧 `isShapeValid()==false` 而漏注册；已在 `MultiblockOwnershipTracker.syncController` 改为服务端以权威 `structureCapabilities.valid()`、客户端以 `isShapeValid() || matchedVariantId != null` 判定，彻底根除竞态。

### 2. 工业工程终端正式工作站重构与旧测试/假状态清理
- **问题根因**：
  1. 旧界面将开发期测试控件、`MIGRATE` 历史兼容迁移模式、原始内部字符串 `"v2_standard"` 暴露于日常建造主界面，且未对历史终端物品中残留的 `legacy_v1` / 无效等级做自动清理。
  2. `IndustrialEngineeringTerminalItem.use()` 仅检查物品上是否存在 `LINKED_AE2_POS` NBT 与 AE2 是否安装，从未真正调用 `AE2TerminalBridgeRegistry.get().isAvailable(sp, stack)` 校验无线接入点方块实体、ME 网络供电、跨维度与无线距离，导致未供电/失效/超距时仍然虚假显示 `"AE2: LINKED"`。
  3. 切换结构时未清理旧世界全息投影，操作完成后终端内状态卡片与进度条不会原地刷新。
- **核心修改**：
  - 新增 [AE2LinkStatus.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/AE2LinkStatus.java) 四态真实检测枚举（`NOT_INSTALLED` / `UNLINKED` / `OFFLINE_OR_OUT_OF_RANGE` / `ONLINE`），仅 `ONLINE` 判定可用。
  - 更新 [TerminalMode.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/TerminalMode.java)（`isMaintenanceOnly()` / `normalModes()` / `nextNormalMode()`，Shift+右键日常循环绝不落入 `MIGRATE`）、[TerminalConfigData.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/TerminalConfigData.java)（`sanitize()` 对照 `UnifiedStructureRegistry` 自动清理 `legacy_v1`、失效机器 ID 与低于 `minTier` 的等级）、[IndustrialBlueprintItem.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/IndustrialBlueprintItem.java)（仅采集公开变体）。
  - 更新 [IndustrialEngineeringTerminalItem.java](../../src/main/java/com/mib/modern_industrialization_beyond/engineering/IndustrialEngineeringTerminalItem.java)、[S2COpenEngineeringScreenPacket.java](../../src/main/java/com/mib/modern_industrialization_beyond/network/S2COpenEngineeringScreenPacket.java)、[C2STerminalActionPacket.java](../../src/main/java/com/mib/modern_industrialization_beyond/network/C2STerminalActionPacket.java)、[ClientEngineeringHooks.java](../../src/main/java/com/mib/modern_industrialization_beyond/network/ClientEngineeringHooks.java) 与 [MIBClient.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/MIBClient.java)：服务端实时回推 `resolveLiveAe2Status`，已打开的终端界面通过 `applyLiveSnapshot` 原地热更新，无需重开 GUI。
  - 重构 [EngineeringTerminalScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/EngineeringTerminalScreen.java) 为清晰四标签工业工程工作站（`结构` / `材料` / `任务与蓝图` / `维护`）：100% 保留全部模式、朝向/特殊模块/限速设置、BOM 清单、建造/暂停/恢复/取消/退料领取、蓝图卡片与 3D 预览联动，将旧存档 `MIGRATE` 严格收敛至「维护」页签，消除原始 `"v2_standard"` 内部 ID，并在切换机器或变体时自动刷新 BOM 与清理过期世界全息投影。

### 3. 3D 预览与 JEI 结构界面的舱室高亮系统（Interactive 3D Chamber Highlight）
- **单一数据源设计**：新增 [StructureChamberAnalyzer.java](../../src/main/java/com/mib/modern_industrialization_beyond/structure/StructureChamberAnalyzer.java)，直接从 `UnifiedMultiblockDefinition` 与 `StructureVariant` 的现有 `StructureCell` 派生舱室区域（零重复硬编码坐标表，绝不改动 `MaterialCalculator` BOM），自动识别三类视觉区分色：
  - **核心舱室（紫 `0xA855F7`）**：控制器、并行核心、多核处理器与内部工作空腔（`REQUIRED_AIR`）。
  - **特殊功能舱室（金 `0xFACC15`）**：特殊功能模块环（加热线圈、低温冷却、无尘过滤、维度锚定）与重型机械工作舱。
  - **普通舱室（青 `0x22D3EE`）**：结构玻璃观察窗与可安装仓室接口区。
- **渲染与交互集成**：
  - 更新 [Multiblock3DRenderer.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/Multiblock3DRenderer.java)：启用舱室高亮时对非舱室上下文方块做降亮处理、目标舱室全亮呈现并绘制清晰 3D 线框与空腔半透明边界；支持隐藏非舱室结构方块（隔离模式），且 `pickBlock` 射线拾取同步遵循旋转、缩放、平移、Y 轴分层与隔离状态。
  - 更新 [MultiblockPreviewScreen.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/structure/MultiblockPreviewScreen.java)：新增舱室循环按钮（`OFF -> 全部舱室 -> 逐个舱室 -> OFF`）与 `隔离` 按钮（无舱室结构自动置灰禁用），视口内绘制当前高亮舱室图例，悬停 3D 方块与右侧检查器面板直接展示所属舱室类型、区域、Y 层范围、功能说明与所需材料清单。
  - 更新 [MIBMultiblockJeiRecipe.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiRecipe.java) 与 [MIBMultiblockJeiCategory.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/integration/jei/MIBMultiblockJeiCategory.java)：JEI 工具栏新增 `Chm` 舱室高亮切换按钮并接入 3D 渲染、射线拾取与悬停提示。

### 4. 修复 MI 原生多方块（高级大型蒸汽锅炉、真空冷冻机等）连接纹理平铺感与原生玻璃支持
- **像素级根因定位**：直接对 `modern-industrialization-2.5.13.jar` 内原生贴图（`steel_machine_casing`、`heatproof_machine_casing`、`frostproof_machine_casing`、`bronze_plated_bricks`、`clean_stainless_steel_machine_casing`）执行 16×16 逐像素审计后证实：
  1. MI 外壳边缘铆钉位于第 **2 / 13 像素行与列**，旧版 `NATIVE_BORDER_MARGIN = 2/16` 恰好把铆钉原封不动留在接缝处。
  2. MI 原生外壳具有强烈的左上亮（~220）至右下暗（~95）对角光照梯度，单向 UV 裁剪在相邻方块交界处产生约 120 阶亮度断层，视觉上仍然呈现强烈方格平铺感。
- **彻底修复**：
  - 在 [ConnectedFrameBakedModel.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/visual/ConnectedFrameBakedModel.java) 中实现**六面无关 $C^0$ 连续对称中心区 UV 镜像**（`NATIVE_INTERIOR_BAND = 3/16`，连通方向采用 `nu = 0.5f - Math.abs(rawNu - 0.5f) * 2 * BAND`，将接缝两侧均映射至无铆钉内部第 5 像素 `0.3125`，中心保持 `0.5`，完全消除铆钉残留与对角亮度阶跃），同时在非连通外边缘 100% 保留 MI 原生外框、斜边、铆钉与材质包兼容，并接入 `MultiblockOwnershipIndex.ownerAt(level, ...)`。
  - 在 [MIBVisualRegistry.java](../../src/main/java/com/mib/modern_industrialization_beyond/visual/MIBVisualRegistry.java) 正式注册原版 `minecraft:glass`（`NATIVE_SPRITE_CTM` / `STRUCTURAL_GLASS` / `translucentOrCutout = true`）并补录 MI `bricked_bronze`、`bricked_steel`、`steel_crate` 外壳键，让 MI 储罐及混合玻璃结构获得真实玻璃 CTM 与金属窗框过渡。

---

## 二、自动化与双模式实机 `GameTestServer` 验收结果

| 验证项目 | 实测结果 | 详细说明 |
|---|---|---|
| **Gradle 双端编译 + 最终打包（`check build`）** | **PASS**（12s） | `compileJava`、`compileClientJava`、`compileTestJava`、`jar`、`sourcesJar` 全量 0 错误 |
| **JUnit 5 自动化单元测试** | **57 / 57 PASS**（0 失败 / 0 跳过） | 新增 3 项 0.2.9 专项测试：跨结构边界隔离对称性与 `STRUCTURE_SEAM` 位打包、MI $C^0$ 对称镜像数学连续性与 `structure_seam` 透明像素审计、`TerminalMode.MIGRATE` 隔离与 `AE2LinkStatus` 四态契约 |
| **最终 `0.2.9-alpha` JAR 产物审计** | **PASS** | 主包 `1,947,042` bytes（1,986 条目），源码包 `1,209,639` bytes；25 张过渡贴图（含 4 张 `structure_seam`）及 5 个 0.2.9 新增核心类全部确认入包 |
| **实机 `GameTestServer` 模式一（`AE2=true, JEI=true`）** | **86 / 86 PASS**（`3.444 s`） | 加载 **5,192** 条配方，0 ERROR；覆盖新增 `visual_11`–`visual_14`（相邻 MIB↔MIB 隔离与拆建清理、MI 高级大型蒸汽锅炉 + 双紧贴真空冷冻机 + 相邻 MIB 混合隔离 + `minecraft:glass` CTM、MIB/MI 舱室分析器不改 BOM、工程终端 `legacy_v1` 清理 + 失效 AE2 链接返回 `OFFLINE_OR_OUT_OF_RANGE` + BUILD/REPAIR/DISMANTLE 全流程） |
| **实机 `GameTestServer` 模式二（`AE2=false, JEI=false`）** | **77 / 77 PASS**（`3.065 s`） | 加载 **4,496** 条配方，0 ERROR；确认无 AE2 时终端诚实返回 `AE2LinkStatus.NOT_INSTALLED` 且全部功能安全降级 |
| **GuideME 2.0 真实 AST/注册表全量审计** | **PASS** | **104 页（52 EN / 52 ZH）**、110 `<Recipe>`、68 `<MultiblockShape>`、192 链接，**0 错误** |
| **双语本地化键 1:1 校验** | **PASS** | `en_us.json` / `zh_cn.json` 各 **1,218** 键，差异 `0` |
| **性能回归基准（受控 GameTest 服务端）** | **PASS** | 4× ST（128 线程、65,536 并发）：`0.080–0.270 ms/tick`；100 台 MIB 控制器：待机 `0.137–0.138 ms/tick` / 满载 `0.105–0.175 ms/tick` |

---

## 三、补充调整：临时关闭不同材质方块之间的过渡连接纹理（`cross_material_transitions = false`）

- **配置开关**：在 [MIBClientConfig.java](../../src/main/java/com/mib/modern_industrialization_beyond/config/MIBClientConfig.java) `[visuals]` 下新增 `cross_material_transitions = false`（位于 `config/modern_industrialization_beyond-client.toml`，默认关闭；修改后热重载自动清空 `ConnectedFrameBakedModel` 缓存并刷新世界区块）。
- **已关闭的过渡覆盖规则（默认状态下返回 `Relation.NONE`，`faceTransitions == 0`，不生成任何额外边框/接缝覆盖层）**：
  1. `METAL_SPLICE`：不同材质、不同颜色、不同科技阶段机器外壳之间，以及 MIB 与 MI 外壳之间的金属拼接过渡。
  2. `STRUCTURAL_FLANGE`：机器外壳与结构框架（`structural_frame`/`precision_conveyor_frame`）或 MI 管道外壳之间的法兰过渡。
  3. `GLASS_WINDOW_FRAME`：机器外壳/框架与结构玻璃（`industrial_glass`/`reaction_vessel_glass`/`minecraft:glass`）之间的窗框过渡。
  4. `MODULE_MOUNT`：功能模块/机械工作舱/线圈与外壳之间的安装边框。
  5. `HATCH_BEZEL`：舱室与异材质外壳之间的嵌入式边框。
  6. `STRUCTURE_SEAM`：跨多方块边界的额外黑/深色接缝覆层（边界隔离本身完全保留，两侧直接显示各自干净的原始外框）。
- **100% 保留的原连接与隔离能力**：
  1. 相同材质机器外壳（LV–ST 9 阶工业外壳、旧版机壳、6 套可更换视觉框架）之间的 47 态 CTM 正常连接。
  2. 相同材质结构框架之间、相同结构玻璃与原版 `minecraft:glass` 之间的 CTM 正常连接。
  3. 同一多方块结构内部（含已链接并继承外壳的仓室）正常连接。
  4. 多方块归属识别（`StructureOwnerId` / `MultiblockOwnershipIndex` / `MultiblockOwnershipTracker`）与跨结构边界隔离（`ownerA != ownerB` 严禁 `FULL_CONNECT`）完全保留，紧贴的 MIB↔MIB、MI↔MI、MIB↔MI 绝不错误融合。
  5. MI 原生同类型外壳（锅炉、真空冷冻机、高炉、蒸馏塔等）$C^0$ 对称 CTM 完整保留。
  6. 零修改、零删除任何原始贴图、模型、注册 ID、框架定义及过渡贴图资产（115 张 CTM + 25 张过渡贴图完整留在包内，随时可将 `cross_material_transitions = true` 恢复）。
- **全量复验结果**：`check build` 57/57 JUnit 5 全过；实机 `GameTestServer` 模式一 **86 / 86 通过（`3.129 s`）**、模式二 **77 / 77 通过（`3.132 s`）**，覆盖全部 8 项相邻测试组合与机器功能/多方块成型/结构验证零回归。

---

## 四、诚实验证边界（无头环境披露）

当前执行环境为**无头 CLI / 服务端环境**，无法启动 OpenGL 图形客户端窗口，因此：
- **已严格实证验证**：双端代码编译、57 项 JUnit 5 单元测试、最终 JAR 字节与贴图审计、双模式共 **163 项实机 Minecraft 1.21.1 `GameTestServer`** 逻辑、所有权索引隔离/拆建清理、MI 原生锅炉/冷冻机/玻璃关系、舱室分析器与工程终端实时状态验证。
- **待本地图形化客户端实屏抽检与截图**：需求清单中的 **7 张游戏内图形化客户端实机截图**（紧贴相邻多方块边界隔离、工业工程终端新版四标签界面、3D 预览与 JEI 舱室高亮及悬停提示、MI 高级大型蒸汽锅炉 CTM、MI 真空冷冻机 CTM、MI 与 MIB 紧贴边界隔离、大型多方块整体工业视觉效果）需在具备 OpenGL 的客户端环境中启动实屏复核（推荐一并验证原版渲染器及 Sodium/Iris 场景）。
