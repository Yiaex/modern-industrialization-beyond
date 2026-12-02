# MIB 0.3.3-alpha · Codex 交接

这是交接基线，不是终局正式版。用户希望从此版接着完善 Minecraft 1.21.1 / NeoForge 的 Modern Industrialization: Beyond（MIB），参考 GTNH 的工业依赖关系，但保留 MI 的玩法与数值体系。后续以可玩的阶段闭环验收，不要每做一点就发一版。

## GitHub 同步与本地复验

公开交接基线为 [v0.3.3-alpha](https://github.com/Yiaex/modern-industrialization-beyond/releases/tag/v0.3.3-alpha)，源码提交 [2e4d399](https://github.com/Yiaex/modern-industrialization-beyond/commit/2e4d3990af79a84afcfeb439502103aed427a04b)。从 0.2.26-alpha 接续的九个交付版本各有独立标签和安装 JAR。0.2.29 的增量补丁直接以 0.2.27 为基线，包含中间的 LuV 处理器进展。

在 Windows / JDK 21 上逐版重建并复跑 JUnit 和两套服务端 GameTest。0.3.3-alpha 通过 63 项 JUnit，启用 AE2 与 JEI 通过 130 项 GameTest，均未安装时通过 115 项。交接包中的完整源码快照已与发布标签逐文件核对，公开安装 JAR 的 SHA-256 与交付原包一致。新版图形客户端实玩及生产存档迁移仍待复验。

获取 [完整交接包](https://github.com/Yiaex/modern-industrialization-beyond/releases/download/v0.3.3-alpha/MIB-0.3.3-alpha.zip) 可查看交付时的 BUILD-INFO、原始补丁和源码快照。下文的原始提交号用于核对这些补丁。各版变更见[开发进度](../PROGRESS_REPORT.md)。

## 1. 从哪里接手

- 仓库：[Yiaex/modern-industrialization-beyond](https://github.com/Yiaex/modern-industrialization-beyond)。公开标签、完整交接包均可用作开发起点。
- ZIP 内 `source.zip` 是完整源码快照，含 Gradle Wrapper、代码、资源、许可证、测试和本交接文档，不含缓存、游戏存档或依赖 JAR。最快的方法：解压到一个新目录，用 Codex 打开。若要保留 Git 历史，优先在现有仓库的**新分支**上应用对应原始提交的补丁。不要覆盖用户本地改动。
- `from-0.3.2-alpha.patch` 对应此前交付的源码提交 `e167e23da7052beb63604b9a3df1415f69e39007`。`from-public-0.2.26-alpha.patch` 对应公开仓库基线 `6ca1f2b91ca2902cf042f8e77f9c7f33739a56fa`。**二选一，不叠加。** 先用 `git status --short`、`git rev-parse HEAD` 核实，在新分支执行 `git apply --check <补丁>`，通过后再应用；不匹配则用独立源码快照对照，人工整合。该版源码的精确提交由 ZIP 内 `BUILD-INFO.txt` 记录。
- 保留所有注册 ID、已有配方 ID、存档数据版本兼容。**小机器升压件叫机器框架 (Machine Frame)，大型多方块结构件叫机器外壳 (Machine Casing)**。原版 MI 英文物品 `Quantum Machine Hull` 就是原版量子机器框架；`Quantum Machine Casing` 是另一个方块。MI 的 Superconductor 对应 MIB 的 QT。
- 依赖与入口：JDK 21、MC 1.21.1、NeoForge 21.1.267、MI 2.5.13、GrandPower 3.0.0、GuideME 21.1.22。测试 JEI 19.25.0.322 和 AE2 19.2.20。MI 2.5.14 仅在旧版做过图形兼容实测，不算本次重新验收。开发依赖由 Gradle 配置拉取，不需要安装旧版本交付包。
- Linux/macOS: `./gradlew build runGameTestServer -Pmib_runtime_jei=true -Pmib_runtime_ae2=true`。Windows: `.\gradlew.bat build runGameTestServer "-Pmib_runtime_jei=true" "-Pmib_runtime_ae2=true"`。第二组把两个开关改为 `false`，验证没有可选模组。游戏测试可能要数分钟；刚初始化的 Gradle 需要联网，不要把临时镜像或跳过依赖下载的参数写进项目。成品在 `build/libs/`，不要把 sources JAR 放进游戏。

## 2. 已完成与验证口径

- 本版新增整线回归和中英指南，没有调高发电量，也没有更改配方或方块 ID。定位：`MIBNativePlasmaGameTests#nativePlasma` 的 `water_to_native_fusion_to_qt_uu`，空场景 `empty_fusion_plant.nbt`；电力结构 helper 在 `MIBEndgameGameTests` 和 `MIBEvPowerGameTests`。上游原料用普通水源、4,000 mB 启动蒸汽、77,079 mB 柴油；奇点是未消耗催化剂。不手工搬运中间液体，不注入 EU。
- 一台电泵 29 次吸水得到 464,000 mB 普通水，纯化为 9,280 mB 重水（末余 280）；富集实产 9,000 mB 氘。先将 3,000 mB 氘送聚变堆，再手动切一次管口方向，把 6,000 mB 送离心机制氚。MI 实际流体管路连续输送；3,000 mB 原版氦等离子体全部烧掉，独立留下 3,000 mB 氢。
- 涡轮经超导线实供 300,000,000 EU；QT 电解机实产 2,000 mB 普通 UU。前两批用去 209,715,200 EU；另 90,284,800 EU 已计入第三批，不是电网库存。第三批仍缺 14,572,800 EU。不是净发电数据、长期负载或全自动分流证明。MIB 高能等离子体是加工原料，不是原版涡轮燃料。
- 整线代码通过完整的 130 项 Minecraft GameTest（带 AE2、JEI），63 项 JUnit；GuideME 104 页、250 配方引用、68 结构场景、212 链接，0 错误。最终命名修订后重跑了包括整线在内的 7 项专项测试与 GuideME。发版构建方式见 `BUILD-INFO.txt`。尚未用 0.3.3 成品在玩家存档实玩。
- 0.3.2 已用真实 0.2.9 / 0.2.26 旧档副本验证：未完成订单和已付能量可继续；堵仓部分交付后重启不重复发料；AE2 两个独立网络的退款不互串。详细见 [旧档验证](SAVE_UPGRADE_VERIFICATION.md)。新 JAR 继承这些代码；此轮没有重开旧档。AE2 结构材料发配由 MIB 结构页配合独立 Viewer 0.2.9 的处理样板实现，材料到容器后原 CPU 自动结单，不发实物回执；不要与 MIB 本体的 ME 工业样板仓、AE2 流体退款混为一谈。

## 3. 接手后优先做什么

1. **定比供料与重启回归。** 让聚变堆与制氚支路独立收料，每循环对账 1,000 mB 直送氘、2,000 mB 送离心。优先试用两条配方锁定的上游支线和定量缓冲；若需要新增分配功能，先保证无 AE2 时仍能搭出。MI 等优先级普通三通按可用容量分流，不保证 1:2。普通输入端不靠配置卡的抽取过滤就能关闭；使用真实隔离/流向，并确认连接。加冷启动、其中一边满仓/堵塞、停机重启、至少多个无人工切换循环的守恒测试；不可丢料、复制或让一支长期饿死。第一批 100M EU 小于一批 UU 的 104,857,600 EU，可加负控：第一脉冲后必须无 UU。
2. **持续供能与真实 ST 负载。** 先测实际稳定功率：完整计量水、重水、氘、氚、等离子体、外部启动燃料和缓冲前后库存，经历数轮后才判断能否维持负载。当前已验证 QT→ST 变压器、时空线缆和首个 ST 合成，但该测试使用预备燃料与材料、1–4 台涡轮；不能按单台 1,048,576 EU/t 的峰值乘台数就宣称可满载。再让联调产线实际运行 QT 浓缩和 ST 合成，报告产量、停机及缓冲变化。
3. **补齐剩余资源与加工链。** 按 [九压路线](INDUSTRIAL_ROADMAP.md) 从低到高补实玩工序；检查 LV 初产铝/硅到 MV 电子件、EV 酸循环与钛链、IV 洁净和 LuV 纳米材料、ZPM 聚变、QT/ST 终局。优先消除「必须先有本级产物才能建首台本级机器」的死锁，用前级能造、能供电才算通过。保留小型机器 MI 体验、配方记忆和每线程独立并行。别用新增方块数量代替可玩的工艺。
4. **兼容性底线。** 不操作用户真实存档；在副本上测试旧版升级、服务端无 JEI/AE2、客户端 JEI 预览及 CTM。AE2 退款按原仓 UUID 和维度隔离；“同一个舱原地改接另一 AE2 网络时仍有退款”和非正常断电多文件落盘未验证。不要把这些写成已修复。客户端验证重点是 ST 线缆、舱室遮罩、相邻结构连接、拖拽松手不跳配方。

## 给 Codex 的首条任务（可直接复制）

> 在独立分支接手这份 MIB 0.3.3-alpha 源码。先读 `docs/CODEX_HANDOFF.md`、`docs/INDUSTRIAL_ROADMAP.md` 和 `docs/SAVE_UPGRADE_VERIFICATION.md`，跑通 JDK 21 基线。第一项做普通水→聚变产线的自动定比分流：不靠人工切换、不把普通三通当定量阀，用冷启动、多轮供料、堵塞和重启测试物料守恒。接着测真实 ST 负载的持续供能，不以峰值代替实测。保留存档和 ID；机器框架用于小机器升压、机器外壳用于搭多方块。独立推进，完成一个可验证的里程碑再合并发版，不要覆盖我的本地改动，不要碰真实存档或自动推送。
