---
navigation:
  title: "New Ores & Processing Chains"
  icon: "modern_industrialization_beyond:niobium_titanium_ingot"
  parent: modern_industrialization:beyond/mining/index.md
  position: 3
item_ids:
  - modern_industrialization_beyond:lithium_ingot
  - modern_industrialization_beyond:cerium_ingot
  - modern_industrialization_beyond:niobium_ingot
  - modern_industrialization_beyond:tantalum_ingot
  - modern_industrialization_beyond:molybdenum_ingot
  - modern_industrialization_beyond:zirconium_ingot
  - modern_industrialization_beyond:niobium_titanium_ingot
  - modern_industrialization_beyond:hydrofluoric_acid_bucket
---

# 11 Audited New Minerals & Full Two-Tier Refining Chains

Every newly added mineral was audited against Modern Industrialization 2.5.13 to eliminate duplicates (MI's native Monazite, Tungsten, Titanium, Nickel, Bauxite, Uranium, Platinum, and Iridium are reused directly). Every mineral supports **small single-block machines** in LV–HV and scales smoothly into **large modular multiblocks** for parallel throughput, permanent memory, and IV+ multi-threading.

## Master Mineral-to-Machine Matrix
| Mineral | Source Veins & Companions | Small Machine Route (LV–HV) | Large Multiblock Route (HV–ST) | Key Products & Byproducts |
|---|---|---|---|---|
| **Apatite** | Apatite / Phosphate Vein (+Fluorite, Coal) | Vibrating Sifter → Leaching Reactor | Large Sifter → Large Chemical Reactor | Phosphorus Dust, HF Acid, Wastewater |
| **Fluorite** | Fluorite / Hydrothermal Vein (+Apatite, Salt) | Vibrating Sifter → Leaching Reactor | Large Sifter → Large Chemical Reactor | Hydrofluoric Acid, Sulfur, Electronic Etchant |
| **Graphite** | Graphite / Carbon Vein (+Coal, Diamond) | Vibrating Sifter / Ore Washer | Large Sifter → Large Chemical Reactor | Graphite Dust, Carbon, 5% Diamond, Flotation Reagent |
| **Chromite** | Chromite-Iron Vein (+Iron, Nickel, Manganese) | Ore Washer → Magnetic Sep. / Roaster | Large Washer → Large Flotation / Centrifuge | MI Chromium, Iron, Manganese, Wastewater |
| **Molybdenite** | Scheelite-Molybdenite Vein (+Copper, Tungsten) | Ore Washer → Small Roaster / Flotation | Large Blast Furnace / Flotation Cell | Molybdenum Ingot, Copper, Recyclable Sulfuric Acid |
| **Scheelite** | Scheelite-Molybdenite Vein (+Molybdenite, Gold) | Ore Washer → Small Roaster / Leacher | Large Flotation / Chemical Reactor | MI Tungsten, Molybdenum Byproduct |
| **Spodumene** | Bauxite-Spodumene Vein (+Bauxite, Quartz, Tin) | Ore Washer → Roaster / Leaching Reactor | Large Filter Press → Large Electrolyzer | Lithium Carbonate, Lithium Ingot, Aluminum, Tritium |
| **Zircon** | Zircon-Titanium Vein (+Ilmenite/Titanium, Quartz) | Vibrating Sifter → Ore Washer | Large Filter Press → Large Blast Furnace | Zirconium Ingot, Silicon, Titanium Byproduct |
| **Bastnasite** | Rare-Earth Pegmatite Vein (+Monazite, Fluorite) | Small Flotation (Upgraded) | Large Flotation → Large Filter Press / Centrifuge | Rare-Earth Concentrate, Cerium, MI Neodymium, HF |
| **Coltan** | Coltan-Tin Vein (+Tin, Iron, Tantalite) | Magnetic Separator → Leaching Reactor | Large Flotation → Large Blast Furnace (3600K) | Niobium, Tantalum, Nb-Ti Superalloy, Nano Wire |
| **Dimensional Crystal** | End Void Crystal Vein (+Platinum, Iridium) | Vibrating Sifter (Pre-sizing) | Large Filter Press → Quantum Mfg. Center | Dimensional Shard Dust, Platinum, Anchor Modules |

## 1. Fluorite & Apatite → Hydrofluoric Acid & Phosphorus (LV–IV)
Process Fluorite and Apatite in the [Small Leaching Reactor](small_mineral_machines.md) (48 EU/t) or Large Chemical Reactor to synthesize **Hydrofluoric Acid**, **Phosphorus Dust**, and high-yield IV **Electronic-Grade Etchant**.
<Recipe id="modern_industrialization_beyond:leaching_reactor/fluorite_hydrofluoric_leach" />
<Recipe id="modern_industrialization_beyond:leaching_reactor/apatite_phosphoric_leach" />
<Recipe id="modern_industrialization_beyond:chemical_reactor/electronic_etchant_hf_route" />

## 2. Chromite, Molybdenite & Scheelite → Alloys & Sulfuric Acid Loop (MV–HV)
Wash crushed ore in the **Ore Washer**, separate iron/manganese in the **Magnetic Separator**, or roast sulfides directly in the **Small Roaster / Large Blast Furnace** while reclaiming **Sulfuric Acid**.
<Recipe id="modern_industrialization_beyond:ore_washer/chromite_ore_washing" />
<Recipe id="modern_industrialization_beyond:magnetic_separator/washed_chromite_magnetic_separation" />
<Recipe id="modern_industrialization_beyond:industrial_roaster/molybdenite_sulfide_roasting" />
<Recipe id="modern_industrialization_beyond:leaching_reactor/scheelite_acid_digestion" />

## 3. Spodumene & Zircon → Lithium, Zirconium & Tritium Breeding (MV–ZPM)
Wash Spodumene or dewater Mineral Brine in the **Filter Press** to produce **Lithium Carbonate**, then electrolyze into **Lithium Dust** for fusion **Tritium** breeding.
<Recipe id="modern_industrialization_beyond:leaching_reactor/spodumene_dilute_acid_leach" />
<Recipe id="modern_industrialization_beyond:electrolyzer/lithium_electrolysis" />
<Recipe id="modern_industrialization_beyond:centrifuge/lithium_tritium_breeding" />

## 4. Bastnasite, Coltan & Dimensional Crystal → Rare Earths & Nb-Ti Superalloys (IV–ST)
Upgrade concentrates through **Flotation & Magnetic Cells** and **High-Pressure Filter Presses** into **Cerium**, MI **Neodymium**, **Niobium**, **Tantalum**, and **Niobium-Titanium Superalloy** (smelted at 256 EU/t in the Large Industrial Blast Furnace).
<Recipe id="modern_industrialization_beyond:flotation_cell/bastnasite_froth_flotation" />
<Recipe id="modern_industrialization_beyond:centrifuge/rare_earth_separation" />
<Recipe id="modern_industrialization_beyond:chemical_reactor/coltan_hf_separation" />
<Recipe id="modern_industrialization_beyond:blast_furnace/niobium_titanium_superalloy" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/nbti_superconductor_wire_batch" />
<Recipe id="modern_industrialization_beyond:quantum_manufacturing/dimensional_crystal_anchor_module" />

## 5. Zero-Waste Closed-Loop Tailings & Wastewater Recycling
Run **Mineral Wastewater** and **Mineral Tailings Dust** through dedicated small or large **Filter Presses**, **Magnetic Separators**, and **Roasters** to reclaim clean Water, Iron, Copper, Gold, Nickel, Rare-Earth Concentrate, and Sulfuric Acid!
<Recipe id="modern_industrialization_beyond:filter_press/wastewater_closed_loop_recovery" />
<Recipe id="modern_industrialization_beyond:magnetic_separator/tailings_magnetic_recovery" />
<Recipe id="modern_industrialization_beyond:leaching_reactor/tailings_fine_leach_recovery" />
