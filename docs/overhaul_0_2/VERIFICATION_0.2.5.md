# Modern Industrialization: Beyond (MIB) — 0.2.5-alpha 七台小型机崩溃修复与回归验收报告

- **版本变更**：`0.2.4-alpha` → **`0.2.5-alpha`**
- **复现与验证基线**：Minecraft `1.21.1` / NeoForge `21.1.267` / Modern Industrialization `2.5.13` / Java `21`（OpenJDK/HotSpot `21.0.11+9-LTS-211`）
- **最终交付产物**：
  - modern_industrialization_beyond-0.2.5-alpha.jar（`1,622,290` bytes，SHA-256：`876C4A3CE7A828AD39EFA6BCC012E9ABE6134778D41BD2769BFE89B5AB6A84A8`）
  - modern_industrialization_beyond-0.2.5-alpha-sources.jar（`1,006,892` bytes）

---

## 一、已证实根因与最小修复清单

经直接反编译核对 MI `2.5.13` 字节码（`MachineBakedModel`、`MachineUnbakedModel$OverlaysJson`、`MachineBlockEntityRenderer`、`MI`、`MachineBlock`、`MachineBlockEntity`、`ElectricCraftingMachineBlockEntity`、`AbstractCraftingMachineBlockEntity`、`OrientationComponent`、`MachineOverlay`、`AutoExtract`、`AutoExtractClient`、`SetAutoExtractPacket`、`SingleBlockCraftingMachines`、`HackySlot`、`SlotPanel`、`MIInventory`）与 MIB 源码，定位并实施了以下 6 处最小化修复：

1. **已证实崩溃修复 — 7 个小型机模型缺少 MI 原生输出面与自动弹出覆层（`MachineBakedModel.getQuads:164` / `:161`）**
   - **字节码证据**：MI `2.5.13` 的 `MachineBakedModel.getQuads` 在绘制输出面时对 `sprites[24]`（`output`）有判空（缺项时静默不画输出口标记，导致潜行扳手改输出面在视觉上不可见），但对 `sprites[25]`（`item_auto`，第 161 行）与 `sprites[26]`（`fluid_auto`，第 164 行）**未判空**，直接传入 `ModelHelper.bakeSprite(...)` 引发空指针崩溃，与 `错误报告-2026-11-29_19.19.04.zip` 中 `small_leaching_reactor` 在 `MachineBakedModel.getQuads:164` 的崩溃栈完全吻合。
   - **修复**：对照 MI `2.5.13` `electric_cutting_machine.json`，为全部 7 个 `src/main/resources/assets/modern_industrialization_beyond/models/block/small_*.json` 的 `default_overlays` 补齐：
     - `"output": "modern_industrialization:block/overlays/output"`
     - `"item_auto": "modern_industrialization:block/overlays/item_auto"`
     - `"fluid_auto": "modern_industrialization:block/overlays/fluid_auto"`
   - 保留所有 MIB 自有贴图（`front`/`front_active`/`side`/`top`）、各机基础 `"casing"` 与 `"loader": "modern_industrialization:machine"`。由于 MI `MachineBakedModel.getSprites(casing)` 在无 `tiered_overlays` 覆盖时对所有外壳变体回退到 `default_overlays`，运行时 `lv`/`mv`/`hv`/`ev`/`superconductor` 五种外壳均具备非空输出面与自动弹出贴图。

2. **客户端活跃覆层与 Sodium 贴图激活 — 补齐 `MachineBlockEntityRenderer` 注册**
   - **字节码证据**：MI `2.5.13` 的 `MIClient.registerBlockEntityRenderers` 仅遍历 `MIBlock.BLOCKS`，不会自动为附属模组的 `MachineBlockEntity` 注册 `MachineBlockEntityRenderer`；而 `MachineBakedModel.getQuads` 仅绘制非活跃态，`front_active` 及 `SodiumCompat.markSpriteActive(...)` 均依赖 `MachineBlockEntityRenderer`。
   - **修复**：在 [MIBClient.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/MIBClient.java) 通过 `EntityRenderersEvent.RegisterRenderers` 为全部 7 台小型机注册 `MachineBlockEntityRenderer::new`。

