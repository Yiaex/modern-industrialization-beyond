package com.mib.modern_industrialization_beyond.structure;

import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.MulticoreProcessorBlock;
import com.mib.modern_industrialization_beyond.multiblock.ParallelCoreBlock;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Chunk-safe live structure diagnostic scanner shared by World Hologram, Scanner mode,
 * and Industrial Engineering Terminal planners.
 */
public final class StructureScanner {
    private StructureScanner() {}

    public static StructureDiagnostic.ScanResult scan(
            Level level,
            BlockPos controllerPos,
            Direction facing,
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            TechTier targetCasingTier) {
        List<StructureDiagnostic.CellResult> allCells = new ArrayList<>();
        List<StructureDiagnostic.CellResult> problems = new ArrayList<>();
        boolean unloaded = false;
        int totalRequired = 0;
        int correct = 0;
        int missing = 0;
        int wrong = 0;

        TechTier detectedCasingTier = null;

        for (StructureCell cell : variant.cells().values()) {
            BlockPos rel = cell.relativePos();
            BlockPos worldPos = StructureVariant.toWorldPos(controllerPos, facing, rel);
            if (!level.isLoaded(worldPos)) {
                unloaded = true;
                StructureDiagnostic.CellResult cr = new StructureDiagnostic.CellResult(
                        worldPos, rel, cell.role(), StructureDiagnostic.CellStatus.MISSING,
                        net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                        cell.resolvedCandidates(), "chunk_unloaded");
                allCells.add(cr);
                problems.add(cr);
                totalRequired++;
                missing++;
                continue;
            }

            BlockState state = level.getBlockState(worldPos);
            BlockEntity be = level.getBlockEntity(worldPos);

            if (cell.role() == StructureSlotRole.CONTROLLER) {
                boolean matches = state.getBlock() == net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(def.machineId());
                StructureDiagnostic.CellStatus status = matches
                        ? StructureDiagnostic.CellStatus.CORRECT
                        : (state.isAir() ? StructureDiagnostic.CellStatus.MISSING : StructureDiagnostic.CellStatus.WRONG_BLOCK);
                StructureDiagnostic.CellResult cr = new StructureDiagnostic.CellResult(
                        worldPos, rel, cell.role(), status, state, cell.resolvedCandidates(),
                        matches ? "" : "missing_controller");
                allCells.add(cr);
                totalRequired++;
                if (matches) correct++;
                else {
                    problems.add(cr);
                    if (status == StructureDiagnostic.CellStatus.MISSING) missing++; else wrong++;
                }
                continue;
            }

            if (cell.requiredAir()) {
                boolean isAir = state.isAir();
                StructureDiagnostic.CellStatus status = isAir
                        ? StructureDiagnostic.CellStatus.CORRECT
                        : StructureDiagnostic.CellStatus.AIR_BLOCKED;
                StructureDiagnostic.CellResult cr = new StructureDiagnostic.CellResult(
                        worldPos, rel, cell.role(), status, state, List.of(),
                        isAir ? "" : "air_required");
                allCells.add(cr);
                if (!isAir) {
                    problems.add(cr);
                    wrong++;
                }
                continue;
            }

            totalRequired++;

            // Hatch check first on hatch-eligible slots
            if (cell.allowsHatch() && be instanceof HatchBlockEntity hatch) {
                if (cell.hatchFlags() != null && cell.hatchFlags().allows(hatch.getHatchType())) {
                    StructureDiagnostic.CellResult cr = new StructureDiagnostic.CellResult(
                            worldPos, rel, StructureSlotRole.HATCH, StructureDiagnostic.CellStatus.CORRECT,
                            state, cell.resolvedCandidates(), "");
                    allCells.add(cr);
                    correct++;
                    continue;
                }
            }

            if (state.isAir()) {
                StructureDiagnostic.CellStatus st = (cell.role() == StructureSlotRole.PROCESSOR
                        || cell.role() == StructureSlotRole.SPECIAL_MODULE)
                        ? StructureDiagnostic.CellStatus.OPTIONAL_MODULE
                        : StructureDiagnostic.CellStatus.MISSING;
                // Processor slot is required to hold either a processor or matching casing -> still counts as missing
                StructureDiagnostic.CellResult cr = new StructureDiagnostic.CellResult(
                        worldPos, rel, cell.role(),
                        cell.role() == StructureSlotRole.PROCESSOR ? StructureDiagnostic.CellStatus.MISSING : st,
                        state, cell.resolvedCandidates(), "missing_block");
                allCells.add(cr);
                problems.add(cr);
                missing++;
                continue;
            }

            boolean memberMatch = cell.member() != null && cell.member().matchesState(state, be);
            if (!memberMatch) {
                // Distinguish wrong tier vs completely wrong block
                StructureDiagnostic.CellStatus errStatus = StructureDiagnostic.CellStatus.WRONG_BLOCK;
                String reason = "invalid_block";
                if (cell.role() == StructureSlotRole.CASING) {
                    TechTier actualTier = ModuleBlocks.tierOfCasing(state.getBlock());
                    if (actualTier != null && !actualTier.isAtLeast(def.minTier())) {
                        errStatus = StructureDiagnostic.CellStatus.WRONG_TIER;
                        reason = "casing_tier_below_minimum";
                    }
                } else if (cell.role() == StructureSlotRole.PARALLEL_CORE && !(state.getBlock() instanceof ParallelCoreBlock)) {
                    reason = "missing_parallel_core";
                } else if (cell.role() == StructureSlotRole.SPECIAL_MODULE) {
                    errStatus = StructureDiagnostic.CellStatus.WRONG_TIER;
                    reason = "invalid_special_module";
                }
                StructureDiagnostic.CellResult cr = new StructureDiagnostic.CellResult(
                        worldPos, rel, cell.role(), errStatus, state, cell.resolvedCandidates(), reason);
                allCells.add(cr);
                problems.add(cr);
                wrong++;
                continue;
            }

            // Uniform casing tier enforcement on MIB machines
            if (!def.isVanillaAdapted() && cell.role() == StructureSlotRole.CASING) {
                TechTier tier = ModuleBlocks.tierOfCasing(state.getBlock());
                if (tier != null) {
                    if (detectedCasingTier == null) {
                        detectedCasingTier = tier;
                    } else if (tier != detectedCasingTier) {
                        StructureDiagnostic.CellResult cr = new StructureDiagnostic.CellResult(
                                worldPos, rel, cell.role(), StructureDiagnostic.CellStatus.WRONG_TIER,
                                state, List.of(ModuleBlocks.getCasingBlock(detectedCasingTier)), "mixed_casing_tiers");
                        allCells.add(cr);
                        problems.add(cr);
                        wrong++;
                        continue;
                    }
                    if (targetCasingTier != null && tier != targetCasingTier) {
                        StructureDiagnostic.CellResult cr = new StructureDiagnostic.CellResult(
                                worldPos, rel, cell.role(), StructureDiagnostic.CellStatus.WRONG_TIER,
                                state, List.of(ModuleBlocks.getCasingBlock(targetCasingTier)), "casing_tier_mismatch");
                        allCells.add(cr);
                        problems.add(cr);
                        wrong++;
                        continue;
                    }
                }
            }

            // Highlight processor slot with OPTIONAL_MODULE when holding casing instead of processor at IV+
            StructureDiagnostic.CellStatus okStatus = StructureDiagnostic.CellStatus.CORRECT;
            if (cell.role() == StructureSlotRole.PROCESSOR && !(state.getBlock() instanceof MulticoreProcessorBlock)
                    && targetCasingTier != null && targetCasingTier.isMultithreadingAllowed()) {
                okStatus = StructureDiagnostic.CellStatus.OPTIONAL_MODULE;
            }
            allCells.add(new StructureDiagnostic.CellResult(
                    worldPos, rel, cell.role(), okStatus, state, cell.resolvedCandidates(), ""));
            correct++;
        }

        boolean valid = !unloaded && problems.isEmpty();
        return new StructureDiagnostic.ScanResult(
                def.machineId(), variant.variantId(), valid, unloaded,
                totalRequired, correct, missing, wrong, allCells, problems);
    }
}
