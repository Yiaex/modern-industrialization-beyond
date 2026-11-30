---
navigation:
  title: "Energy Engineering & Balance"
  icon: "modern_industrialization_beyond:st_energy_input_hatch"
  position: 7
---

# Energy Engineering & Multi-Energy-Hatch Balance
- **64-bit `long` Safe Power Architecture**: All EU calculations across LV (`32 EU/t`) through ST (`1,024,000,000 EU/t`, capacity > 600 billion EU) use clamped 64-bit `long` arithmetic with zero overflow.
- **Fair Multithread Power Distribution**: Under insufficient power, active logical threads receive strictly proportional energy shares — never starving slower or lower-priority threads.
- **Multi-Energy-Hatch Anti-Bypass Rule**: Installing multiple lower-tier hatches (e.g., 4× LV Energy Hatches) or higher-tier hatches (e.g., 4× EV Hatches on an MV casing machine) **NEVER bypasses the machine's uniform casing tier voltage cap (`singleRecipeMaxEu`) or recipe tier gates**. Multiple hatches help feed high parallel × multithread power draw legitimately up to `casingTierEu × parallel × threads`!
