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

A default ST multiblock can use up to 1,024,000,000 EU/t per base parallel lane. One module already reaches that limit. Machines with a higher ceiling can use more modules. Actual throughput depends on the machine, available power and energy per recipe.

<Recipe id="modern_industrialization_beyond:precision_manufacturing/iv_overclock_upgrade" />
<Recipe id="modern_industrialization_beyond:nano_manufacturing/luv_overclock_upgrade" />
<Recipe id="modern_industrialization_beyond:plasma_processing/zpm_overclock_upgrade" />
<Recipe id="modern_industrialization:electric_age/upgrades/quantum" />

## Installation

**Electric crafters with an MI upgrade slot** accept upgrades in the machine menu or by using them on the machine. Upgrades raise the power ceiling. Run the same recipe to build efficiency. Once a full operation fits in one tick, spare power up to the ceiling can process additional copies. Small MIB mineral machines can use this slot alongside their specialization module.

**MIB multiblocks** accept upgrades by right-clicking the controller. Sneak-use with an empty hand to retrieve the stack. The upgrade bonus and process memory increase power per base parallel lane up to the casing's single-recipe ceiling. The status tab shows the installed rating and the number of operations completed in the previous tick. Automatic parallel mode uses spare power for extra copies. A manually set per-thread parallel limit also caps completions per thread per tick. All threads share the configured machine power budget.

## A worked example

An electric macerator takes 200 EU to turn one coal into dust. One Highly Advanced Upgrade raises its power ceiling to 544 EU/t. At full efficiency with enough power and inventory space, the first tick produces two dust and pays 144 EU toward the third. After two ticks, five dust are ready and the sixth has 88 EU paid. The reserved inputs and paid work survive a save and restart.

Every copy needs its own inputs and energy. Free output space to resume a blocked machine. Catalysts keep their recipe behavior and each operation counts toward chance outputs. Voltage, cleanroom, coil and other process conditions still apply.
