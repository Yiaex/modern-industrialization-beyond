# Modern Industrialization: Beyond

[简体中文](README.md) · [Downloads](https://github.com/Yiaex/modern-industrialization-beyond/releases)

Modern Industrialization: Beyond (MIB) is a NeoForge add-on for [Modern Industrialization](https://github.com/AztechMC/Modern-Industrialization). It extends industrial progression from steam to spacetime and adds large modular machines and construction tools.

- Large machines support independent recipe threads and transferable permanent process memory.
- The Industrial Engineering Terminal provides bills of materials, blueprints, holograms, and batched construction. The 3D preview can show individual layers and highlight chambers.
- Optional AE2 integration adds ME industrial pattern hatches. Optional JEI integration adds multiblock browsing.

## Installation

Use Minecraft **1.21.1**, Java **21**, and NeoForge. Place the main release JAR in the `mods` folder and use the same version on the client and server. Install Modern Industrialization and its dependencies, GrandPower and GuideME. Tested with NeoForge **21.1.267** and Modern Industrialization **2.5.13** and **2.5.14**. An MI upgrade is not needed to fix the spacetime cable.

Finish all queued AE2 industrial pattern hatch orders before upgrading from 0.2.12-alpha or earlier. See [AE2 order ownership](docs/overhaul_0_2/AE2_ORDER_OWNERSHIP.md).

### JEI structure previews and AE2 material dispatch

The built-in JEI preview does not require Multiblock Viewer. Click the model to inspect a cell; click it again or click empty space to deselect. Click a material name to locate it, left-click its icon for recipes, or right-click for uses. Use JEI's bookmark key while hovering a material, and Esc to return from a lookup.

For dispatch from an MIB page, install [standalone Multiblock Viewer 0.2.9](https://github.com/Yiaex/multiblock-viewer/releases/tag/v0.2.9) and AE2 (19.2.19 or newer within 19.x) on both client and server. Open the MIB page from an ME Pattern Encoding Terminal, choose the variant, tier and frame, click JEI's **+**, then use the terminal's native Encode button. Insert the pattern in a compatible provider, put a receiving container on its output face, and request the named structure's material dispatch. The original crafting CPU closes the order once delivery finishes, with no physical receipt. Flowing cells and inferred preview water take no additional buckets.

If upgrading standalone Viewer 0.2.8 or older, use the old release to empty any legacy dispatcher, finish or cancel its orders, and back up the world. Then move the receiving container to the pattern provider's output face. This is separate from MIB's Engineering Terminal and Industrial Pattern Hatch.

## Build from source

With JDK 21, run `./gradlew build` from the project root (`.\gradlew.bat build` on Windows). The build places the JAR in `build/libs/`. See the [development log](PROGRESS_REPORT.md) for changes and verification by release.

MIB uses the [MIT License](LICENSE). See the [third-party license](src/main/resources/META-INF/LICENSE-Modern-Industrialization.txt) for Modern Industrialization attribution.

[0.3.3-alpha development handoff and verification priorities (Chinese)](docs/CODEX_HANDOFF.md)
