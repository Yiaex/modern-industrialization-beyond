# Modern Industrialization: Beyond

[简体中文](README.md) · [Downloads](https://github.com/Yiaex/modern-industrialization-beyond/releases)

Modern Industrialization: Beyond (MIB) is a NeoForge add-on for [Modern Industrialization](https://github.com/AztechMC/Modern-Industrialization). It extends industrial progression from steam to spacetime and adds large modular machines and construction tools.

- Large machines support independent recipe threads and transferable permanent process memory.
- The Industrial Engineering Terminal provides bills of materials, blueprints, holograms, and batched construction. The 3D preview can show individual layers and highlight chambers.
- Optional AE2 integration adds ME industrial pattern hatches. Optional JEI integration adds multiblock browsing.

## Installation

Use Minecraft **1.21.1**, Java **21**, and NeoForge. Place the main release JAR in the `mods` folder and use the same version on the client and server. Install Modern Industrialization and its dependencies, GrandPower and GuideME. This version was tested with NeoForge **21.1.267** and Modern Industrialization **2.5.13**.

Finish all queued AE2 industrial pattern hatch orders before upgrading from 0.2.10-alpha or earlier. See [AE2 order ownership](docs/overhaul_0_2/AE2_ORDER_OWNERSHIP.md).

## Build from source

With JDK 21, run `./gradlew build` from the project root (`.\gradlew.bat build` on Windows). The build places the JAR in `build/libs/`. See the [development log](PROGRESS_REPORT.md) for changes and verification by release.

MIB uses the [MIT License](LICENSE). See the [third-party license](src/main/resources/META-INF/LICENSE-Modern-Industrialization.txt) for Modern Industrialization attribution.
