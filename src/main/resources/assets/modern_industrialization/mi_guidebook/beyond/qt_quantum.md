---
navigation:
  title: "QT: Quantum & Dense UU"
  icon: "modern_industrialization_beyond:quantum_manufacturing_center"
  parent: modern_industrialization:beyond_progression.md
  position: 7
---

# T8: QT Quantum Industrial Age (16 Threads × 256 Parallel)
<GameScene zoom="1.3" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:quantum_manufacturing_center" />
</GameScene>

- Construct the 7×7×7 **QT Quantum Manufacturing Center** (`quantum_compute_tier >= 1`) and **QT Large Matter Replicator Factory** (strict anti-bypass blacklist blocks all ZPM/QT/ST progression milestones!).
- Condense UU-Matter into **Dense UU-Matter Crystals** & **Dense UU-Matter Fluid** to forge **ST Spacetime Machine Frames**, **ST Energy Hatches (1,024 MEU/t)**, **Dimensional Anchor Modules**, and the **ST Spacetime Manufacturing Center**!

## Make the first QT machine hull with ZPM machines

Start in a formed ZPM Plasma Processing Center with 5,400 K coils. Make **four Quantum Compute Cores** from a total of 8 Fusion Control Cores, 16 lithography microprocessors and 4,000 mB high-energy plasma. At single parallel, each core costs **524,288 EU/t for 240 work ticks**. No QT machine is required.

If you have not upgraded the power network, the tested startup layout had **26 EV input hatches** under the center, charged through annealed copper by four Large Diesel Generators. The first charge used **39,936 mB diesel per generator** and stored 127,795,200 EU. Process one core, then recharge before adding the next 1,000 mB of plasma. The test supplied **39,320 mB per generator per refill** for three refills. This is buffered production, not a continuous 524,288 EU/t generator.

In a separate ZPM Large Industrial Assembler, make **two Qubits** and **one Quantum Circuit Board**. The board takes 1,000 ticks at 65,536 EU/t and consumes 8 nano superconductor wires, 4 lithography microprocessors, 1 processing unit board, 4 neutron-resistant alloy plates and 250 mB high-energy plasma. Keep the Qubit recipe's cryofluid and tritium in separate fluid inputs. Resolve extra wiring from the JEI recipes.

Craft the Quantum Circuit with the real board, both Qubits, 2 of the 4 cores and 4 more lithography microprocessors. Craft the Quantum Machine Casing from **8 additional neutron-resistant alloy plates and 1 ZPM hull**. Combine that casing and circuit with the last 2 cores and 3 nano superconductor wires to make the first QT hull. Crafting these final parts at the workbench avoids needing the higher-rate assembler equivalents before QT.

<Recipe id="modern_industrialization_beyond:plasma_processing/quantum_compute_core" />
<Recipe id="modern_industrialization:electric_age/circuit/assembler/quantum_circuit_board" />
<Recipe id="modern_industrialization:electric_age/circuit/craft/quantum_circuit_asbl" />
<Recipe id="modern_industrialization:electric_age/hull/quantum_machine_hull_asbl" />

## Commission the factory and let it make dense UU

Build the QT controller in a ZPM Plasma Processing Center. If you are still on EV cabling, four Large Diesel Generators and two EV input hatches can do it at **65,536 EU/t**. The nominal recipe is 524,288 EU/t for 480 ticks; at the lower limit it takes **3,840 paid ticks** and still uses **251,658,240 EU**. In the test each generator used 78,644 mB diesel. This is the slow construction route, not a requirement for 26 storage hatches.

A new **QT starter casing recipe** makes eight structure casings from one native Quantum Machine Casing and four neutron-resistant alloy plates. Unlike the old recipe, it does not ask for dense UU before the first QT machine. You still need the structure's compute matrices and a ZPM or higher parallel core. The native Quantum Machine Hull remains a separate recipe component and small-machine voltage upgrade.

Make normal UU in a QT Large Industrial Electrolyzer: **1,000 mB per batch** with an unconsumed Singularity. The original MI small-batch recipe remains. Send normal UU to the formed QT center for the matrix-assisted route (1 compute core + 2,000 mB UU gives **4 dense crystals and 1,000 mB dense UU**). Use the two products together; neither substitutes for the other.

The standard MI Plasma Turbine makes power from **MI helium plasma**, not MIB high-energy plasma. Use its Superconductor output hatch and cable to feed QT. Four turbines on a shared cable supplied **4,194,304 EU/t** in the test. The center can work at that supply rate by taking longer; lowering actual input does not lower the recipe's total EU.

<Recipe id="modern_industrialization_beyond:crafting/qt_industrial_casing_bootstrap" />
<Recipe id="modern_industrialization_beyond:electrolyzer/bulk_uu_matter" />
<Recipe id="modern_industrialization_beyond:quantum_manufacturing/quantum_matrix_dense_uu" />

### Make the turbine's first fuel

Use the **native MI Fusion Reactor**, not the MIB Tokamak, to feed stock Plasma Turbines. Keep deuterium and tritium in separate input hatches. Lock one output to **helium plasma** and another to **hydrogen**. Set the fluid pipe to extract from the plasma hatch and insert into the turbine inlet; do not connect hydrogen to that line.

In the startup test, one Large Diesel Generator on an EV cable paid the reactor's 14,400,000 EU from 18,000 mB diesel. The reactor used 1,000 mB of each isotope. The turbine converted the 1,000 mB of native plasma to 100,000,000 EU in a Superconductor input bank. This is gross electrical output; isotope production and sustained ST demand are separate budgets.
