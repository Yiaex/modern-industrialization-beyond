---
navigation:
  title: "Steam Age Overhaul"
  icon: "modern_industrialization_beyond:bronze_industrial_frame"
  parent: modern_industrialization:beyond_progression.md
  position: 1
---

# From Bronze Steam to LV

## 1. Make coke dust before steel

Set up bronze machining and a [Coke Oven](../steam_age/coke_oven.md). Run the oven on steam. For boiler hookup and steam budgets, see [Energy Engineering](energy_engineering.md). You can put coal dust into the oven for coke dust, or grind the coke it makes from coal. Keep some coke dust: it goes into furnace seals, your first steel, and raw synthetic oil.

## 2. Build the Steam Blast Furnace

Use bronze plates and rods to craft Bronze Industrial Frames. Combine fire clay bricks with **coke dust** to make two Refractory Gaskets. **You do not need rubber yet.**

<Recipe id="modern_industrialization_beyond:crafting/refractory_gasket" />

Use the frames and gaskets to make the controller. See [Your First Steel](../steam_age/steel.md) for the full structure and hatch positions. Put uncooked steel dust in the item input, supply steam through the fluid input, and collect the steel from the item output.

<Recipe id="modern_industrialization:steam_age/fireclay/steam_blast_furnace" />

## 3. Make rubber, then generate LV power

Mix coke dust with water for raw synthetic oil. Add a second fluid input hatch for the raw oil, separate from the steam supply, and a fluid output hatch for the refined oil. Mix refined oil with paper to make Rubber Sheets. Combine the sheets with tin wire to insulate your first tin cables.

Craft Basic Machine Hulls from a steel casing, bronze frames, an analog circuit, redstone batteries, and tin cables. Use one hull for the LV Steam Turbine and another for your first LV machine. Pipe steam into the turbine and connect it to your machine with tin cable.

<Recipe id="modern_industrialization:electric_age/hull/lv_machine_hull_asbl" />
<Recipe id="modern_industrialization:electric_age/machine/lv_steam_turbine_asbl" />
