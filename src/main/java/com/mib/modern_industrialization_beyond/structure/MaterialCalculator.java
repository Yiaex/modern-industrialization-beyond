package com.mib.modern_industrialization_beyond.structure;

import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/**
 * Pure deterministic material bill-of-materials calculator shared by 3D Preview,
 * GuideME documentation, and Industrial Engineering Terminal Build/Complete/Upgrade/Migrate planners.
 */
public final class MaterialCalculator {
    public record MaterialBill(Map<Item, Integer> totalRequired) {}

    public record BillOfMaterials(
            Map<Block, Integer> totalRequired,
            Map<Block, Integer> alreadyPlaced,
            Map<Block, Integer> remainingNeeded,
            Map<Block, Integer> toRemoveOrRefund) {

        public int totalBlockCount() {
            return totalRequired.values().stream().mapToInt(Integer::intValue).sum();
        }

        public int remainingBlockCount() {
            return remainingNeeded.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    private MaterialCalculator() {}

    /**
     * Convenience Item-keyed BOM calculator including controller + tier-resolved casing/core/processor.
     */
    public static MaterialBill calculate(
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            TechTier tier,
            @org.jetbrains.annotations.Nullable StructureDiagnostic.ScanResult scan) {
        Block casing = def.isVanillaAdapted() ? null : ModuleBlocks.getCasingBlock(tier);
        Block core = def.isVanillaAdapted() ? null : ModuleBlocks.getParallelCore(tier).get();
        Block proc = def.isVanillaAdapted() ? null : (tier.isMultithreadingAllowed()
                ? ModuleBlocks.getMulticoreProcessor(tier).get()
                : casing);
        BillOfMaterials bom = (scan != null)
                ? fromScan(scan, casing, core, proc, null)
                : fromVariant(variant, casing, core, proc, null);
        Map<Item, Integer> items = new LinkedHashMap<>();
        Block ctrlBlock = BuiltInRegistries.BLOCK.get(def.machineId());
        if (ctrlBlock != null && ctrlBlock.asItem() != Items.AIR) {
            items.merge(ctrlBlock.asItem(), 1, Integer::sum);
        }
        for (Map.Entry<Block, Integer> e : bom.totalRequired().entrySet()) {
            Item it = e.getKey().asItem();
            if (it != Items.AIR) {
                items.merge(it, e.getValue(), Integer::sum);
            }
        }
        return new MaterialBill(Collections.unmodifiableMap(items));
    }

    public static BillOfMaterials fromVariant(
            StructureVariant variant,
            @org.jetbrains.annotations.Nullable Block casingOverride,
            @org.jetbrains.annotations.Nullable Block coreOverride,
            @org.jetbrains.annotations.Nullable Block processorOverride,
            @org.jetbrains.annotations.Nullable Block specialModuleOverride) {
        Map<Block, Integer> total = new LinkedHashMap<>();
        for (StructureCell cell : variant.cells().values()) {
            if (cell.requiredAir() || cell.role() == StructureSlotRole.CONTROLLER) {
                continue;
            }
            Block target = resolveTargetBlock(cell, casingOverride, coreOverride, processorOverride, specialModuleOverride);
            if (target != null) {
                total.merge(target, 1, Integer::sum);
            }
        }
        return new BillOfMaterials(
                Collections.unmodifiableMap(total),
                Map.of(),
                Collections.unmodifiableMap(new LinkedHashMap<>(total)),
                Map.of());
    }

    public static BillOfMaterials fromScan(
            StructureDiagnostic.ScanResult scan,
            @org.jetbrains.annotations.Nullable Block casingOverride,
            @org.jetbrains.annotations.Nullable Block coreOverride,
            @org.jetbrains.annotations.Nullable Block processorOverride,
            @org.jetbrains.annotations.Nullable Block specialModuleOverride) {
        Map<Block, Integer> total = new LinkedHashMap<>();
        Map<Block, Integer> placed = new LinkedHashMap<>();
        Map<Block, Integer> remaining = new LinkedHashMap<>();
        Map<Block, Integer> refund = new LinkedHashMap<>();

        for (StructureDiagnostic.CellResult cr : scan.allCells()) {
            if (cr.role() == StructureSlotRole.CONTROLLER || cr.role() == StructureSlotRole.REQUIRED_AIR) {
                continue;
            }
            Block expected = pickOverride(cr.role(), cr.expectedBlocks(),
                    casingOverride, coreOverride, processorOverride, specialModuleOverride);
            if (expected == null) {
                continue;
            }
            total.merge(expected, 1, Integer::sum);
            if (!cr.isProblem()) {
                placed.merge(cr.actualState().getBlock(), 1, Integer::sum);
            } else {
                remaining.merge(expected, 1, Integer::sum);
                if (!cr.actualState().isAir()) {
                    refund.merge(cr.actualState().getBlock(), 1, Integer::sum);
                }
            }
        }
        return new BillOfMaterials(
                Collections.unmodifiableMap(total),
                Collections.unmodifiableMap(placed),
                Collections.unmodifiableMap(remaining),
                Collections.unmodifiableMap(refund));
    }

    public static Block resolveTargetBlock(
            StructureCell cell,
            @org.jetbrains.annotations.Nullable Block casingOverride,
            @org.jetbrains.annotations.Nullable Block coreOverride,
            @org.jetbrains.annotations.Nullable Block processorOverride,
            @org.jetbrains.annotations.Nullable Block specialModuleOverride) {
        return pickOverride(cell.role(), cell.resolvedCandidates(),
                casingOverride, coreOverride, processorOverride, specialModuleOverride);
    }

    @org.jetbrains.annotations.Nullable
    private static Block pickOverride(
            StructureSlotRole role,
            java.util.List<Block> candidates,
            @org.jetbrains.annotations.Nullable Block casingOverride,
            @org.jetbrains.annotations.Nullable Block coreOverride,
            @org.jetbrains.annotations.Nullable Block processorOverride,
            @org.jetbrains.annotations.Nullable Block specialModuleOverride) {
        return switch (role) {
            case CASING -> casingOverride != null ? casingOverride : (candidates.isEmpty() ? null : candidates.getFirst());
            case PARALLEL_CORE -> coreOverride != null ? coreOverride : (candidates.isEmpty() ? null : candidates.getFirst());
            case PROCESSOR -> processorOverride != null ? processorOverride
                    : (casingOverride != null ? casingOverride : (candidates.isEmpty() ? null : candidates.getFirst()));
            case SPECIAL_MODULE -> specialModuleOverride != null ? specialModuleOverride
                    : (candidates.isEmpty() ? null : candidates.getFirst());
            default -> candidates.isEmpty() ? null : candidates.getFirst();
        };
    }
}
