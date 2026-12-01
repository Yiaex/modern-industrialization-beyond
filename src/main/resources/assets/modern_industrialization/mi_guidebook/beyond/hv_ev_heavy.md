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

## Expand into heavy industry
- **HV (T3 — 1,024 EU/t, 1×8)**: Deploy the **Large Industrial Blast Furnace** (upgrade coils 1800K → 2700K → 3600K Nichrome), **Large Vacuum Freezer**, **Large Electrolyzer** (`electrode_tier >= 1`), **Large Centrifuge** (`rotor_tier >= 1`), and **Large Chemical Reactor** (`pressure_tier >= 1`, synthesizing **Electronic-Grade Etchant**!).
- **EV (T4 — 8,192 EU/t, 1×16 — Strictly Single-Threaded)**:
  - Scale **Large Distillation Tower** to height 7–11 (`tower_height >= 2`) for simultaneous **Photoresist Fluid** & **Carbon Vapor Precursor** cracking.
  - Scale **Industrial Assembly Line** to length 7–11 (`assembly_stations >= 2`) to mass-produce **IV Precision Machine Hulls**, **Cleanroom Filter Modules**, and the **IV Precision Manufacturing Center**!
