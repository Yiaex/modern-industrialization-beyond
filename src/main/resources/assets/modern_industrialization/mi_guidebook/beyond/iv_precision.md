---
navigation:
  title: "IV: Precision & Multithreading"
  icon: "modern_industrialization_beyond:precision_manufacturing_center"
  parent: modern_industrialization:beyond_progression.md
  position: 4
---

# T5: IV Precision Industrial Age (2 Threads × 32 Parallel)
<GameScene zoom="1.4" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:precision_manufacturing_center" />
</GameScene>

## Start the first cleanroom

Build the controller and filters in the EV Industrial Assembly Line. The 7×5×7 IV structure needs **16 installed cleanroom filters**, separate from the two consumed by the controller recipe. Put a spare **EV parallel core** in the roof. Put a matching IV casing in the processor position for the initial single thread; the IV processor is an upgrade, not a startup part.

For startup, the MI Large Diesel Generator can power a native **EV energy input hatch** using annealed copper cable. Use IV casings for the center. The hatch must match its cable; the casings and cleanroom still decide which recipes can run.

## Make the first chip from silicon

1. Process 4 silicon ingots in two 512 EU/t runs for 2 high-purity ingots.
2. Run the 1,024 EU/t wafer recipe with the actual ingots and 100 mB photoresist. It produces 4 monocrystalline wafers.
3. With 2 wafers, 2 processing units and 200 mB soldering alloy, run the **2,048 EU/t** base recipe for 1 photolithography microprocessor. It does not use etchant. At base speed, the whole route takes 1,064,960 EU and leaves 2 wafers. The test powered it with 1,332 mB of diesel.

The optional **4,096 EU/t** etch recipe gives 2 chips from the same item inputs. It replaces solder with 250 mB each photoresist and electronic etchant, and requires assembly precision 2. The EV Large Distillation Tower supplies photoresist; the HV Large Chemical Reactor supplies etchant.

<Recipe id="modern_industrialization_beyond:precision_manufacturing/high_purity_silicon_ingot" />
<Recipe id="modern_industrialization_beyond:precision_manufacturing/monocrystalline_silicon_wafer" />
<Recipe id="modern_industrialization_beyond:precision_manufacturing/photolithography_microprocessor" />
<Recipe id="modern_industrialization_beyond:precision_manufacturing/photolithography_microprocessor_etch" />

## Unlock the second thread

The IV multicore processor needs 4 photolithography microprocessors, 4 processing units, 1 IV hull and 500 mB solder. If you make all 4 chips with the base solder recipe, budget 8 wafers, 12 processing units and 1,300 mB solder across the two steps.

Install the processor in place of the IV casing at the rear processor slot. Each thread runs its own recipe and applies the parallel limit separately. With a limit of 2, our test ran 2 wafer batches and 2 chip batches at the same time. If only the wafer recipe has inputs, the second thread stays idle. Give the chip thread its own wafers instead of making it wait for the wafer thread.

The LuV controller consumes an IV multicore processor. Make a spare if you want to keep the IV center running two threads.

<Recipe id="modern_industrialization_beyond:precision_manufacturing/iv_multicore_processor" />
