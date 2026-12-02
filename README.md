# Modern Industrialization: Beyond

[English](README.en.md) · [下载](https://github.com/Yiaex/modern-industrialization-beyond/releases)

Modern Industrialization: Beyond（MIB）是 [Modern Industrialization](https://github.com/AztechMC/Modern-Industrialization) 的 NeoForge 附属模组，将工业进度从蒸汽时代扩展至时空级，并提供大型模块化机器及工程建造工具。

- 大型机器支持独立配方线程与可迁移的永久工艺记忆。
- 工业工程终端提供材料清单、蓝图、全息投影和分批施工。3D 结构预览可分层查看并高亮舱室。
- 可选 AE2 集成提供 ME 工业样板仓。可选 JEI 集成提供多方块结构浏览。

## 安装

在 Minecraft **1.21.1**、Java **21** 和 NeoForge 环境中，将发布页的主 JAR 放入 `mods` 目录。客户端和服务端使用同一版本。需要 Modern Industrialization 及其前置 GrandPower、GuideME。本版以 NeoForge **21.1.267** 验证，Modern Industrialization **2.5.13** 和 **2.5.14** 均可用。不必为修复时空线缆而升级 MI。

从 0.2.12-alpha 或更早版本升级时，请先清完 AE2 工业样板仓订单。具体见 [AE2 订单归属](docs/overhaul_0_2/AE2_ORDER_OWNERSHIP.md)。

### JEI 结构预览与 AE2 材料发配

JEI 内置的 MIB 多方块预览不需要独立结构预览模组。点击模型检查格位；再次点击或点空白处取消。点击材料名称定位，左键点图标查配方，右键查用途；悬停材料可按 JEI 收藏键，按 Esc 返回源结构页。

想从 MIB 结构页发配材料，还需在客户端和服务端安装 [独立 Multiblock Viewer 0.2.9](https://github.com/Yiaex/multiblock-viewer/releases/tag/v0.2.9) 和兼容的 AE2（19.2.19 起的 19.x）。从 ME 样板编码终端打开所需 MIB 结构页，选好变体、档位和外观框架，点击 JEI 的 **＋** 填入加工样板，再用终端原生编码。把样板放进兼容供应器，接好容器，以「〈结构名〉· 材料发配请求」下单。容器收齐后原合成 CPU 自动结单，不产生实体回执。流动格与预览水流不额外计量。

如从独立 Viewer 0.2.8 或更早版本升级，先用旧版清空旧材料发配器暂存材料、完成或取消相关订单并备份，再把接收容器迁到样板供应器的输出面。MIB 自身的工程终端和工业样板仓不受该迁移影响。

## 从源码构建

使用 JDK 21，在项目根目录运行 `./gradlew build`，Windows 使用 `.\gradlew.bat build`。成品在 `build/libs/`。各版本的变更和验证结果见 [开发进度](PROGRESS_REPORT.md)。继续开发可从 [Codex 交接文档](docs/CODEX_HANDOFF.md) 开始。

MIB 采用 [MIT 许可](LICENSE)。Modern Industrialization 的许可与署名见 [第三方许可](src/main/resources/META-INF/LICENSE-Modern-Industrialization.txt)。

[0.3.3-alpha 开发交接与后续验收](docs/CODEX_HANDOFF.md)
