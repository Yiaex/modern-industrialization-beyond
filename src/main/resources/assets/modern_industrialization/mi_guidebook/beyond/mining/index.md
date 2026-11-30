---
navigation:
  title: "Industrial Veins & Resources"
  icon: "modern_industrialization_beyond:industrial_geological_analyzer"
  position: 7
---

# Industrial Ore Veins & Geological Resource System

Modern Industrialization: Beyond replaces scattered random ore pockets with a deterministic **3×3-chunk (48×48 block) industrial vein architecture** inspired by GregTech and tailored to MI's 11-stage industrial progression.

<GameScene zoom="2.2" interactive={true} fullWidth={true}>
    <Block id="minecraft:deepslate" x="0" y="0" z="0" />
    <Block id="modern_industrialization_beyond:deepslate_spodumene_ore" x="1" y="0" z="0" />
    <Block id="modern_industrialization_beyond:deepslate_spodumene_ore" x="2" y="0" z="0" />
    <Block id="modern_industrialization:deepslate_bauxite_ore" x="0" y="0" z="1" />
    <Block id="modern_industrialization_beyond:deepslate_spodumene_ore" x="1" y="0" z="1" />
    <Block id="modern_industrialization:quartz_ore" x="2" y="0" z="1" />
    <Block id="modern_industrialization_beyond:deepslate_spodumene_ore" x="1" y="1" z="0" />
    <Block id="modern_industrialization:deepslate_tin_ore" x="2" y="1" z="1" />
    <Block id="modern_industrialization_beyond:deepslate_bastnasite_ore" x="0" y="1" z="1" />
    <Block id="modern_industrialization_beyond:deepslate_coltan_ore" x="1" y="1" z="1" />
</GameScene>

## Core Geological Principles
- **3×3 Chunk Region Unit (48×48 blocks)**: Every 9 aligned chunks share a single deterministic vein and underground fluid reservoir derived from world seed, dimension, and floor-divided region coordinates (100% negative-coordinate and chunk-order invariant).
- **Organic Multi-Lobe Bodies**: Veins form 3–6 tilted ellipsoidal lobes with smooth 3D noise boundaries, core-to-rim density taper, and localized rare enrichment pockets.
- **Two-Tier Processing Ecosystem**: Start early mineral refining with **7 single-block small mineral machines (LV–HV)**, scale main throughput into **large modular multiblocks (HV–ST)**, and retain upgraded small machines in late-game industrial parks for remote vein outposts, auxiliary reagents, and closed-loop byproduct/wastewater recovery.
- **Legacy Save Protection**: Existing generated chunks are never overwritten automatically. OPs may optionally enable `enableRetrogenCommand = true` in `modern_industrialization_beyond-common.toml` and run `/mib_retrogen <regionRadius>`.

## Chapter Contents
1. [18-Vein Geological Atlas (Overworld, Nether & End)](vein_atlas.md)
2. [Prospecting Tools, Survey Reports & Deep Vein Mining](prospecting_and_drilling.md)
3. [11 Audited New Minerals & Complete Processing Chains](ore_processing_chains.md)
4. [Underground Fluid Reservoirs & Deep Drilling](underground_fluids.md)
5. [Small Single-Block Mineral Machines & Late-Game Upgrades](small_mineral_machines.md)
6. [Industrial Park Layouts: Small Outposts + Large Core Plants](industrial_park_layouts.md)
