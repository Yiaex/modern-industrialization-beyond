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

## 4 Interdependent Production Lines
1. **Electronic-Grade Silicon**: Refine Silicon Ingots → **High-Purity Silicon Ingots** → slice in Large Cutting Machine (`cutting_precision >= 1`) into 4× **Monocrystalline Silicon Wafers**.
2. **Lithography Chemistry**: EV Distillation Tower (`tower_height >= 2`) supplies **Photoresist Fluid**; HV Large Chemical Reactor (`pressure_tier >= 1`) supplies **Electronic-Grade Etchant**.
3. **Precision Metallurgy**: Smelt **Superalloy Coils (5400K)** in your Large Blast Furnace (`>=3600K` Nichrome Coils).
4. **Cleanroom Photolithography**: Inside the 7×5×7 **IV Precision Manufacturing Center** (`cleanroom_level >= 1`), combine Wafers + Photoresist + Etchant → **Photolithography Microprocessors** → craft the **IV Multicore Processor** (**unlocking 2 independent logical threads for the first time!**) and **LuV Machine Hulls**!
