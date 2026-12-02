---
navigation:
  title: "Energy Engineering & Balance"
  icon: "modern_industrialization_beyond:st_energy_input_hatch"
  position: 7
---

# Energy Engineering & Multi-Energy-Hatch Balance

## Starter steam: from coal and water to power

Put water and solid fuel into a [bronze or steel boiler](../steam_age/bronze_boiler.md). Steam only starts after the boiler heats up. Use a [fluid pipe](../steam_age/pipes.md) to carry the steam to the turbine. Connect both pipe ends and use the wrench to set the boiler-side end to **Extract** and the turbine-side end to **Insert**. A new endpoint starts in Insert mode. The boiler's auto-output switch alone does not push steam into an MI fluid pipe. Keep the water line separate from the steam line. Run a tin cable from the LV turbine's marked power output to a low-voltage machine.

<Recipe id="modern_industrialization:steam_age/bronze/boiler_asbl" />
<Recipe id="modern_industrialization:steam_age/steel/boiler_asbl" />

| Component | Maximum rate with the default MI settings |
| --- | ---: |
| Bronze boiler at full heat | 8 mB of steam/t |
| Steel boiler at full heat | 16 mB of steam/t |
| LV Steam Turbine on tin cable | 32 EU/t |
| MV Steam Turbine on electrum cable | 128 EU/t |

Steam turbines produce one EU per mB of regular steam. A bronze boiler can start a low-draw LV recipe but cannot continuously feed a turbine at its 32 EU/t nameplate. Four hot bronze boilers or two hot steel boilers are the theoretical steam minimum for full-rate LV, with no margin for heat-up or interruptions. Run lower-draw recipes first, or size a larger steam supply before expecting full load. A tank can smooth short interruptions; it doesn't increase sustained production.

**Turbine names indicate voltage, not steam pressure.**

**Troubleshoot in order:** check for water and fuel, then check steam in the boiler and turbine, then check the turbine's output face and cable tier. If the machine runs but repeatedly pauses, compare its EU/t draw against delivered steam, not the turbine label.

## Sizing an ordinary steam line for MV and HV

The native [Large Steam Boiler](../electric_age/large_steam_boiler.md) is rated for up to **256 mB/t** at full heat. It can supply an MV turbine or a smaller HV load, but can't continuously supply the full **512 EU/t** of the native single-block HV Steam Turbine.

The **Advanced Large Steam Boiler** is rated for up to **1,024 mB/t** of ordinary steam at full heat. It upgrades the regular boiler with pumps, large pumps and electronic circuits. Its heatproof casing, bronze plated bricks and bronze pipe machine casings do not require HV parts. Plan for continuous water, fuel, and pipe extraction capacity. These figures are rated limits, not guaranteed flow at the turbine, and excess heat is lost when the boiler is underused.

Use **ordinary steam** for the single-block HV turbine, not high-pressure steam. Run **aluminum cable** from the output face to an HV energy input hatch. The turbine's 512 EU/t rating is not the maximum recipe rating of an MIB HV structure.

Place the water input, fuel input and steam output hatches in the heatproof bottom layer. Keep the water line separate. Set the fluid pipe at the steam output to **Extract**, and its turbine endpoint to **Insert**, just as on the bronze boiler.

In the default build, a cold coal-and-water start through this setup ran **two consecutive 256 EU/t deuterium batches** after warming. It did not need prefilled steam or energy. This tests a 256 EU/t load, not continuous 512 EU/t output from the turbine or 1,024 mB/t from the boiler.

<Recipe id="modern_industrialization:electric_age/machine/advanced_large_steam_boiler_asbl" />
<Recipe id="modern_industrialization:electric_age/machine/hv_steam_turbine_asbl" />

## Native EV power: start with creosote

An HV→EV transformer changes the cable tier, not the available generation. For a separate EV source, build MI's **Large Diesel Generator**. The controller needs an HV Diesel Generator, a Highly Advanced Machine Hull, a Processing Unit, two titanium gears, two advanced pumps and two advanced motors.

<Recipe id="modern_industrialization:electric_age/machine/large_diesel_generator_asbl" />
<Recipe id="modern_industrialization:hatches/highly_advanced/energy_output_hatch" />

Build the generator three blocks wide, three high and four deep. Put the fluid input hatch at either side of one of the two middle slices, at the controller's height. At the center of the back face, use an **EV energy output hatch**, and sneak-right-click its outward face with an MI wrench. Use annealed copper cable from that face to the EV energy inputs. With just these two hatches, the rest of the structure takes 23 Solid Titanium Machine Casings and 10 Titanium Machine Casing Pipes, not including the controller. If the hatch fills but the loads stay empty, check the hatch's marked output face before adding more fuel.

You can start with ordinary MI creosote. Save it as a byproduct of the coal-dust recipe in the Steam Coke Oven: the recipe can give 500 mB, but not every run does. The stock fuel table gives the large generator **320 EU/mB** for creosote and **800 EU/mB** for diesel. It can use fuel to charge the hatches ahead of demand. This example is not proof of the generator's full rated output or a self-sustaining fuel supply.

## Refine diesel and save the acid

