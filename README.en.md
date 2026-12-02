# Modern Industrialization: Beyond

[简体中文](README.md) · [Downloads and release notes](https://github.com/Yiaex/modern-industrialization-beyond/releases)

**Modern Industrialization: Beyond (MIB)** is an add-on for Modern Industrialization (MI) on Minecraft 1.21.1. Start with coal and water in a bronze boiler, then run a tin cable from a steam turbine to your first macerator. By the quantum tier, water still feeds the factory. This time you extract fusion fuel from it to power a large electrolyzer that produces UU matter.

**0.4.6-alpha updates multiblock controllers and ME Industrial Pattern Hatches.** Open a controller to see, install or remove overclock upgrades in MI’s native side panel. The hatch uses AE2’s Pattern Provider screen and offers dispatch priority, Pattern Access Terminal visibility and an option to wait for the previous batch to reach ME storage. [Pattern hatches and stock maintenance](src/main/resources/assets/modern_industrialization/mi_guidebook/midgame/permanent_memory_and_ae2.md)

Each of the nine voltage tiers has a Busbar Input Hatch for independent cable networks and a Flux Coupler for straight-line power transfer over up to 16 blocks. The default ST coupler accepts **134,217,728,000,000 EU/t**. [Ratings, recipes and wiring](src/main/resources/assets/modern_industrialization/mi_guidebook/beyond/energy_engineering.md)

## From steam to spacetime

After steam come nine voltage tiers, **LV → MV → HV → EV → IV → LuV → ZPM → QT → ST**. The in-game MI guide includes recipes, process descriptions and multiblock layouts in English and Chinese.

| Stage | What you can build |
| --- | --- |
| Steam through HV | Make your first steel with a coke oven and a steam blast furnace. Set up an LV electric blast furnace for aluminum and silicon dust, then process feedstocks for stainless steel and lubricant. |
| EV through LuV | Distill and desulfurize oil to make diesel. Route the sulfuric acid by-product back to platinum leaching. Turn high-purity silicon into wafers and use photolithography to make chips in a cleanroom, then work toward nano superconductors and multicore processors. |
| ZPM through ST | Use a tokamak and a plasma processing center to make neutron-resistant alloy and a fusion control core. At QT, produce UU matter and concentrate it into dense UU. Spacetime synthesis opens the route to spacetime alloy. |

**Multiblock overclocking in 0.4.3-alpha** makes a full stack of Quantum Upgrades useful at ST. Once one copy of a recipe fits in one tick on a single lane, upgrade power above the casing’s per-lane limit can run more copies of that recipe. Quantum Upgrades unlock at QT and add **2,048,000,000 EU/t** each, up to **64 per slot**. Every additional copy needs its own materials, output space and energy. [Upgrade ladder, installation and ST example](src/main/resources/assets/modern_industrialization/mi_guidebook/beyond/overclock_upgrades.md)

**The 0.4.0-alpha fusion line** can make fuel continuously from ordinary water. Equip a Large Industrial Centrifuge with one reusable fluid pipe and lock its two output hatches. Each 3,000 mB of deuterium supplies the fusion reactor with 1,000 mB of deuterium and 1,000 mB of tritium. Turbine power runs the QT electrolyzer, the quantum manufacturing center and, through a transformer, ST synthesis. In one continuous run with external steam and diesel, 432 fusion batches generated **43.2 billion EU** and the plant produced ordinary UU, dense UU and its first **two spacetime alloy plates**.

## Building and automation

- **Large machines** can run several recipes on independent threads. Parallel cores increase throughput per thread, and permanent process memory can move between controllers.
- **The Industrial Engineering Terminal** provides blueprints, bills of materials, holograms and staged construction. With JEI, inspect a multiblock one layer at a time, locate individual blocks and highlight input and output hatches.
- **AE2 integration** lets ME industrial pattern hatches accept orders and maintain stock. For whole-structure material requests, install Multiblock Viewer 0.2.9 on the client and server. Encode the bill of materials as a processing pattern and have the ME network deliver the blocks to a container. [Download Multiblock Viewer](https://github.com/Yiaex/multiblock-viewer/releases/tag/v0.2.9)

## Installation and upgrades

1. Use Minecraft **1.21.1**, Java **21** and NeoForge. For 0.4.5-alpha, use NeoForge **21.1.267** and Modern Industrialization **2.5.13 or 2.5.14**. MI 2.5.0 passed the energy hatch and overclock tests. Some steam and fusion production tests failed on that older release.
2. Install Modern Industrialization, GrandPower and GuideME. Place the **MIB release JAR** in the `mods` directory and use the same MIB version on the client and server. JEI and AE2 are optional.
3. When upgrading from **0.2.12-alpha or earlier**, back up the world and finish queued AE2 industrial pattern hatch orders in the old version first. [AE2 order migration](docs/overhaul_0_2/AE2_ORDER_OWNERSHIP.md)

<details>
<summary>Request building materials through JEI and AE2</summary>

MIB includes the JEI structure preview. Select a cell to inspect it or select a material name to locate its blocks. For material delivery, use Multiblock Viewer 0.2.9 and AE2 19.2.19 or later in the 19.x series. Open a structure from the ME Pattern Encoding Terminal, choose its variant and tier, then click JEI’s **+** and encode the processing pattern in the terminal. Place the pattern in a provider and put a receiving container on its output face before requesting the materials.

When upgrading from Viewer 0.2.8 or earlier, empty the old dispatcher, finish or cancel its orders and back up the world before moving the receiving container to the provider’s output face.

</details>

Build with JDK 21 by running `./gradlew build` (Windows: `.\gradlew.bat build`). The JAR is written to `build/libs/`. [MIT license](LICENSE) · [Modern Industrialization license and attribution](src/main/resources/META-INF/LICENSE-Modern-Industrialization.txt)