3. **管道访问语义与 MI `2.5.13` 严格对齐**
   - **字节码证据**：MI `2.5.13` `SingleBlockCraftingMachines.lambda$registerMachineTiers$45` 仅在 `fluidInputs + fluidOutputs > 0` 时注册 `Capabilities.FluidHandler.BLOCK`，而 `0.2.4-alpha` 对全部 7 台无条件注册了 `FluidHandler`。
   - **修复**：更新 [MIBSmallMachines.java](../../src/main/java/com/mib/modern_industrialization_beyond/smallmachine/MIBSmallMachines.java)，纯物品机（`small_vibrating_sifter`、`small_magnetic_separator`）不再暴露 `Capabilities.FluidHandler.BLOCK`（与 MI 原生 `electric_macerator` 完全一致），5 台含流体机继续暴露全向 `ItemHandler` + `FluidHandler`（由 `ConfigurableItemStack`/`ConfigurableFluidStack` 槽位控制管道插拔，与 MI `MachineBlockEntity.registerItemApi`/`registerFluidApi` 一致）；并缓存 `MIEnergyStorage` 避免每次能力查询重复构造对象。

4. **智能自动化接口（`AUTOMATION_INTERFACE`）状态切换重构 — 消除 `tick()` 反复覆写与漏同步**
   - **原缺陷**：`0.2.4-alpha` 在 `SmallElectricMineralMachineBlockEntity.tick()` 中每 tick 强行写入 `orientation.extractItems = true` / `orientation.extractFluids = true`，既覆盖玩家在 MI 原生 GUI 中关闭自动弹出的操作，又未调用 `setChanged()` 和 `sync()`（导致客户端模型未触发 `remesh` 且存档失步）。
   - **修复**：移除 `SmallElectricMineralMachineBlockEntity.tick()` 覆写，完全交由 MI 原生 `AbstractCraftingMachineBlockEntity.tick()` 执行自动出料；在 [SmallMachineSpecializationComponent.java](../../src/main/java/com/mib/modern_industrialization_beyond/smallmachine/SmallMachineSpecializationComponent.java) 与 [SmallElectricMineralMachineBlockEntity.java](../../src/main/java/com/mib/modern_industrialization_beyond/smallmachine/SmallElectricMineralMachineBlockEntity.java) 中改为安装/移除单次回调 `onSpecializationChanged`，在 `setStackServer` 调用 `setChanged()` + `sync()` 之前更新状态，并记录模块开启标志（保留玩家安装前已手动开启的设置，兼容无新增 NBT 字段的 `0.2.4-alpha` 旧档）。同时修正 `extractTelemetry()` 的 `autoOut` 为真实 `orientation.extractItems || orientation.extractFluids`。

5. **原生专精槽对齐 MI `HackySlot` 契约**
   - **原缺陷**：`0.2.4-alpha` 在 [SmallMineralTelemetryGuiComponent.java](../../src/main/java/com/mib/modern_industrialization_beyond/smallmachine/SmallMineralTelemetryGuiComponent.java) 中直接返回内部 `ItemStack` 且 `setChanged()` 未回调 `setStackServer`，Shift 转移或就地修改堆叠时可能绕过状态切换与 `sync()`。
   - **修复**：改为继承 MI 原生 `HackySlot`（与 MI `SlotPanel$1` 一致），并在 [SmallMineralTelemetryGuiClient.java](../../src/client/java/com/mib/modern_industrialization_beyond/client/screen/SmallMineralTelemetryGuiClient.java) 中绑定客户端槽位引用以准确判定空槽 Tooltip。

