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
4. Route the enriched deuterium to the fuel-pairing centrifuge described below. The stock reactor burns the resulting isotope pair and produces helium plasma. MIB High-Energy Plasma is used in manufacturing.

Buffer fuel before starting the downstream load. With one electric pump, pumping the feedwater for three fusion batches takes at least 29 strokes before processing and transport. The turbine's rating is not the sustained power of the entire line.

## Automatic fuel pairing and QT power

Feed all the enriched deuterium into a second Large Industrial Centrifuge. Put one ordinary MI fluid pipe in an item input hatch and lock the controller to the recipe below. The pipe stays in the hatch. For every 3,000 mB of deuterium, the centrifuge reserves 1,000 mB for the reactor and processes the remaining 2,000 mB into 1,000 mB of tritium. Each cycle costs 92,160 EU at 256 EU/t.

<Recipe id="modern_industrialization_beyond:centrifuge/paired_fusion_fuel" />

Fit two fluid output hatches and lock one to deuterium and one to tritium. Run a separate extraction pipe from each to its own reactor input. Leave both routes connected. Give hydrogen its own reactor outlet and send MI helium plasma to a plasma turbine. Keep the centrifuge input separate from its deuterium output so the reserved fuel reaches the reactor.

Connect the turbine to a QT energy hatch with superconducting cable. Lock the Large Industrial Electrolyzer to bulk UU and insert one reusable Singularity. One fusion batch supplies 100 million EU; one UU batch takes 104,857,600 EU. With prepared startup steam and diesel, three fuel pairs supply 300 million EU and produce 2,000 mB of UU. The remaining 90,284,800 EU pays part of the next batch.

## Sharing a fusion grid with ST synthesis

One pump supplied water to the line. One plasma turbine powered three machines on a shared electrical grid over 406,672 ticks from cold start. The plant processed 64,800,000 mB water and burned 432,000 mB helium plasma. Gross generation was 43.2 billion EU, about 106,230 EU/t averaged from cold start. The pump drew 413,317 mB steam and the four upstream diesel generators drew 11,002,523 mB diesel in total.

The electrolyzer produced four buckets of ordinary UU. The quantum center used them and two prepared Quantum Compute Cores to make eight dense crystals and two buckets of dense UU. The ST center received four of those crystals, the dense fluid and eight prepared neutron-resistant alloy plates. Its first operation produced two spacetime alloy plates and 500 mB each of liquid antimatter and spacetime flux. The remaining power was divided between machine progress and storage. Allow storage for surplus power and the hydrogen coproduct when sizing a shared line.
