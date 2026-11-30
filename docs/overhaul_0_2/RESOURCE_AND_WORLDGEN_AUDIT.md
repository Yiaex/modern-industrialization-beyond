# Modern Industrialization: Beyond — Resource & Worldgen Audit (P0-3)

## 1. Existing Modern Industrialization 2.5.13 Ore & Material Inventory

Audited directly from `modern-industrialization-2.5.13.jar`:

### 1.1 Existing MI Scattered Overworld Ore Features (20 BiomeModifiers)
MI registers stone + deepslate scattered ore features (`modern_industrialization:ore_generator_<name>` & `deepslate_ore_generator_<name>`) for 10 materials:
1. `antimony_ore` / `deepslate_antimony_ore`
2. `bauxite_ore` / `deepslate_bauxite_ore`
3. `lead_ore` / `deepslate_lead_ore`
4. `lignite_coal_ore` / `deepslate_lignite_coal_ore`
5. `monazite_ore` / `deepslate_monazite_ore` (already yields Neodymium in MI!)
6. `nickel_ore` / `deepslate_nickel_ore`
7. `salt_ore` / `deepslate_salt_ore`
8. `tin_ore` / `deepslate_tin_ore`
9. `tungsten_ore` / `deepslate_tungsten_ore`
10. `uranium_ore` / `deepslate_uranium_ore`

### 1.2 Existing MI Quarry-Only Ore Blocks (No Overworld Worldgen)
- `iridium_ore`, `platinum_ore`, `quartz_ore`, `titanium_ore`

### 1.3 Existing MI Materials Without Native Worldgen Ore Blocks
- `chromium` (`chromium_dust`, `chromium_ingot`, `chromium_hot_ingot`)
- `carbon` (`carbon_dust`, `carbon_plate`)
- `neodymium` (`neodymium_dust`), `manganese`, `silicon`, `sulfur`, `beryllium`, `cadmium`, `aluminum`

### 1.4 Existing MI Fluids Relevant to Underground Extraction
- Already present in MI: `crude_oil`, `shale_oil`, `methane`, `helium`, `helium_3`, `argon`, `nitrogen`, `oxygen`, `hydrogen`, `chlorine`, `sulfuric_acid`, `hydrochloric_acid`, `deuterium`, `tritium`, `heavy_water`.
- Missing in MI (and added by MIB with full processing chains):
  - `natural_gas` (distills into MI `methane` + `helium` + `hydrogen` + `ethylene`)
  - `mineral_brine` (distills/electrolyzes into MI `salt_dust` + MIB `lithium_carbonate_dust` + MI `chlorine`)
  - `geothermal_fluid` (separates into MI `high_pressure_steam` + `sulfur_dust` + `mineral_brine`)
  - `hydrofluoric_acid` (from Fluorite + Sulfuric Acid; feeds IV `electronic_etchant`, Coltan & Zircon refining)
  - `rare_gas_mixture` (distills/freezes into MI `argon` + `helium` + `helium_3` + `nitrogen`)

---

## 2. De-Duplication Decision Table for Candidate Minerals

