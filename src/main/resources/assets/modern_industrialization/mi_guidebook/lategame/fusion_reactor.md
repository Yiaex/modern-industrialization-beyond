---
navigation:
  title: "Fusion & Large Fusion Reactor"
  icon: "modern_industrialization:fusion_reactor"
  position: 302
  parent: modern_industrialization:endgame.md
item_ids:
  - modern_industrialization:fusion_reactor
  - modern_industrialization:plasma_turbine
  - modern_industrialization_beyond:large_fusion_reactor
---

# Fusion & Large Fusion Reactor

## Progression Rebinding
In **Modern Industrialization: Beyond**, Fusion technology is anchored in the **LuV → ZPM (Fusion Industrial Age)** milestone:
- **Fusion Chamber** requires **LuV Nano Machine Frame**, **Nano Superconductor Wire**, and **Superalloy Heating Coils (5400 K)**;
- **Vanilla Fusion Reactor** requires **ZPM Fusion Machine Frame** and **Fusion Control Cores** (assembler crafting enforces the `ZPM` tier condition).

<Recipe id="modern_industrialization:electric_age/machine/fusion_reactor_asbl" />

## ZPM Large Fusion Reactor (MIB)
Unlocked at the LuV Nanomaterial Manufacturing Center, the **ZPM Large Fusion Reactor** uses **Cryogenic Flux Cooling Modules (Level 2)** to fuse Deuterium and Tritium into **High-Energy Plasma**, required for Neutron-Resistant Alloys and Quantum Compute Cores.

<GameScene zoom="1.8" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:large_fusion_reactor" />
</GameScene>

<Recipe id="modern_industrialization_beyond:nano_manufacturing/large_fusion_reactor" />

## Plasma Turbine
<GameScene zoom="2" interactive={true} fullWidth={true}>
    <MultiblockShape controller="plasma_turbine" />
</GameScene>

The Plasma Turbine converts Helium Plasma into EU at 100 kEU/mB.

## Getting fusion fuel from ordinary water

1. Place eight water source blocks around an electric water pump at its own height. Power it with an LV Steam Turbine and tin cable. Set the fluid pipe to extract from the pump and insert into the receiving hatch.
2. Feed a Large Industrial Centrifuge locked to the stock **Heavy Water** separation recipe. Each 1,000 mB of water yields 20 mB of heavy water. Buffer enough water for a full batch before starting. A multicore processor does not split one recipe across several threads on one controller.
3. Pipe the heavy water to a Large Industrial Electrolyzer with an electrode module. Lock it to the MIB **Industrial Deuterium Enrichment** recipe (1,000 mB heavy water to 1,000 mB deuterium). The stock heavy-water recipe has a different yield and also needs an oxygen outlet.
4. Split the deuterium supply between the stock Fusion Reactor and another centrifuge. Lock that centrifuge to **Industrial Tritium Separation** (1,000 mB deuterium to 500 mB tritium). Feed deuterium and tritium to separate reactor inputs. Give hydrogen a separate outlet and send **stock helium plasma** to the turbine. MIB **High-Energy Plasma** is a manufacturing material, not fuel for that turbine.

Buffer fuel before starting the downstream load. With one electric pump, pumping the feedwater for three fusion batches takes at least 29 strokes before processing and transport. The turbine's rating is not the sustained power of the entire line.


## Commissioning the QT electrolyzer

For a three-batch start, send the first 3,000 mB of deuterium directly to the reactor, then route the next 6,000 mB only to the tritium centrifuge. Use separate tanks or switch which pipe endpoint can insert. Do not rely on an unconfigured tee to divide fluid in the right ratio. Connect the turbine to a QT energy input hatch with Superconductor Cable, and lock the QT electrolyzer to **Bulk UU-Matter** with one Singularity as a reusable catalyst.

A cold-start trial with steam for the pump and diesel for the upstream machines and reactor produced 2,000 mB UU-Matter on that grid. The turbine generated 300 million EU; the first two batches used 209,715,200 EU. The remaining 90,284,800 EU went into the unfinished third batch as progress, not stored power. The trial switched the deuterium route once and did not reuse the generated power to run the earlier stages.