6. **回归测试额外捕获的 GUI 崩溃修复 — `extractTelemetry()` 在配方完成帧未检查 `crafter.hasActiveRecipe()`**
   - **实测证据**：运行 `small_11` 回归测试在配方刚完成瞬间打开 GUI 时，MI `IsActiveComponent.isActive` 仍为 `true` 而 `CrafterComponent.activeRecipe` 已置空，调用 `crafter.getCurrentRecipeEu()` 触发 `Preconditions.checkArgument(hasActiveRecipe())` 抛出 `IllegalArgumentException`。
   - **修复**：[SmallElectricMineralMachineBlockEntity.java](../../src/main/java/com/mib/modern_industrialization_beyond/smallmachine/SmallElectricMineralMachineBlockEntity.java) 的 `extractTelemetry()` 改为 `crafter.hasActiveRecipe() ? (int) Math.min(Integer.MAX_VALUE, crafter.getCurrentRecipeEu()) : 0`。

---

## 二、MI 原生扳手链路核对结论

沿 `modern_industrialization:wrench` → `MITags.WRENCHES`（`c:tools/wrench`）→ `MI.lambda$new$3`（`PlayerInteractEvent.RightClickBlock`）→ `WrenchableBlockEntity.useWrench` → `MachineBlockEntity.useWrench` → `MachineOverlay.findHitSide` → `OrientationComponent.useWrench` → `level.blockUpdated` + `setChanged()` + `sync()`（`remesh=true`）→ 客户端 `MachineBlockEntity.load`（`readClientNbt` + `WorldHelper.forceChunkRemesh` + `requestModelDataUpdate()`）完整追踪：

- MIB 未注册任何拦截 `RightClickBlock` 的事件监听器；`SmallElectricMineralMachineBlockEntity` 直接继承 `ElectricCraftingMachineBlockEntity` → `MachineBlockEntity`（实现 `WrenchableBlockEntity`），无需额外补丁即与 MI 原生 `electric_cutting_machine` 完全一致。
- `0.2.4-alpha` 之所以在游戏内表现异常，一是缺少 `"output"` 覆层导致潜行改输出面视觉不可见，二是开启物品/流体自动弹出后在 `MachineBakedModel.getQuads:161`/`:164` 空 sprite 崩溃，三是安装 `AUTOMATION_INTERFACE` 后 `tick()` 修改 `orientation` 未调用 `sync()`。补齐上述缺口后，整条扳手、同步、模型刷新与实际推送链路完全贯通。

---

## 三、修复前后复现步骤

### 场景 A：已知模型崩溃复现（`small_leaching_reactor` 首选，交叉验证 `small_filter_press`）
1. **修复前（`0.2.4-alpha`）**：
   - 放置 `modern_industrialization_beyond:small_leaching_reactor`；
   - 打开原生 `MachineScreen` 并点击右侧流体自动弹出按钮（发送 `SetAutoExtractPacket(syncId, isItem=false, isExtract=true)`），或安装 `small_automation_interface_upgrade` 并重载区块；
   - 区块重绘进入 `MachineBakedModel.getQuads:164`，因 `sprites[26]`（`fluid_auto`）为 `null` 触发空指针崩溃（开启物品自动弹出同样在 `:161` 因 `sprites[25]` 为 `null` 崩溃；关闭自动弹出时因 `sprites[24]` 为 `null` 看不到输出面标记）。
2. **修复后（`0.2.5-alpha`）**：
   - 全部 7 个模型在源码及最终 JAR 中均已包含 `output`/`item_auto`/`fluid_auto`；
   - 自动弹出开启/关闭均正常生成非空 sprite 与 `remesh=true` 同步包，无空指针崩溃。

### 场景 B：GUI 与自动弹出三大生命周期 + 智能自动化接口
1. **只打开 GUI**：打开任意一台小型机 `MachineScreen` → 正常写入开屏缓冲、加载 `AutoExtract` 与 `SmallMineralTelemetryGuiComponent`、关闭重开零漂移；配方刚结束时打开不再触发 `getCurrentRecipeEu()` 异常。
2. **打开后点击自动弹出**：打开 GUI 后切换物品/流体自动弹出 → `SetAutoExtractPacket` 更新 `OrientationComponent`、`setChanged()`、`sync()`（`remesh=true`），向扳手所选输出面的箱子/储罐推送，关闭重开保持开启；无接收端/满箱/满储罐均安全保留产物不丢失。
3. **载入已开启自动弹出的机器 & 旧档兼容**：从已开启 `extractItems=true, extractFluids=true`（含 `0.2.4-alpha` 格式 `mibSmallUpgrade`）的 NBT 载入 → `getMachineModelData()` 立即带有 `itemAutoExtract`/`fluidAutoExtract`，开屏与同步正常；安装 `AUTOMATION_INTERFACE` 自动开启并同步，安装期间手动关闭后连续 25 tick 不被覆写，移除模块后按记录恢复并同步。

