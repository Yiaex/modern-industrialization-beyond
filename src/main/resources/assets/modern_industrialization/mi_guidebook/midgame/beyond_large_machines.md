---
navigation:
  title: "Modular Large Machines"
  icon: "modern_industrialization_beyond:large_industrial_assembler"
  position: 210
  parent: modern_industrialization:midgame.md
item_ids:
  - modern_industrialization_beyond:large_industrial_assembler
  - modern_industrialization_beyond:large_industrial_blast_furnace
  - modern_industrialization_beyond:industrial_assembly_line
---

# Modular Large Machine Matrix (MV–EV)

Starting in the **MV (Advanced Industrial Age)**, you can build **Modern Industrialization: Beyond** modular large multiblocks to scale throughput cleanly without spamming dozens of laggy singleblock machines.

## Five Modular Slot Roles
Every MIB large machine supports **in-place modular upgrades while preserving 100% of process memory**:
1. **Uniform Machine Casing (`CASING`)**: Built from MIB's dedicated **Tiered Industrial Machine Casings** (`LV–ST Industrial Machine Casing`, completely separate from Machine Hulls and Structural Frames), providing seamless 47-state connected plating and setting the machine's voltage tier and power ceiling. Legacy MI/MIB machine hulls remain accepted for existing-save compatibility.
2. **Structural Machine Frames (`FRAME`) & Viewports (`GLASS`)**: Heavy Structural Frames, Precision Conveyor Frames, and Industrial/Reaction Glass form the load-bearing skeleton and sight windows, automatically rendering bolted flanges and window mullions where they meet Machine Casings.
3. **Parallel Core Slot (`PARALLEL_CORE`)**: Holds an `LV–ST Parallel Core`, setting the per-thread maximum parallel count (clamped to casing tier).
4. **Processor Slot (`PROCESSOR`)**: Directly behind the controller. Uses a matching casing in LV–EV (single-threaded); from **IV onward**, swap in an `IV–ST Multicore Processor` in-place to unlock 2→4→8→16→32 independent logical threads.
5. **Special Module Slot (`SPECIAL_MODULE`) & Universal Hatches (`HATCH`)**: Machine-specific rings (Heating Coils, Cooling Modules, Cleanroom Filters, Dimensional Anchors) plus MI Item/Fluid/Energy hatches, Lubricant Hatches, and optional **ME Industrial Pattern Hatches** (which automatically inherit the multiblock's Machine Casing appearance).

## Featured Multiblocks

### Large Industrial Assembler (MV+)
<GameScene zoom="2" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:large_industrial_assembler" />
</GameScene>

<Recipe id="modern_industrialization_beyond:crafting/large_industrial_assembler" />

### Industrial Assembly Line (EV+, Gateway to IV)
<GameScene zoom="1.5" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:industrial_assembly_line" />
</GameScene>

<Recipe id="modern_industrialization_beyond:crafting/industrial_assembly_line" />

The complete MV–EV matrix also includes: Large Industrial Macerator, Compressor, Cutting Machine, Mixer, Electrolyzer, Centrifuge, Chemical Reactor, Large Fluid Solidifier, Large Industrial Blast Furnace (Cupronickel → Kanthal → Nichrome → Superalloy → Plasma coil tiers), Large Vacuum Freezer, and Large Distillation Tower.