Keep the sulfuric light and heavy fractions from MI's **Distillation Tower** in separate tanks. With three output layers, the standard crude oil recipe gives 500 mB sulfuric light fuel, 200 mB sulfuric heavy fuel and 300 mB sulfuric naphtha per bucket. Plan for **60 buckets of crude oil** to get the first 12 buckets of sulfuric heavy fuel this way. This is a recipe budget, not measured tower throughput.

The native Chemical Reactor handles both recipes at LV. In each batch combine **12,000 mB of one sulfuric fraction and 2,000 mB hydrogen**. Keep the 12,000 mB clean fuel and the 2,000 mB sulfuric acid apart. In the native Mixer, combine 5,000 mB clean light fuel and 1,000 mB clean heavy fuel for **6,000 mB diesel**. Save the leftover fuel for later mixes. Leave room in both Chemical Reactor outputs; a blocked acid outlet will also stop fuel production.

After the first platinum electrolysis, keep its 8,100 mB of returned acid. Adding **900 mB of refinery acid** makes enough for the next raw platinum leach. The two desulfurization batches yield 4,000 mB of acid in total, so the first top-up leaves 3,100 mB. Keep startup acid separate: a first platinum leach still needs 9,000 mB.

<Recipe id="modern_industrialization:petrochem/distillation/crude_oil_full" />
<Recipe id="modern_industrialization:petrochem/sulfuric_purification/light_fuel" />
<Recipe id="modern_industrialization:petrochem/sulfuric_purification/heavy_fuel" />
<Recipe id="modern_industrialization:oil/mixer/diesel" />

## Busbar Input Hatches and Flux Couplers

At each tier from LV through ST, upgrade a **standard Energy Input Hatch** into a **Busbar Input Hatch** at a crafting table. Use the busbar to craft a **Flux Coupler** of the same tier. QT uses MI’s Superconductor Energy Input Hatch as its base. Both fit multiblock positions that accept energy inputs.

**Busbar Input Hatches** receive power on all six faces from cables at or below their voltage. To combine circuits, bring independent networks to different faces and keep cables of the same type apart. One MI network carries at most eight times its tier voltage per tick. An LV tin cable network carries 256 EU/t, so two independent loaded networks deliver 512 EU/t to a single LV busbar.

**Flux Couplers** have a cyan aperture. Once installed in a formed machine, the aperture draws from a same-tier source along its axis. Sneak-use an MI wrench on the desired face to aim it, including up and down. Place the endpoints 1–16 blocks apart, measured between block centers, with only air in between. Aim a matching MI energy output at the aperture, or set up a standalone coupler of the same tier with its aperture facing the receiver. Charge the standalone unit through any of its five other faces. The installed unit can also receive wired power on those five faces.

| Tier | Busbar input (EU/t) | Coupler input (EU/t) |
| --- | ---: | ---: |
| LV | 512 | 2,048 |
| MV | 4,096 | 16,384 |
| HV | 65,536 | 262,144 |
| EV | 1,048,576 | 4,194,304 |
| IV | 16,777,216 | 134,217,728 |
| LuV | 268,435,456 | 4,294,967,296 |
| ZPM | 8,589,934,592 | 274,877,906,944 |
| QT | 262,144,000,000 | 8,388,608,000,000 |
| ST | 4,194,304,000,000 | 134,217,728,000,000 |

A busbar stores **60 ticks** of rated input and a coupler stores **32 ticks**. These figures use default voltages. The item tooltip shows the configured rating and capacity. Every cable face and the link share the receiver’s tick limit. The source loses exactly the EU delivered. A charged buffer supports short bursts. Continuous processing requires an upstream supply that can keep up.

**ST example.** Twenty precharged MI Superconductor Storage Units held 12,800,000,000,000 EU each. They charged a standalone ST coupler facing the assembler’s ST coupler three blocks away. The first link tick delivered 134,217,728,000,000 EU. With an ST parallel core, 64 Quantum Upgrades and a stocked quantum-upgrade order, one thread produced 128,000 upgrades on its first cold tick and used 67,109,132,435,456 EU. At full process memory, two consecutive ticks produced 128,512 and 128,513 upgrades, respectively, for 67,377,567,891,456 EU each. Work already paid toward the next upgrade accounts for the difference of one.

<Recipe id="modern_industrialization_beyond:crafting/lv_busbar_input_hatch" />
<Recipe id="modern_industrialization_beyond:crafting/lv_flux_coupling_hatch" />
<Recipe id="modern_industrialization_beyond:crafting/st_busbar_input_hatch" />
<Recipe id="modern_industrialization_beyond:crafting/st_flux_coupling_hatch" />

## Energy hatches and multithreading

- **64-bit `long` Safe Power Architecture**: All EU calculations across LV (`32 EU/t`) through ST (`1,024,000,000 EU/t`, capacity > 600 billion EU) use clamped 64-bit `long` arithmetic with zero overflow.
- **Fair Multithread Power Distribution**: Under insufficient power, active logical threads receive strictly proportional energy shares — never starving slower or lower-priority threads.
- **Multiple hatches share the load.** The casing sets the per-operation power limit and recipe tier. The structure’s base rating is the per-lane limit times the lanes per thread and the thread count. Once an upgraded multiblock can complete an operation in one tick, it can draw additional hatch energy for more copies of that recipe. A manually configured machine power cap applies to the whole draw.
