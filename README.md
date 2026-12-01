# Modern Industrialization: Beyond

[English](README.en.md) · [下载](https://github.com/Yiaex/modern-industrialization-beyond/releases)

Modern Industrialization: Beyond（MIB）是 [Modern Industrialization](https://github.com/AztechMC/Modern-Industrialization) 的 NeoForge 附属模组，将工业进度从蒸汽时代扩展至时空级，并提供大型模块化机器及工程建造工具。

- 大型机器支持独立配方线程与可迁移的永久工艺记忆。
- 工业工程终端提供材料清单、蓝图、全息投影和分批施工。3D 结构预览可分层查看并高亮舱室。
- 可选 AE2 集成提供 ME 工业样板仓。可选 JEI 集成提供多方块结构浏览。

## 安装

在 Minecraft **1.21.1**、Java **21** 和 NeoForge 环境中，将发布页的主 JAR 放入 `mods` 目录。客户端和服务端使用同一版本。需要 Modern Industrialization 及其前置 GrandPower、GuideME。本版本以 NeoForge **21.1.267** 和 Modern Industrialization **2.5.13** 验证。

从 0.2.10-alpha 或更早版本升级时，请先清完 AE2 工业样板仓订单。具体见 [AE2 订单归属](docs/overhaul_0_2/AE2_ORDER_OWNERSHIP.md)。

## 从源码构建

使用 JDK 21，在项目根目录运行 `./gradlew build`，Windows 使用 `.\gradlew.bat build`。成品在 `build/libs/`。各版本的变更和验证结果见 [开发进度](PROGRESS_REPORT.md)。

MIB 采用 [MIT 许可](LICENSE)。Modern Industrialization 的许可与署名见 [第三方许可](src/main/resources/META-INF/LICENSE-Modern-Industrialization.txt)。