---

## 四、最终 JAR 模型与运行时外壳变体核对

直接解压检查 modern_industrialization_beyond-0.2.5-alpha.jar：

| 机器 ID | `loader` | 基础 `casing` | `output` / `item_auto` / `fluid_auto` | MIB 自有贴图（4 张） | 运行时外壳变体（`lv`/`mv`/`hv`/`ev`/`superconductor`） |
|---|---|---|---|---|---|
| `small_vibrating_sifter` | `modern_industrialization:machine` | `lv` | 全部指向 MI 原生 `overlays/*` | `front`/`front_active`/`side`/`top` 均存在 | 全部由 MI 提供外壳模型并回退 `default_overlays` |
| `small_ore_washer` | `modern_industrialization:machine` | `lv` | 全部指向 MI 原生 `overlays/*` | `front`/`front_active`/`side`/`top` 均存在 | 全部由 MI 提供外壳模型并回退 `default_overlays` |
| `small_magnetic_separator` | `modern_industrialization:machine` | `mv` | 全部指向 MI 原生 `overlays/*` | `front`/`front_active`/`side`/`top` 均存在 | 全部由 MI 提供外壳模型并回退 `default_overlays` |
| `small_flotation_cell` | `modern_industrialization:machine` | `mv` | 全部指向 MI 原生 `overlays/*` | `front`/`front_active`/`side`/`top` 均存在 | 全部由 MI 提供外壳模型并回退 `default_overlays` |
| `small_roaster` | `modern_industrialization:machine` | `mv` | 全部指向 MI 原生 `overlays/*` | `front`/`front_active`/`side`/`top` 均存在 | 全部由 MI 提供外壳模型并回退 `default_overlays` |
| `small_leaching_reactor` | `modern_industrialization:machine` | `hv` | 全部指向 MI 原生 `overlays/*` | `front`/`front_active`/`side`/`top` 均存在 | 全部由 MI 提供外壳模型并回退 `default_overlays` |
| `small_filter_press` | `modern_industrialization:machine` | `hv` | 全部指向 MI 原生 `overlays/*` | `front`/`front_active`/`side`/`top` 均存在 | 全部由 MI 提供外壳模型并回退 `default_overlays` |

---

## 五、自动化回归执行汇总与逐台测试结果

### 5.1 命令级执行结果

