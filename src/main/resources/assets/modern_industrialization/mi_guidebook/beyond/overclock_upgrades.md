---
navigation:
  title: "Overclock upgrades and one-tick recipes"
  icon: "modern_industrialization_beyond:iv_overclock_upgrade"
  parent: modern_industrialization:beyond_progression.md
  position: 20
---

# Overclock upgrades and one-tick recipes

| Stage | Upgrade | Rated bonus per item (EU/t) |
| --- | --- | ---: |
| LV | Basic | 2 |
| MV | Advanced | 16 |
| HV | Turbo | 64 |
| EV | Highly Advanced | 512 |
| IV | Precision Overclock | 4,096 |
| LuV | Nano Overclock | 32,768 |
| ZPM | Plasma Overclock | 262,144 |
| QT and ST | Quantum | 2,048,000,000 |

Identical upgrades stack. Turn the previous upgrade into the next one in the precision manufacturing center, nano manufacturing center and plasma processing center respectively. The final Quantum Upgrade unlocks at QT and remains in use at ST. Each adds 2,048,000,000 EU/t. A full stack of 64 in one slot adds 131,072,000,000 EU/t. Existing upgrades gain the new rating and accept additional modules.

A default ST multiblock can put up to 1,024,000,000 EU into **one operation** per lane per tick. Once an entire operation fits in one tick under that limit, spare upgrade power can run more copies of the same recipe, including the power above the casing limit. Recipes that still take multiple ticks keep their normal per-lane power limit.

<Recipe id="modern_industrialization_beyond:precision_manufacturing/iv_overclock_upgrade" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/luv_overclock_upgrade" />
<Recipe id="modern_industrialization_beyond:plasma_processing/zpm_overclock_upgrade" />
<Recipe id="modern_industrialization:electric_age/upgrades/quantum" />

## Installation

**Electric crafters with an MI upgrade slot** accept upgrades in the machine menu or by using them on the machine. Upgrades raise the power ceiling. Run the same recipe to build efficiency. Once a full operation fits in one tick, spare power up to the ceiling can process additional copies. Small MIB mineral machines can use this slot alongside their specialization module.

**MIB multiblocks** accept upgrades by right-clicking the controller. Sneak-use with an empty hand to retrieve the stack. Select automatic parallel mode for extra copies, or set a manual limit on completions per thread per tick. All threads share the energy stored in the hatches and any manually configured EU/t limit. The status tab shows actual EU/t, the structure’s base power rating and the number of operations completed in the previous tick.

## A worked example

An ST Large Industrial Assembler with an LV Parallel Core has two base lanes. The Quantum Upgrade recipe costs 524,288,000 EU per copy. Starting cold with a stocked order and charged hatch, one installed upgrade delivers **7 upgrades in the first tick**. A stack of 64 delivers **500**. That tick draws 262,145,048,576 EU, including 1,048,576 EU already paid toward the 501st copy. Sustained throughput depends on how quickly the grid refills the hatches.

An electric macerator takes 200 EU to turn one coal into dust. One Highly Advanced Upgrade raises its power ceiling to 544 EU/t. At full efficiency with enough power and inventory space, the first tick produces two dust and pays 144 EU toward the third. After two ticks, five dust are ready and the sixth has 88 EU paid. The reserved inputs and paid work survive a save and restart.

Every copy needs its own inputs and energy. Free output space to resume a blocked machine. Catalysts keep their recipe behavior and each operation counts toward chance outputs. Voltage, cleanroom, coil and other process conditions still apply.
