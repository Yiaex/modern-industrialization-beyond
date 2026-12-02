---
navigation:
  title: "HV & EV Heavy Industry"
  icon: "modern_industrialization_beyond:industrial_assembly_line"
  parent: modern_industrialization:beyond_progression.md
  position: 3
---

# T3 HV & T4 EV Heavy Industry

## First useful HV circuit

Make [turbo machine hulls](lv_mv_industrial.md) with the MV billet and servo recipes. Budget more than one: the native HV Steam Turbine and HV Energy Input Hatch each use a turbo hull; the Large Industrial Electrolyzer uses one in its controller and another in its HV parallel core. That excludes structural casings.

Use [ordinary steam](energy_engineering.md) in the native HV Steam Turbine. Run **aluminum cable** from its marked power output to the **HV Energy Input Hatch**. For a meaningful first load, build the **Large Industrial Electrolyzer**, install an **Electrode Array** at its module position and connect fluid input and output hatches. Begin with one recipe copy and keep the output tank free. The MIB heavy-water enrichment recipe accepts 1,000 mB of heavy water and produces 1,000 mB of deuterium at **256 EU/t**. The native single-block electrolyzer has a separate lower-power route with a different yield.

Start collecting heavy water before building the machine. The native electric centrifuge at **32 EU/t** returns only 20 mB heavy water per bucket of ordinary water, so plan buffer space and processing time.

<Recipe id="modern_industrialization:electric_age/machine/hv_steam_turbine_asbl" />
<Recipe id="modern_industrialization:hatches/turbo/energy_input_hatch" />
<Recipe id="modern_industrialization_beyond:crafting/large_industrial_electrolyzer" />
<Recipe id="modern_industrialization_beyond:crafting/electrode_array" />
<Recipe id="modern_industrialization:materials/centrifuge/heavy_water" />
<Recipe id="modern_industrialization_beyond:electrolyzer/industrial_deuterium_enrichment" />

## Prepare the first EV machine hull

- **Cadmium:** Process monazite dust in the native electric centrifuge. Three batches take 27 dust and return 9 cadmium dust, plus neodymium and yttrium. Each cadmium battery needs **two** cadmium dust.
- **Copper and batteries:** Budget at least **19 annealed copper cables**, four cadmium batteries, four platinum plates and 1,500 mB PVC for one hull through the native processing-unit board recipe. This counts the batteries and board, not any machine, power line or other processing-unit components.
- **PVC:** React acetylene with hydrochloric acid in the native Chemical Reactor to make vinyl chloride. Then polymerize it with tiny chromium dust. Three batches turn 1,500 mB vinyl chloride and three tiny chromium dust into 2,100 mB PVC. Use your earlier chromite line for the chromium.
- **Platinum:** Mine raw platinum from rare deposits in the nickel–chromite or tungsten–molybdenite veins. Leach with sulfuric acid, centrifuge the solution, then electrolyze it. Collect the sulfuric acid output for reuse. Smelt the recovered dust into hot ingots and cool them in the native Vacuum Freezer before pressing into plates.
- Assemble the processing unit, then use it with the batteries, casing, HV electrode array, rotor casing and annealed copper cables in the EV hull recipe. Both the crafting table and the assembler require the electrode array and rotor casing.

<Recipe id="modern_industrialization:materials/centrifuge/mozanite_dust" />
<Recipe id="modern_industrialization:electric_age/battery/cadmium_battery_asbl" />
<Recipe id="modern_industrialization:oil/chemical_reactor/vinyl_chloride" />
<Recipe id="modern_industrialization:petrochem/polymerization/vinyl_chloride_chromium" />
<Recipe id="modern_industrialization:electric_age/circuit/assembler/processing_unit_board" />
<Recipe id="modern_industrialization:electric_age/hull/highly_advanced_machine_hull_asbl" />

### Start the platinum acid loop

For the initial 10,000 mB of sulfuric acid, centrifuge two buckets of lava for sulfur dust and electrolyze 12,000 mB water for 4,000 mB oxygen. Mix the oxygen with 20 sulfur dust and another 4,000 mB water in the Chemical Reactor. Keep the 8,000 mB hydrogen byproduct for making hydrochloric acid.

Feed 9,000 mB of acid to the first raw platinum. Purifying and electrolyzing all nine buckets returns **8,100 mB sulfuric acid** and makes **27 tiny platinum dust**. Combine the return with 900 mB from the startup stock to leach the second raw platinum. At those yields, two raw platinum give six full dust and leave **8,200 mB of acid** total. Leave room for the acid output before turning on the electrolyzer. Smelt at **128 EU/t** in an Electric Blast Furnace with Kanthal coils or better and an input hatch that can deliver that power. Select the Kanthal structure in the furnace controls when changing from Cupronickel. Cool the hot ingots at 32 EU/t, then compress them into plates.

<Recipe id="modern_industrialization:materials/chemical_reactor/sulfuric_acid" />
<Recipe id="modern_industrialization:materials/chemical_reactor/platinum_sulfuric_solution" />
<Recipe id="modern_industrialization:materials/centrifuge/purified_platinum_sulfuric_solution" />
<Recipe id="modern_industrialization:materials/electrolyzer/platinum_tiny_dust" />

## Power the first EV load from HV

A native **HV to EV Transformer** lets you use existing HV generation. Connect **aluminum cable** to the HV side and run **annealed copper cable** from the marked EV output to the EV input hatch. The transformer changes cable tier; it does not create energy. A single native HV steam turbine still supplies at most 512 EU/t, before any shortfall in steam supply.

The Large Distillation Tower can turn 2,000 mB crude oil into 500 mB photoresist and 500 mB carbon vapor precursor at **512 EU/t** with tower height level ≥ 2. Start with one recipe copy, and leave separate room for both outputs.

<Recipe id="modern_industrialization:electric_age/transformer/hv_ev/up_asbl" />
<Recipe id="modern_industrialization_beyond:distillation_tower/high_purity_lithography_cracking" />

## Expand into heavy industry
- **HV (T3 — 1,024 EU/t, 1×8)**: Deploy the **Large Industrial Blast Furnace** (upgrade coils 1800K → 2700K → 3600K Nichrome), **Large Vacuum Freezer**, **Large Electrolyzer** (`electrode_tier >= 1`), **Large Centrifuge** (`rotor_tier >= 1`), and **Large Chemical Reactor** (`pressure_tier >= 1`, synthesizing **Electronic-Grade Etchant**!).
- **EV (T4 — 8,192 EU/t, 1×16 — Strictly Single-Threaded)**:
  - Scale **Large Distillation Tower** to height 7–11 (`tower_height >= 2`) for simultaneous **Photoresist Fluid** & **Carbon Vapor Precursor** cracking.
  - Scale **Industrial Assembly Line** to length 7–11 (`assembly_stations >= 2`) to mass-produce **IV Precision Machine Hulls**, **Cleanroom Filter Modules**, and the **IV Precision Manufacturing Center**!

## The first titanium plate from bauxite

Macerate ten bauxite ore into thirty crushed dust, then macerate the crushed dust again. Feed thirty bauxite dust to an electrolyzer in three lots. Collect twelve aluminum dust and nine tiny titanium dust. Craft the tiny dust into one titanium dust, smelt it in a Kanthal electric blast furnace, cool the hot ingot in a vacuum freezer and press the cooled ingot into a plate.

<Recipe id="modern_industrialization:materials/electrolyzer/bauxite" />
