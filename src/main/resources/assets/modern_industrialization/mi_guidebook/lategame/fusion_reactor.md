---
navigation:
  title: "Fusion & Large Fusion Reactor"
  icon: "modern_industrialization:fusion_reactor"
  position: 302
  parent: modern_industrialization:endgame.md
item_ids:
  - modern_industrialization:fusion_reactor
  - modern_industrialization:plasma_turbine
  - modern_industrialization_beyond:large_fusion_reactor
---

# Fusion & Large Fusion Reactor

## Progression Rebinding
In **Modern Industrialization: Beyond**, Fusion technology is anchored in the **LuV → ZPM (Fusion Industrial Age)** milestone:
- **Fusion Chamber** requires **LuV Machine Hull**, **Nano Superconductor Wire**, and **Superalloy Heating Coils (5400 K)**;
- **Vanilla Fusion Reactor** requires **ZPM Machine Hull** and **Fusion Control Cores** (assembler crafting enforces the `ZPM` tier condition).

<Recipe id="modern_industrialization:electric_age/machine/fusion_reactor_asbl" />

## ZPM Large Fusion Reactor (MIB)
Unlocked at the LuV Nanomaterial Manufacturing Center, the **ZPM Large Fusion Reactor** uses **Cryogenic Flux Cooling Modules (Level 2)** to fuse Deuterium and Tritium into **High-Energy Plasma**, required for Neutron-Resistant Alloys and Quantum Compute Cores.

<GameScene zoom="1.8" interactive={true} fullWidth={true}>
    <MultiblockShape controller="modern_industrialization_beyond:large_fusion_reactor" />
</GameScene>

<Recipe id="modern_industrialization_beyond:nano_manufacturing/large_fusion_reactor" />

## Plasma Turbine
<GameScene zoom="2" interactive={true} fullWidth={true}>
    <MultiblockShape controller="plasma_turbine" />
</GameScene>

The Plasma Turbine converts Helium Plasma into EU at 100 kEU/mB.
