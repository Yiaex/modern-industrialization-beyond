# MIB 0.2.1-alpha Supplement Verification & Resource Distribution Report

## 1. Root-Cause Fixes Verified

### 1.1 GuideME 21.1.22 Full Resolution
- **Cause 1 (`Couldn't find a handler for recipe modern_industrialization_beyond:...`)**:
  - Inspected `aztech.modern_industrialization.client.compat.guideme.recipe.MIRecipeTypeContributions` in `modern-industrialization-2.5.13.jar`: it only registers MI's own `MIMachineRecipeTypes.getRecipeTypes()`.
  - Implemented `com.mib.modern_industrialization_beyond.client.guideme.MIBRecipeTypeContributions` implementing `guideme.compiler.tags.RecipeTypeMappingSupplier` and registered it via `META-INF/services/guideme.compiler.tags.RecipeTypeMappingSupplier`.
  - Renders full MI-styled `LytStandardRecipeBox` with workstation icon, localized category title, EU/t, duration, custom `MachineProcessCondition` icons/tooltips, all item & fluid slots, and deduplicated localized error fallback if any category is ever missing.
- **Cause 2 (`Unhandled MDX element in block context` on `<MultiblockShape>`)**:
  - Inspected `MIGuide` & `MultiblockShapeCompiler`: `MultiblockShapeCompiler` implements `SceneElementTagCompiler` (valid strictly inside `<GameScene>`).
  - Wrapped all 50 bare `<MultiblockShape>` tags in tailored `<GameScene zoom="..." interactive={true} fullWidth={true}>...</GameScene>` containers and fixed all 56 broken relative `parent:` paths across the handbook.
- **Automated Validator (`GuideMEPageValidator` + `GuideMEValidationTest` + `/mib_audit_guideme`)**:
  - Real GuideME `PageCompiler.parse` AST & `IdUtils.resolveLink` check across **92 pages (46 EN / 46 ZH)**, **60 `<Recipe>`**, **60 `<MultiblockShape>`**, **150 links**: **0 errors**.

### 1.2 20 Large Machines Independent Mechanisms & 3-Layer Tooltip
- Implemented data-driven `MachineTooltipDefinition` & `MachineTooltipRegistry` for all 20 large machines.
- Verified 3-layer rendering (Default / Shift / Ctrl) with dynamic parameters read from `UnifiedStructureRegistry` and `TechTier` (`MachineTooltipDifferentiationTest` + live `supplement_01_all_20_machine_tooltips_3_layers_live`): **20/20 unique**, 1:1 EN/ZH parity across **833** language keys.

### 1.3 3×3-Chunk (48×48) Industrial Vein System, Audited Ores, Prospecting & Underground Fluids
- **Determinism & Negative Coordinates** (`VeinWorldgenMathTest`):
  - Exact `Math.floorDiv(chunk, 3)` region mapping verified across positive and negative coordinates (`-48..-1`, `-96..-49`, etc.).
  - Reversed and randomly shuffled 9-chunk generation orders produce **100% bit-identical** ore placements across the full 48×48 region.
  - Irregular multi-lobe volume verified (non-cubic fill ratio), multi-chunk boundary spanning verified, zero out-of-region leaks, zero neighbor chunk loading (`getUncachedNoiseBiome` at region center).
- **Live Server Distribution Verification (144 regions sampled in `supplement_02`)**:
  - Overworld: **14 / 14** distinct veins generated (14 barren regions at default 15% empty rate).
  - Nether: **3 / 3** distinct veins generated (Scheelite-Molybdenum, Quartz-Fluorite, Chromite-Platinum).
  - The End: **1 / 1** exotic Dimensional Crystal Rift vein generated.
- **Host Rock & Legacy Save Safety (`supplement_06`)**:
  - Player buildings (`oak_planks`, `stone_bricks`) strictly untouched by `IndustrialVeinFeature.placeInChunk`.
  - Second execution is 100% idempotent (`0` duplicate ores placed).
  - `/mib_retrogen` verified **OFF by default** (`enableRetrogenCommand = false`) with `VeinRetrogenSavedData` chunk deduplication.
- **Prospecting, Underground Fluids & Deep Mining (`supplement_03`, `supplement_04`, `supplement_05`)**:
  - All 4 progressive prospecting tools execute cleanly and log read-only findings into `GeologicalSurveyReportItem`.
  - Deep Vein Miner & Industrial Fluid Derrick strictly enforce power + consumable + fluid gating (produce 0 without inputs) and accurately decrement finite regional vein reserves & underground fluid reservoir capacities toward their geological floor.
  - Full fixed-point survival BFS (`overhaul_p5_progression_reachability_and_no_cycles`) proves **0 circular dependencies** and **100% survival reachability** across all 11 stages, 11 new ore chains, 5 new fluids, and 8 prospecting/mining devices.

## 2. Test Suite Summary (`0.2.1-alpha`)

| Suite | Result | Details |
|---|---|---|
| `.\gradlew.bat check build --no-daemon` | **PASS** | JUnit 5 **40 / 40 PASS**, `:compileClientJava` PASS, `0.2.1-alpha` JAR verified |
| `runGameTestServer -Pmib_runtime_ae2=true` | **56 / 56 PASS** | 5,104 recipes, 0 parse errors, 2.660 s; 4× ST = `0.060 ms/tick`; 100 idle/active = `0.088 / 0.071 ms/tick` |
| `runGameTestServer -Pmib_runtime_ae2=false` | **49 / 49 PASS** | 4,408 recipes, 0 parse errors, 2.444 s; 4× ST = `0.110 ms/tick`; 100 idle/active = `0.085 / 0.141 ms/tick` |

## 3. Interactive Client Visual Checklist (Recommended Manual Verification)
Because this headless CLI environment cannot capture live OpenGL window screenshots, verify the following visually via `.\gradlew.bat runClient`:
1. Open MI Guidebook and visit **QT Large Matter Replicator** (`lategame/replicator.md`), **IV Precision Manufacturing Center** (`beyond/machines/precision_manufacturing_center.md`), and the new **Industrial Veins & Resources** chapter (`beyond/mining/index.md`), and run `/mib_audit_guideme` in chat to verify **0 live client compilation errors**.
2. Compare tooltips of **Large Industrial Assembler** vs **Large Industrial Macerator** across Default, `Shift`, and `Ctrl` in both Simplified Chinese and English.
3. Create a fresh test world, use the 4 Prospecting Tools across positive & negative chunk regions, dig down to a prospected vein to verify multi-lobe primary/secondary/byproduct/rare strata, and test the Deep Vein Miner & Industrial Fluid Derrick.
