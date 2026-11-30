# Changelog — Modern Industrialization: Beyond `0.2.0-alpha` (Industrial Overhaul)

## Highlights
- **Unified Multiblock Framework & Vanilla MI Adapter**: Single-source-of-truth structure registry covering all **20 MIB large machines** AND **20 automatically adapted vanilla MI / addon multiblocks**.
- **20 Architectural v2 Large Multiblocks**: Complete architectural overhaul replacing plain cubes with distinctive industrial structures (5×4×5 up to 11×9×11), including:
  - Variable-height **Large Distillation Tower** (`5×5/7/9/11×5`, `tower_height` 1–4)
  - Variable-length **Industrial Assembly Line** (`5/7/9/11×4×5`, `assembly_stations` 1–4)
  - **11×5×11 Hollow Tokamak Large Fusion Reactor**
  - **11×9×11 Tri-Ring Orthogonal Armillary Spacetime Manufacturing Center**
  - **11 new industrial architectural & mechanical blocks** with cutout/translucent glass, survival recipes, loot tables, and Shift tooltips.
  - Machine-specific `machine_property` process conditions & strict `REQUIRED_AIR` hollow cavity validation.
- **Lossless v1 → v2 Save Migration**: Legacy `0.1.x` structures continue forming cleanly as `LEGACY_V1` with zero data loss and migrate in-place to `v2` preserving **100% permanent process memory**.
- **Complete Art Overhaul**: All 20 controllers migrated to MI's native `modern_industrialization:machine` loader with unique functional `_front`, glowing `_front_active`, `_side`, and `_top` overlays plus dynamic tier casing syncing; revamped Parallel Cores, Multicore Processors, and ME Pattern Hatches.
- **Multiblock Display 2.0**:
  - Interactive GUI **3D Structure Preview** (`MultiblockPreviewScreen`) rendering real block models/textures with orbit/pan/zoom, layer slicing, X-Ray hide-casings, role highlighting, variant/tier switchers, and BOM.
  - Zero-entity **5-state In-World Hologram** (`WorldHologramRenderer`) with distance culling and colorblind-friendly wireframe cues.
- **Industrial Engineering Terminal & Pure Structural Blueprint**:
  - 9 operational modes (`Preview`, `Scan`, `Build`, `Complete`, `Repair`, `Dismantle`, `Upgrade`, `Migrate v1→v2`, `Blueprint`).
  - Multi-source atomic material extraction: **Player Inventory → Backpacks / Shulkers (`IItemHandler` + `CONTAINER`) → Optional AE2 Wireless Linked ME Network** (strictly isolated in `integration.ae2.TerminalAE2Bridge`, enforcing WAP power, dimension, and range).
  - Server-authoritative batched engine (`ConstructionTaskManager` `SavedData`) with rate limits, range checks, NeoForge place/break permission events, shared-block & external-pipe protection, and persistent `PendingReturnCache`.
- **Steam-to-ST 11-Stage Progression Overhaul**:
  - Added Bronze Industrial Frame, Refractory Seal Gasket, Ultrafine Industrial Slurry Dust, High-Density Alloy Billet, Precision Servo Assembly, and Electronic-Grade Etchant.
  - Deepened Steam Blast Furnace and LV/MV/HV/EV hull progression with multi-line interdependencies and v2 `machine_property` exclusive recipes; proven 100% cycle-free and survival-reachable via live graph BFS audit.
- **GuideME Taskbook 2.0 + Dynamic Shift Tooltips + GUI 2.0**:
  - 82 bilingual pages (41 EN + 41 ZH, 100% parity) spanning 10 encyclopedia sections + 20 dedicated machine pages with live `<MultiblockShape>` previews.
  - Dynamic default + Shift tooltips across controllers, modules, arch blocks, terminal, blueprint, and progression materials.
  - GUI 2.0 adds header 3D Preview shortcut, v2 structural property summary, v1 migration banner, and live Smart Stock Maintenance status.
- **Smart Low-Priority ME Stock Maintenance & Multi-Energy Hatch Balance**:
  - Real-time ME stock checking, in-flight accounting, immediate preemption by normal AE2 crafts, and NBT rule persistence.
  - Verified multi-energy-hatch tier cap clamping (`singleRecipeMaxEu` and `structureMaxEuPerTick` cannot be bypassed by hatch stacking).