| Candidate Mineral | MI Status | MIB Decision | Industrial Chain & Role |
|---|---|---|---|
| **Spodumene (锂辉石)** | Missing | **ADD** (`spodumene_ore`, stone+deepslate) | Crush → Acid Leach (`lithium_carbonate_dust` + bauxite) → Electrolyze (`lithium_ingot` + O₂) → EV/IV Batteries & ZPM Fusion Tritium Breeding |
| **Monazite (独居石)** | Exists (`monazite_ore`) | **REUSE MI ORE** | Primary ore in Deep Rare-Earth Veins paired with Bastnäsite & Apatite |
| **Bastnäsite (氟碳铈矿)** | Missing | **ADD** (`bastnasite_ore`, stone+deepslate) | Crush → Leach (`rare_earth_concentrate_dust` + HF byproduct) → Centrifuge (MI `neodymium_dust` + MIB `cerium_dust`) → IV/LuV Magnets & Catalysts |
| **Coltan (铌钽铁矿)** | Missing | **ADD** (`coltan_ore`, stone+deepslate) | Crush → HF Separation (`niobium_dust` + `tantalum_dust` + tin) → Blast Smelt (`niobium_ingot`, `tantalum_ingot`) → IV/LuV Superconductors & ZPM Coils |
| **Wolframite / Tungsten** | Exists (`tungsten_ore`) | **REUSE MI ORE** | Primary ore in Deep Tungsten Veins paired with Scheelite & Molybdenite |
| **Scheelite (白钨矿)** | Missing | **ADD** (`scheelite_ore`, stone+deepslate+nether) | High-purity CaWO₄ vein ore → Crush + Chemical Leach → MI `tungsten_dust` + MIB `molybdenum_dust` + `salt_dust` byproduct |
| **Rutile / Titanium** | Exists (`titanium_ore`) | **REUSE MI ORE** | Secondary ore in Bauxite-Rutile Veins (paired with Zircon & Chromite) |
| **Chromite (铬铁矿)** | Dust only, no ore | **ADD** (`chromite_ore`, stone+deepslate+nether) | Crush → Centrifuge/Leach → MI `chromium_dust` + `iron_dust` + `manganese_tiny_dust` → HV Stainless Steel & Nichrome Coils |
| **Molybdenite (辉钼矿)** | Missing | **ADD** (`molybdenite_ore`, stone+deepslate+nether) | Crush (+ sulfur) → Blast Furnace Roast (`molybdenum_ingot` + `sulfuric_acid`) → HV/EV Superalloys & Plasma Coils |
| **Pentlandite / Nickel** | Exists (`nickel_ore`) | **REUSE MI ORE** | Primary ore in Nickel-Chromite-Platinum Veins |
| **Zircon (锆石)** | Missing | **ADD** (`zircon_ore`, stone+deepslate) | Crush (+ silicon/quartz) → HF/Blast Refining (`zirconium_ingot`) → EV Nuclear Cladding, Vacuum Chambers & Neutron Shielding |
| **Apatite (磷灰石)** | Missing | **ADD** (`apatite_ore`, stone+deepslate) | Crush → Chemical Reactor (`phosphorus_dust` + HF byproduct) → IV Silicon Doping & Photoresist Chemistry |
| **Fluorite (萤石)** | Missing | **ADD** (`fluorite_ore`, stone+deepslate+nether) | Crush → Chemical Reactor (+ Sulfuric Acid) → `hydrofluoric_acid` → IV `electronic_etchant` & Coltan/Zircon Separation |
| **Graphite (石墨矿)** | Carbon dust only, no ore | **ADD** (`graphite_ore`, stone+deepslate) | Crush (+ rare diamond tiny dust) → `graphite_dust` → Electrodes, `carbon_vapor_precursor` (LuV Graphene/Nanotubes) |
| **Dimensional Crystal (维度晶矿)** | Missing | **ADD** (`dimensional_crystal_ore`, End Stone) | End-only ST vein → `dimensional_shard_dust` → QT/ST Dimensional Anchors & Spacetime Rare-Earth Synthesis |

Total audited new MIB ore families: **11** (zero duplicates with MI 2.5.13 or Vanilla Minecraft!).

---

## 3. Worldgen Takeover & Compatibility Scope

- **Taken over into 3×3-chunk (48×48) veins via config-gated `MIBVeinBiomeModifier`**:
  - All 20 MI scattered `ore_generator_*` / `deepslate_ore_generator_*` features (`disableMiScatteredOres = true`).
  - Vanilla industrial metal/fuel/gem features (`ore_coal_*`, `ore_copper*`, `ore_iron_*`, `ore_gold*`, `ore_redstone*`, `ore_lapis*`, `ore_diamond*`, `ore_quartz_*`) (`replaceVanillaIndustrialOres = true`).
- **Explicitly preserved untouched**:
  - `ore_emerald`, `ore_ancient_debris_large`, `ore_debris_small`, `ore_infested`, `ore_clay`, `ore_dirt`, `ore_gravel*`, `ore_granite*`, `ore_diorite*`, `ore_andesite*`, `ore_tuff`, `ore_blackstone`, `ore_magma`, `ore_soul_sand`.
  - **100% of third-party mod ores and features.**
- **Legacy Save Safety**:
  - Minecraft worldgen affects ungenerated chunks only; existing chunks are never mutated automatically.
  - Optional `/mib_retrogen <regionRadius>` command is **disabled by default** (`enableRetrogenCommand = false`), records processed chunks in `SavedData` to prevent duplication, and replaces natural host rocks only (never player structures or existing ores).
