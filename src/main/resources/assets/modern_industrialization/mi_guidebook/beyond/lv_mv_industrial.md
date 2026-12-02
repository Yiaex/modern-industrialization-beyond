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

## 3. Make the first stainless steel

1. Use a native MI Electric Mixer to combine **6 iron dust, 1 chromium dust, 1 nickel dust and 1 manganese dust** into 9 stainless steel dust (2 EU/t). Invar also matches the iron and nickel in this input. Use the stainless steel dust recipe transfer to lock the mixer before the first batch. If setting slots manually once you have stainless steel dust, lock one output to it and lock the spare output to empty. Raw nickel can be macerated directly. If you need manganese, the Small Roaster's washed-chromite recipe can yield manganese dust as a **30% byproduct**. Keep it and run more batches if needed.
2. Smelt stainless steel dust in the same **Cupronickel Electric Blast Furnace** used for the first aluminum, at **32 EU/t**. The product is a **hot stainless steel ingot**, not a finished ingot.
3. Build the native [Vacuum Freezer](../midgame/stainless_steel.md) from aluminum-era parts. Use frostproof casings, item input and output hatches, and an **LV energy input hatch** on tin cable. Cool the hot ingot at **32 EU/t**. The recipe requires neither fluid input nor the HV MIB Large Vacuum Freezer.

<Recipe id="modern_industrialization:alloy/mixer/stainless_steel/dust" />
<Recipe id="modern_industrialization:materials/stainless_steel/blast_furnace/dust" />
<Recipe id="modern_industrialization:materials/stainless_steel/vacuum_freezer/hot_ingot" />

## 4. Prepare for the first HV hull

The first MV large machines run with a single thread and up to four simultaneous recipe copies. Start with the three below, then expand into cutting, mixing and petrochemicals as you need them.

Keep some **stainless steel dust** for billets instead of smelting it all. The Large Industrial Macerator (grinding tier ≥ 1) makes ultrafine industrial slurry dust from steel and aluminum dust. The Large Industrial Compressor (pressure tier ≥ 1) uses four slurry dust and two stainless steel dust to yield two high-density alloy billets at **64 EU/t**.

Save **creosote** from the steam-age Coke Oven. The coal and coal-dust coke recipes can give 500 mB of creosote with a 50% chance per batch. Mix **500 mB creosote + one redstone** at **2 EU/t** for 500 mB lubricant. With default MI settings, an alternative is to centrifuge compostable items for plant oil and mix 1,000 mB plant oil with one redstone. Neither route needs a Distillation Tower.

One **64 EU/t** batch in the Large Industrial Assembler (assembly precision ≥ 1) uses **100 mB lubricant** and produces **both** servos for one HV Turbo Machine Hull. Add a billet, a digital circuit, two sodium batteries, a turbo machine casing and two aluminum cables. Both the crafting table and the assembler require the servos and billet.

<Recipe id="modern_industrialization:materials/mixer/lubricant" />
<Recipe id="modern_industrialization_beyond:assembler/precision_servo_assembly" />
<Recipe id="modern_industrialization_beyond:compressor/high_density_alloy_billet" />
<Recipe id="modern_industrialization:electric_age/hull/turbo_machine_hull_asbl" />

## Budget for the first MV hull

Reserve eleven aluminum plates and four silicon dust. Eight plates surround a Basic Machine Hull to form the advanced casing. The other three plates go into the Electronic Circuit Board. Use two silicon dust for each of the two Silicon Batteries. Finish the Electronic Circuit with diodes, transistors and analog circuits, then fit it and the batteries to the casing with the structural frames and electrum cables.

<Recipe id="modern_industrialization:electric_age/circuit/craft/electronic_circuit_board_asbl" />
<Recipe id="modern_industrialization:electric_age/battery/silicon_battery_asbl" />
