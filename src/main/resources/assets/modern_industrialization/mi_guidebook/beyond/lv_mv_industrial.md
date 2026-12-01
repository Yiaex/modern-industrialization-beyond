---
navigation:
  title: "LV & MV Industrialization"
  icon: "modern_industrialization_beyond:large_industrial_assembler"
  parent: modern_industrialization:beyond_progression.md
  position: 2
---

# From LV to the first MV production line

## 1. Use the LV grid to make aluminum and silicon

Build the [Electric Blast Furnace](../electric_age/ebf.md) with heatproof machine casings, two hollow layers of cupronickel coils, item input and output hatches, and an **LV energy input hatch**. Run a tin cable from the LV Steam Turbine's power output to the hatch. Check that the structure is valid and keep the turbine supplied with steam.

- Process bauxite dust into aluminum nuggets at **32 EU/t**. Craft nine nuggets into one ingot and press the ingots into plates. The MV bauxite washing and magnetic separation recipes are later alternatives, not the way to get the first aluminum.
- Process quartz dust and coke dust at **32 EU/t** for silicon dust. Keep some dust for silicon batteries. Smelt some into ingots and press them into plates for the first diodes and transistors. You don't need monocrystalline silicon yet.

<Recipe id="modern_industrialization:electric_age/machine/electric_blast_furnace_asbl" />
<Recipe id="modern_industrialization:hatches/basic/energy_input_hatch" />

## 2. Build a separate MV power line

Make the electronic circuit board with aluminum plates, then complete the electronic circuit with diodes, transistors and analog circuits. The **Advanced Machine Hull** uses steel structural frames, an electronic circuit, silicon batteries, an advanced machine casing and electrum cables. Make one hull for the MV Steam Turbine and another for the first MIB MV machine. Electrum is a gold–silver alloy.

<Recipe id="modern_industrialization:electric_age/hull/advanced_machine_hull_asbl" />
<Recipe id="modern_industrialization:electric_age/machine/mv_steam_turbine_asbl" />

Supply the MV turbine with steam and use **electrum cable** from its power output to the MIB MV machine. Not every MI machine made with an Advanced Machine Hull uses MV power: some still require tin cable. For an MIB example, roast two washed chromite dust in the **Small Roaster** at 48 EU/t to get two chromium dust, with iron dust as a byproduct. The roaster requires no stainless steel; the Small Magnetic Separator uses advanced motors and can wait.

<Recipe id="modern_industrialization_beyond:crafting/small_roaster" />

## 3. Expand MV before moving to HV

- **MV (T2 — 128 EU/t, 1×4)**: Build petrochemical refining (Polyethylene, Synthetic Rubber, Lubricant) and deploy your **first 5 v2 Large Multiblocks** (`Large Assembler`, `Large Macerator`, `Large Compressor`, `Large Cutting Machine`, `Large Mixer`).
- **MV Exclusive Intermediates Gating HV**:
  - Large Macerator (`grinding_tier >= 1`) → **Ultrafine Industrial Slurry Dust**
  - Large Compressor (`pressure_tier >= 1`) → **High-Density Alloy Billet**
  - Large Assembler (`assembly_precision >= 1`) → **Precision Servo Assembly**
  - Combine these with Digital Circuits & Sodium Batteries to forge **HV Turbo Machine Hulls**!
