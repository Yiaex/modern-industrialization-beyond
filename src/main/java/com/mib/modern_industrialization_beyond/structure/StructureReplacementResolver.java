package com.mib.modern_industrialization_beyond.structure;

import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.HatchFlags;
import aztech.modern_industrialization.machines.multiblocks.HatchType;
import aztech.modern_industrialization.machines.multiblocks.SimpleMember;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.MulticoreProcessorBlock;
import com.mib.modern_industrialization_beyond.multiblock.ParallelCoreBlock;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleBlock;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleSpec;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleType;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Real, single-source-of-truth structure cell inspector & replacement resolver.
 *
 * Reads directly from {@link UnifiedMultiblockDefinition}, {@link StructureVariant},
 * {@link StructureCell}, MI {@link SimpleMember#matchesState}, {@link HatchFlags},
 * {@link ModuleBlocks}, and the live {@link BuiltInRegistries#BLOCK} registry.
 * ZERO manually duplicated replacement lists!
 */
public final class StructureReplacementResolver {
    private static final Map<SimpleMember, List<Block>> MEMBER_MATCH_CACHE =
            Collections.synchronizedMap(new IdentityHashMap<>());
    private static volatile Map<HatchType, List<Block>> HATCH_BLOCKS_BY_TYPE = null;

    public record ReplacementCandidate(
            Block block,
            ResourceLocation blockId,
            @Nullable TechTier tier,
            boolean isHatchOption,
            boolean satisfiesValidation,
            String requirementNote) {}

    public record CellInspection(
            ResourceLocation machineId,
            String variantId,
            BlockPos relativePos,
            StructureSlotRole role,
            String roleHintKey,
            BlockState previewState,
            int sameBlockCountInStructure,
            boolean replaceable,
            boolean allowsHatches,
            List<String> allowedHatchTypes,
            String constraintKey,
            List<String> constraintArgs,
            List<ReplacementCandidate> candidates) {

        public int nonHatchCandidateCount() {
            int c = 0;
            for (ReplacementCandidate rc : candidates) {
                if (!rc.isHatchOption()) c++;
            }
            return c;
        }
    }

    private StructureReplacementResolver() {}

    public static void invalidateCaches() {
        MEMBER_MATCH_CACHE.clear();
        HATCH_BLOCKS_BY_TYPE = null;
    }

    /**
     * Resolves the preview BlockState for a cell at a given target {@link TechTier}.
     * Shared across 3D renderer, 3D picker, BOM calculator, and replacement inspector.
     */
    public static BlockState resolvePreviewState(
            UnifiedMultiblockDefinition def,
            TechTier previewTier,
            StructureCell cell) {
        if (!def.isVanillaAdapted()) {
            if (cell.role() == StructureSlotRole.CASING) {
                return ModuleBlocks.getCasingBlock(previewTier).defaultBlockState();
            }
            if (cell.role() == StructureSlotRole.PARALLEL_CORE) {
                return ModuleBlocks.getParallelCore(previewTier).get().defaultBlockState();
            }
            if (cell.role() == StructureSlotRole.PROCESSOR && previewTier.isMultithreadingAllowed()) {
                var proc = ModuleBlocks.getMulticoreProcessor(previewTier);
                if (proc != null) {
                    return proc.get().defaultBlockState();
                }
            }
        }
        return cell.previewState();
    }

    /**
     * Inspects a single structural cell using the exact live validation rules of {@code variant}.
     */
    public static CellInspection inspectCell(
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            TechTier previewTier,
            StructureCell cell) {
        BlockState preview = resolvePreviewState(def, previewTier, cell);
        Block previewBlock = preview.getBlock();
        int sameCount = countBlocksOfType(def, variant, previewTier, previewBlock);

        List<ReplacementCandidate> candidates = new ArrayList<>();
        Set<Block> seen = new LinkedHashSet<>();

        // 1. Controller is always strictly fixed
        if (cell.role() == StructureSlotRole.CONTROLLER) {
            addCandidate(candidates, seen, previewBlock, def.minTier(), false, true, "Controller");
            return new CellInspection(
                    def.machineId(),
                    variant.variantId(),
                    cell.relativePos(),
                    cell.role(),
                    cell.roleHintKey(),
                    preview,
                    sameCount,
                    false,
                    false,
                    List.of(),
                    "gui." + MIB.ID + ".inspect.constraint.fixed_controller",
                    List.of(),
                    Collections.unmodifiableList(candidates));
        }

        // 2. Collect every genuine block passing the real SimpleMember predicate
        SimpleMember member = cell.member();
        List<Block> matchedBlocks = new ArrayList<>();
        for (Block b : cell.resolvedCandidates()) {
            if (b != null && b != Blocks.AIR) {
                if (member == null || member.matchesState(b.defaultBlockState(), null)) {
                    if (!matchedBlocks.contains(b)) {
                        matchedBlocks.add(b);
                    }
                }
            }
        }
        if (member != null) {
            for (Block b : findAllBlocksMatchingMember(member)) {
                if (!matchedBlocks.contains(b)) {
                    matchedBlocks.add(b);
                }
            }
        }

        // Sort structural candidates cleanly (by tier ascending, dedicated Machine Casings first, then frames, then legacy hulls)
        matchedBlocks.sort(Comparator
                .comparingInt((Block b) -> tierOrdinalOf(b))
                .thenComparingInt((Block b) -> casingPriorityOf(b))
                .thenComparing(b -> String.valueOf(BuiltInRegistries.BLOCK.getKey(b))));

        for (Block b : matchedBlocks) {
            addCandidate(candidates, seen, b, inferTierOf(b), false, true, describeBlockRequirement(b, variant));
        }

        // 3. If this cell permits hatches, also discover all real matching HatchBlockEntity blocks
        List<String> hatchTypeNames = new ArrayList<>();
        boolean allowsHatches = cell.allowsHatch();
        if (allowsHatches && cell.hatchFlags() != null) {
            HatchFlags flags = cell.hatchFlags();
            Map<HatchType, List<Block>> byType = getHatchBlocksByType();
            for (HatchType ht : flags.values()) {
                hatchTypeNames.add(ht.id().getPath());
                for (Block hatchBlock : byType.getOrDefault(ht, List.of())) {
                    addCandidate(candidates, seen, hatchBlock, inferTierOf(hatchBlock), true, true,
                            "Hatch (" + ht.id().getPath() + ")");
                }
            }
        }

        // Fallback safety if predicate could not match any defaultBlockState (e.g., BlockEntity-only predicate)
        if (candidates.isEmpty() && previewBlock != Blocks.AIR) {
            addCandidate(candidates, seen, previewBlock, inferTierOf(previewBlock), false, true, "Required");
        }

        boolean replaceable = candidates.size() > 1 || allowsHatches;

        // Build honest human-readable constraint summary from real cell metadata
        String constraintKey;
        List<String> constraintArgs = new ArrayList<>();
        if (cell.role() == StructureSlotRole.CASING) {
            if (allowsHatches) {
                constraintKey = "gui." + MIB.ID + ".inspect.constraint.casing_or_hatch";
                constraintArgs.add(def.minTier().code());
            } else {
                constraintKey = "gui." + MIB.ID + ".inspect.constraint.casing_only";
                constraintArgs.add(def.minTier().code());
            }
        } else if (cell.role() == StructureSlotRole.PARALLEL_CORE) {
            constraintKey = "gui." + MIB.ID + ".inspect.constraint.parallel_core";
        } else if (cell.role() == StructureSlotRole.PROCESSOR) {
            constraintKey = "gui." + MIB.ID + ".inspect.constraint.processor";
            constraintArgs.add(def.minTier().code());
        } else if (cell.role() == StructureSlotRole.SPECIAL_MODULE && variant.specialModuleSpec() != null) {
            SpecialModuleSpec spec = variant.specialModuleSpec();
            constraintKey = "gui." + MIB.ID + ".inspect.constraint.special_module";
            constraintArgs.add(spec.type().name());
            constraintArgs.add(formatSpecialLevel(spec.type(), spec.minLevel()));
        } else if (replaceable) {
            constraintKey = allowsHatches
                    ? "gui." + MIB.ID + ".inspect.constraint.multi_or_hatch"
                    : "gui." + MIB.ID + ".inspect.constraint.multi_allowed";
            constraintArgs.add(String.valueOf(candidates.size()));
        } else {
            constraintKey = "gui." + MIB.ID + ".inspect.constraint.fixed_exact";
        }

        return new CellInspection(
                def.machineId(),
                variant.variantId(),
                cell.relativePos(),
                cell.role(),
                cell.roleHintKey(),
                preview,
                sameCount,
                replaceable,
                allowsHatches,
                Collections.unmodifiableList(hatchTypeNames),
                constraintKey,
                Collections.unmodifiableList(constraintArgs),
                Collections.unmodifiableList(candidates));
    }

    /**
     * Bidirectional BOM -> 3D reverse lookup: returns all canonical cell positions in {@code variant}
     * whose resolved block at {@code previewTier} matches {@code targetItem}, ordered by (Y, Z, X).
     */
    public static List<BlockPos> findPositionsForItem(
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            TechTier previewTier,
            Item targetItem) {
        if (targetItem == null) {
            return List.of();
        }
        List<BlockPos> matches = new ArrayList<>();
        for (StructureCell cell : variant.cells().values()) {
            if (cell.requiredAir()) continue;
            Block resolved = resolvePreviewState(def, previewTier, cell).getBlock();
            if (resolved.asItem() == targetItem) {
                matches.add(cell.relativePos());
            }
        }
        matches.sort(Comparator
                .comparingInt((BlockPos p) -> p.getY())
                .thenComparingInt((BlockPos p) -> p.getZ())
                .thenComparingInt((BlockPos p) -> p.getX()));
        return Collections.unmodifiableList(matches);
    }

    public static int countBlocksOfType(
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            TechTier previewTier,
            Block targetBlock) {
        int count = 0;
        for (StructureCell cell : variant.cells().values()) {
            if (cell.requiredAir()) continue;
            if (resolvePreviewState(def, previewTier, cell).getBlock() == targetBlock) {
                count++;
            }
        }
        return count;
    }

    private static List<Block> findAllBlocksMatchingMember(SimpleMember member) {
        return MEMBER_MATCH_CACHE.computeIfAbsent(member, m -> {
            List<Block> matched = new ArrayList<>();
            for (Block b : BuiltInRegistries.BLOCK) {
                if (b == Blocks.AIR) continue;
                try {
                    if (m.matchesState(b.defaultBlockState(), null)) {
                        matched.add(b);
                    }
                } catch (Throwable ignored) {
                    // Defensive against third-party SimpleMembers expecting non-null BlockEntity
                }
            }
            return Collections.unmodifiableList(matched);
        });
    }

    private static Map<HatchType, List<Block>> getHatchBlocksByType() {
        Map<HatchType, List<Block>> cached = HATCH_BLOCKS_BY_TYPE;
        if (cached != null) {
            return cached;
        }
        Map<HatchType, List<Block>> map = new LinkedHashMap<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (b instanceof MachineBlock mb) {
                try {
                    if (mb.getBlockEntityInstance() instanceof HatchBlockEntity hbe) {
                        HatchType ht = hbe.getHatchType();
                        if (ht != null) {
                            map.computeIfAbsent(ht, k -> new ArrayList<>()).add(b);
                        }
                    }
                } catch (Throwable ignored) {
                    // Ignore non-instantiable prototype blocks
                }
            }
        }
        for (List<Block> list : map.values()) {
            list.sort(Comparator.comparing(b -> String.valueOf(BuiltInRegistries.BLOCK.getKey(b))));
        }
        HATCH_BLOCKS_BY_TYPE = Collections.unmodifiableMap(map);
        return HATCH_BLOCKS_BY_TYPE;
    }

    private static void addCandidate(
            List<ReplacementCandidate> out,
            Set<Block> seen,
            Block block,
            @Nullable TechTier tier,
            boolean isHatch,
            boolean valid,
            String note) {
        if (block == null || block == Blocks.AIR || !seen.add(block)) {
            return;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        out.add(new ReplacementCandidate(block, id, tier, isHatch, valid, note));
    }

    @Nullable
    private static TechTier inferTierOf(Block b) {
        TechTier casingTier = ModuleBlocks.tierOfCasing(b);
        if (casingTier != null) return casingTier;
        if (b instanceof ParallelCoreBlock pc) return pc.getTier();
        if (b instanceof MulticoreProcessorBlock mp) return mp.getTier();
        if (b instanceof SpecialModuleBlock sm) return sm.getTier();
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
        if (id != null) {
            String p = id.getPath();
            if (p.equals("cupronickel_coil")) return TechTier.MV;
            if (p.equals("kanthal_coil")) return TechTier.HV;
            if (p.startsWith("lv_") || p.contains("basic_")) return TechTier.LV;
            if (p.startsWith("mv_") || p.contains("advanced_")) return TechTier.MV;
            if (p.startsWith("hv_") || p.contains("turbo_")) return TechTier.HV;
            if (p.startsWith("ev_") || p.contains("highly_advanced_")) return TechTier.EV;
            if (p.startsWith("iv_")) return TechTier.IV;
            if (p.startsWith("luv_")) return TechTier.LUV;
            if (p.startsWith("zpm_")) return TechTier.ZPM;
            if (p.startsWith("qt_") || p.contains("quantum_") || p.contains("superconductor_")) return TechTier.QT;
            if (p.startsWith("st_")) return TechTier.ST;
        }
        return null;
    }

    private static int tierOrdinalOf(Block b) {
        TechTier t = inferTierOf(b);
        return t != null ? t.ordinal() : 99;
    }

    private static int casingPriorityOf(Block b) {
        if (ModuleBlocks.isDedicatedIndustrialCasing(b)) return 0;
        if (b instanceof com.mib.modern_industrialization_beyond.visual.VisualFrameBlock) return 1;
        if (ModuleBlocks.isLegacyHull(b)) return 2;
        return 3;
    }

    private static String describeBlockRequirement(Block b, StructureVariant variant) {
        TechTier casingTier = ModuleBlocks.tierOfCasing(b);
        if (casingTier != null) {
            if (ModuleBlocks.isDedicatedIndustrialCasing(b)) {
                return casingTier.code() + " Machine Casing";
            }
            if (b instanceof com.mib.modern_industrialization_beyond.visual.VisualFrameBlock) {
                return casingTier.code() + " Visual Frame";
            }
            return casingTier.code() + " Legacy Hull (Compat)";
        }
        if (b instanceof ParallelCoreBlock pc) {
            return pc.getTier().code() + " Parallel Core";
        }
        if (b instanceof MulticoreProcessorBlock mp) {
            return mp.getTier().code() + " Multicore (" + mp.getTier().defaultMaxThreads() + "T)";
        }
        if (b instanceof SpecialModuleBlock sm) {
            return formatSpecialLevel(sm.getModuleType(), sm.getLevelValue());
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
        if (ModuleBlocks.VANILLA_CUPRONICKEL_COIL.equals(id)) return "1800K Coil";
        if (ModuleBlocks.VANILLA_KANTHAL_COIL.equals(id)) return "2700K Coil";
        return "Valid Block";
    }

    private static String formatSpecialLevel(SpecialModuleType type, int level) {
        return switch (type) {
            case HEATING_COIL -> level + "K";
            case COOLING_MODULE -> "Cryo L" + level;
            case CLEANROOM_FILTER -> "Clean L" + level;
            case DIMENSIONAL_ANCHOR -> "Anchor L" + level;
        };
    }
}
