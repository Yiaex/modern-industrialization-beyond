---
navigation:
  title: "LuV: Nanomaterial Age"
  icon: "modern_industrialization_beyond:nano_manufacturing_center"
  parent: modern_industrialization:beyond_progression.md
  position: 5
---

# T6: LuV Nanomaterial Industrial Age (4 Threads × 64 Parallel)
<GameScene zoom="1.3" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:nano_manufacturing_center" />
</GameScene>

## Build the first nano center

The octagonal 7×6×7 structure needs **28 Vacuum Chamber Modules**. The IV Precision Manufacturing Center makes them in batches of two. Start with a spare **IV parallel core**; a matched LuV casing can fill the optional processor slot. The LuV controller consumes an IV core and processor, so reserve separate components if you want to keep the IV center running.

## Save the EV coproduct for graphene

The seven-block EV Large Distillation Tower can give **500 mB carbon vapor precursor** alongside **500 mB photoresist** from 2,000 mB crude oil. Save the precursor for LuV rather than waiting for the later chemical reactor recipe.

Use 8 carbon dust and 250 mB of that precursor to make 2 graphene sheets. With one copy and no overclock, it takes 200 ticks at **16,384 EU/t**. The first tested batch ran directly from a native Large Diesel Generator through annealed copper cable and an **EV input hatch** installed in the LuV shell. The LuV shell is still required. Budget 4,096 mB diesel for the graphene batch alone, not for the earlier distillation run.

The following wire batch is a separate power step: 4 graphene sheets plus 1 IV lithography chip gives 2 nanotube fibers and 2 nano superconductor wires, and requires **32,768 EU/t** at base. Do not budget that as continuous output from one Large Diesel Generator.

## Make the first wire batch with stored power

A single native Large Diesel Generator can complete **one** wire batch with a full EV input hatch, not keep it running continuously. Before inserting the IV chip, fill the input hatch to **4,915,200 EU**. From an empty hatch that took **6,144 mB diesel**. Then insert the chip and supply another **4,916 mB diesel** while processing. The batch consumes 32,768 EU/t for 240 ticks; its generator supplies 16,384 EU/t, and the hatch provides the rest. This test ended with 983,680 EU in the inlet. Let it recharge before repeating or build a larger power supply.

## Manufacture the first LuV multicore processor

Run one copy at base speed (set the parallel limit to 1 and the power cap to **65,536 EU/t**). It takes **320 paid ticks** and uses 1 IV multicore processor, 1 LuV machine hull, 4 nano superconductor wires, 4 nanotube fibers and **500 mB carbon vapor precursor**. The LuV nano center can do this before installing a multicore processor.

Use **two EV input hatches** and annealed copper cable. A tested three-generator layout charges both hatches to **4,915,200 EU each** on 4,096 mB diesel per generator. Insert the precursor and supply another 6,554 mB per generator for one batch. Three sources only generate **49,152 EU/t**; the hatches cover the rest. For back-to-back batches, four Large Diesel Generators on the shared EV line sustained **65,536 EU/t**. The test started empty and fed 13,200 mB diesel to each for two batches. This is a fuel budget, not a self-refueling design.

<Recipe id="modern_industrialization_beyond:nano_manufacturing/luv_multicore_processor" />

<Recipe id="modern_industrialization_beyond:precision_manufacturing/vacuum_chamber_module" />
<Recipe id="modern_industrialization_beyond:distillation_tower/high_purity_lithography_cracking" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/graphene_sheet" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/nano_superconductor_wire" />