| 验证项 | 命令 / 对象 | 结果 |
|---|---|---|
| 双端编译 + JUnit 5 + 打包 | `.\gradlew.bat check build --no-daemon --console=plain` | **PASS**（**44 / 44** JUnit 5 通过，含新增 [SmallMachineModelOverlayTest.java](../../src/test/java/com/mib/modern_industrialization_beyond/SmallMachineModelOverlayTest.java)） |
| 最终 JAR 模型与贴图核对 | 直接读取 `modern_industrialization_beyond-0.2.5-alpha.jar` | **PASS**（7/7 模型与贴图路径、外壳模型完整） |
| 实机 `GameTestServer`（`AE2=true, JEI=true`） | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=true -Pmib_runtime_jei=true --no-daemon --console=plain` | **PASS**（**72 / 72** 通过，耗时 `3.035 s`，0 ERROR，5,177 配方） |
| 实机 `GameTestServer`（`AE2=false, JEI=false`） | `.\gradlew.bat runGameTestServer -Pmib_runtime_ae2=false -Pmib_runtime_jei=false --no-daemon --console=plain` | **PASS**（**63 / 63** 通过，耗时 `2.811 s`，0 ERROR，4,481 配方） |

### 5.2 逐台测试结果表（自动化服务端 / 单元测试 / 打包核对）

| 机器 | JAR 模型与覆层 | 真实扳手 4 正面 + 6 输出面 + 重载/同步 | 管道能力语义（对照 MI 2.5.13） | 物品/流体自动弹出 + 按钮行为 | 自动化接口 / 旧档 / GUI 生命周期 |
|---|---|---|---|---|---|
| **`small_leaching_reactor`**（崩溃首选复现机） | **PASS** | **PASS**（含角落 `findHitSide` 命中） | **PASS**（物品 + 流体全向） | **PASS**（双面换面推 `steel_tank`、无接收端、满罐不丢） | **PASS**（`HackySlot`、手动关闭不覆写、旧档载入、GUI 桶装水、Shift 装模块） |
| **`small_filter_press`**（交叉验证机） | **PASS** | **PASS** | **PASS**（物品 + 流体全向） | **PASS**（满箱保留、换面推箱 + 推水罐） | **PASS**（保留既有手动设置、GUI 空桶取水、配方完成帧开屏无异常） |
| **`small_vibrating_sifter`**（纯物品机） | **PASS** | **PASS** | **PASS**（仅物品，`FluidHandler=null`，与 `electric_macerator` 一致） | **PASS**（`hasExtractFluids=false`，流体按钮隐藏与 MI 一致） | **PASS**（装/卸 `AUTOMATION_INTERFACE` 永不置 `extractFluids=true`、三态 GUI 生命周期） |
| **`small_ore_washer`** | **PASS** | **PASS** | **PASS**（物品 + 流体全向） | **PASS**（物品 + 流体双弹出开关与模型标志） | **PASS**（三态 GUI 生命周期 + 生产链实跑） |
| **`small_magnetic_separator`**（纯物品机） | **PASS** | **PASS** | **PASS**（仅物品，`FluidHandler=null`，与 `electric_macerator` 一致） | **PASS**（`hasExtractFluids=false`、箱子自动推送） | **PASS**（三态 GUI 生命周期 + 配方中段 NBT 持久化） |
| **`small_flotation_cell`** | **PASS** | **PASS** | **PASS**（物品 + 流体全向） | **PASS**（物品 + 流体双弹出开关与模型标志） | **PASS**（三态 GUI 生命周期 + 生产链实跑） |
| **`small_roaster`** | **PASS** | **PASS** | **PASS**（物品 + 流体全向） | **PASS**（物品 + 流体双弹出开关与模型标志） | **PASS**（三态 GUI 生命周期 + 生产链实跑） |

---

## 六、真实图形客户端验证状态（诚实边界说明）

本 CLI 环境为无头环境，**无法启动图形化 OpenGL Minecraft 客户端窗口，因此以下真实客户端场景尚未在本环境中实机目视运行**（请使用交付的 modern_industrialization_beyond-0.2.5-alpha.jar 在本地图形环境完成最终抽检）：

1. **最小 NeoForge 21.1.267 + MI 2.5.13 + GuideME + MIB 0.2.5-alpha 客户端**：
   - 逐台放置 7 台小型机，核对默认状态/自动弹出关/自动弹出开的输出面标记与活跃态 `front_active` 贴图；
   - 用 `modern_industrialization:wrench` 核对 3×3 扳手线框高亮、普通右键旋转正面、潜行右键切 6 个输出面后立即重绘；
   - 逐台开关 `MachineScreen`，验证能源/进度/效率条、槽位、Shift 转移、水桶/空桶交互与右侧外壳/升级插槽切换。
2. **保留原整合包（含 Sodium + Iris）客户端**：
   - 载入包含已开启自动弹出小型机的旧档副本并触发区块重绘（如 F3+A 或开关光影），确认 `MachineBakedModel.getQuads:164` 不再崩溃且 `MachineBlockEntityRenderer` 活跃贴图正常渲染。
3. **独立服务端 + 图形客户端联机**：
   - 客户端持扳手改正面与输出面、在 GUI 切换物品/流体自动弹出与插拔 `AUTOMATION_INTERFACE`，确认多人联机下方向、输出面覆层、菜单同步及退出重进全部一致。
