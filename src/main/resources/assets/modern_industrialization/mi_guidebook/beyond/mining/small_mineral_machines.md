---
navigation:
  title: "Small Mineral Machines & Upgrades"
  icon: "modern_industrialization_beyond:small_vibrating_sifter"
  parent: modern_industrialization:beyond/mining/index.md
  position: 5
item_ids:
  - modern_industrialization_beyond:small_vibrating_sifter
  - modern_industrialization_beyond:small_ore_washer
  - modern_industrialization_beyond:small_magnetic_separator
  - modern_industrialization_beyond:small_flotation_cell
  - modern_industrialization_beyond:small_roaster
  - modern_industrialization_beyond:small_leaching_reactor
  - modern_industrialization_beyond:small_filter_press
  - modern_industrialization_beyond:small_efficiency_motor_upgrade
  - modern_industrialization_beyond:small_energy_module_upgrade
  - modern_industrialization_beyond:small_automation_interface_upgrade
  - modern_industrialization_beyond:small_precision_control_upgrade
  - modern_industrialization_beyond:small_advanced_filter_upgrade
---

# 7 Small Single-Block Mineral Machines & 5 Late-Game Upgrades

MIB introduces a full **single-block mineral beneficiation tier (LV–HV)** sharing the exact same recipe definitions as large modular multiblocks. Small machines remain strictly **1×1 single-block, single-thread (1× parallel)** — ideal for early dispersed workshops and late-game specialized park roles, while large multiblocks remain essential for massive parallel throughput, permanent process memory, AE2 pattern hatches, IV+ multi-threading, and EV–ST high-energy reactions.

## The 7 Small Mineral Processing Machines
| Small Machine | Stage / Base Cap | Unified Role | Paired Large Multiblock |
|---|---|---|---|
| **Small Vibrating Sifter** | LV (32 EU/t) | Dry crystal sizing (Apatite, Fluorite, Graphite, Zircon) | [Large Industrial Sifter](../machines/large_industrial_sifter.md) |
| **Small Ore Washer** | LV/MV (64 EU/t) | Water washing & impurity removal (+wastewater) | [Large Industrial Ore Washer](../machines/large_industrial_ore_washer.md) |
| **Small Magnetic Separator** | MV (64 EU/t) | Iron/Nickel/Chromite/Coltan magnetic enrichment & tailings iron recovery | [Large Flotation & Magnetic Cell](../machines/large_industrial_flotation_cell.md) |
| **Small Flotation Cell** | MV/HV (128 EU/t) | Froth concentration of Nickel/Chromite/Molybdenite | [Large Flotation & Magnetic Cell](../machines/large_industrial_flotation_cell.md) |
| **Small Roaster** | MV (64 EU/t) | Sulfide roasting & thermal oxidation (+Sulfuric Acid recovery) | [Large Industrial Blast Furnace](../machines/large_industrial_blast_furnace.md) |
| **Small Leaching Reactor** | MV/HV (128 EU/t) | Acid leaching (HF, Phosphorus, Lithium, Tungsten) & Flotation Reagent synthesis | [Large Chemical Reactor](../machines/large_industrial_chemical_reactor.md) / [Large Filter Press](../machines/large_industrial_filter_press.md) |
| **Small Filter Press** | MV/HV (128 EU/t) | Brine dewatering & closed-loop wastewater/tailings filtration | [Large Industrial Filter Press](../machines/large_industrial_filter_press.md) |

## Crafting Recipes (LV–MV)
<Recipe id="modern_industrialization_beyond:crafting/small_vibrating_sifter" />
<Recipe id="modern_industrialization_beyond:crafting/small_ore_washer" />
<Recipe id="modern_industrialization_beyond:crafting/small_magnetic_separator" />
<Recipe id="modern_industrialization_beyond:crafting/small_flotation_cell" />
<Recipe id="modern_industrialization_beyond:crafting/small_roaster" />
<Recipe id="modern_industrialization_beyond:crafting/small_leaching_reactor" />
<Recipe id="modern_industrialization_beyond:crafting/small_filter_press" />

## 5 Late-Game Single-Block Upgrade Modules (HV–IV)
Insert one module into the gold-framed **Upgrade Slot** of any small mineral machine to specialize it for endgame industrial parks (**never grants multi-threading**):
- **High-Efficiency Drive Module (HV)**: **2.0× speed**, 2× EU buffer — perfect for remote vein pre-processing outposts.
- **High-Efficiency Power Module (HV)**: **-30% EU cost**, **2.0× max recipe EU/t cap**, 4× EU buffer (256k EU) — unlocks mid-HV/256 EU/t single-block tasks at minimal grid draw.
- **Smart Automation Interface (HV)**: **Auto-pushes output items & fluids** into adjacent chests/tanks/pipes every 5 ticks + **+25% speed** — zero pipe clutter in dense auxiliary stations.
- **Precision Separation Control (EV)**: **+15% flat byproduct probability bonus**, +25% speed, 1.5× EU cap — maximizes rare platinum/gold/rare-earth recovery.
- **Advanced Recovery Filter Module (IV)**: **+25% flat byproduct & closed-loop recovery bonus**, -20% EU cost, 2.0× EU cap — turns small Filter Presses and Magnetic Separators into endgame zero-waste specialists!

<Recipe id="modern_industrialization_beyond:crafting/small_efficiency_motor_upgrade" />
<Recipe id="modern_industrialization_beyond:crafting/small_energy_module_upgrade" />
<Recipe id="modern_industrialization_beyond:crafting/small_automation_interface_upgrade" />
<Recipe id="modern_industrialization_beyond:crafting/small_precision_control_upgrade" />
<Recipe id="modern_industrialization_beyond:crafting/small_advanced_filter_upgrade" />

## Auxiliary Reagent & Closed-Loop Specialty Recipes
<Recipe id="modern_industrialization_beyond:leaching_reactor/flotation_reagent_auxiliary_synthesis" />
<Recipe id="modern_industrialization_beyond:filter_press/mineral_brine_dewatering" />
<Recipe id="modern_industrialization_beyond:filter_press/tailings_slurry_dewatering" />
