---
navigation:
  title: "ZPM: Tokamak Fusion & Plasma"
  icon: "modern_industrialization_beyond:large_fusion_reactor"
  parent: modern_industrialization:beyond_progression.md
  position: 6
---

# T7: ZPM Fusion & Plasma Industrial Age (8 Threads × 128 Parallel)
<GameScene zoom="1.0" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:large_fusion_reactor" />
</GameScene>

## Enter ZPM from the LuV nano center

Use one LuV nano center, a single copy per recipe and a **65,536 EU/t** power cap. First make a LuV multicore processor (320 ticks), then a ZPM machine hull (300 ticks). The hull needs no liquid. Move those two parts to the item input of the same nano center, add 4 nano superconductor wires, 2 superalloy coils and 500 mB carbon vapor precursor to make the plasma processing controller (400 ticks).

For all three recipes combined, prepare **2 LuV hulls, 1 IV multicore processor, 12 nano superconductor wires, 8 nanotube fibers, 2 superalloy coils and 1,000 mB precursor**. This does not include building the new multiblock. At base speed the three batches consume **66,846,720 EU** over 1,020 work ticks. The tested layout started empty: four native Large Diesel Generators through a shared annealed copper line and two native EV input hatches, with **21,200 mB diesel per generator**. Keep the new controller separate from the completed structure and its higher power requirements.

<Recipe id="modern_industrialization_beyond:nano_manufacturing/zpm_machine_hull" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/plasma_processing_center" />

## Fusion makes plasma, not electricity


- Build the iconic **11×5×11 Hollow Tokamak Large Fusion Reactor** (`magnetic_confinement >= 1` + `cooling_level >= 2`) to fuse Deuterium + Tritium into massive **High-Energy Plasma** output.
- In the **ZPM Plasma Processing Center** (`coil_temperature >= 5400K` + `magnetic_confinement >= 1`), forge **Neutron-Resistant Alloy Plates**, **Fusion Control Cores**, **9000K Plasma Coils**, **Quantum Compute Matrices**, and **Quantum Compute Cores** (unlocking the rebound Quantum tier!), plus late-game plasma deep mineral synthesis!

## Make the first batch of high-energy plasma

The Tokamak shape needs **16 Cryogenic Flux Cooling Modules** and **39 Magnetic Confinement Coils** in the structure, in addition to the parts consumed crafting the controller. Lower-grade cooling modules do not substitute. A **LuV parallel core** and a matching ZPM casing in the optional processor slot are enough for one recipe at a time.

To run one batch without a ZPM generator, install **11 EV input hatches** in the bottom casing ring. Connect them to four Large Diesel Generators by annealed copper cable. Set the power cap to **524,288 EU/t**, parallel to 1, and lock the standard High-Energy Plasma recipe. Before adding both isotopes, charge every inlet to **4,915,200 EU**. The tested setup charged them from empty using **16,896 mB diesel per generator** and no other source.

Add **500 mB deuterium and 500 mB tritium** through separate fluid input hatches. At base speed the reactor uses **52,428,800 EU** in 100 work ticks, producing **1,000 mB high-energy plasma** and leaving 1,638,400 EU in its input hatches. In the test the generators were out of fuel before work began. This is one buffered batch. Recharge before repeating; this does not power the more demanding high-yield recipe or generate net electricity.

<Recipe id="modern_industrialization_beyond:large_fusion/high_energy_plasma" />

## Turn actual fusion plasma into components

Start with **1,500 mB deuterium**. Feed 1,000 mB into a formed **HV Large Industrial Centrifuge** with rotor tier 1 or higher. Lock the industrial tritium separation recipe: one batch takes 180 ticks at **256 EU/t** and yields **500 mB tritium**. Put that actual output and the spare 500 mB deuterium into the two Tokamak fluid input hatches.

Build the ZPM Plasma Processing Center with **16 installed 5,400 K Superalloy Coils** and **16 Magnetic Confinement Coils** in its structure. It needs a separate charge of **52,428,800 EU** for its first alloy-and-core batch. The tested center used the same eleven-hatch EV storage design as the Tokamak on its own cable line. Set the center to single parallel and **262,144 EU/t**. Add 4 tungsten plates and 2 nano superconductor wires, then move **500 mB of the plasma you made** from the Tokamak output to the center's fluid input. The center runs for 200 work ticks and makes **2 neutron-resistant alloy plates and 1 fusion control core**. The other 500 mB plasma remains at the Tokamak.

The complete test started with prepared deuterium, diesel, structure parts and the two solid recipe inputs. The three separate circuits supplied 104,903,680 EU of work. Fluid was moved between actual hatches, not spawned, but the test does not require automation or claim continuous power.

<Recipe id="modern_industrialization_beyond:centrifuge/industrial_tritium_separation" />
<Recipe id="modern_industrialization_beyond:plasma_processing/neutron_alloy_and_fusion_core" />
