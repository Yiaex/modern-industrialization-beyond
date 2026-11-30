package com.mib.modern_industrialization_beyond.machine.tooltip;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * Central registry of independent industrial mechanism definitions and 3-layer (Default / Shift / Ctrl)
 * tooltip rendering for all 20 MIB large modular multiblock machines.
 */
public final class MachineTooltipRegistry {
    private static final Map<ResourceLocation, MachineTooltipDefinition> DEFINITIONS = new LinkedHashMap<>();

    static {
        // MV General Large Machines
        register("large_industrial_assembler", false, false, false);
        register("large_industrial_macerator", false, false, false);
        register("large_industrial_compressor", false, false, false);
        register("large_industrial_cutting_machine", false, false, false);
        register("large_industrial_mixer", false, false, false);

        // HV General Large Machines
        register("large_industrial_electrolyzer", false, false, false);
        register("large_industrial_centrifuge", false, false, false);
        register("large_industrial_chemical_reactor", false, false, false);
        register("large_fluid_solidifier", false, false, false);
        register("large_industrial_blast_furnace", false, true, false);
        register("large_vacuum_freezer", false, true, false);

        // EV Variable-Geometry Heavy Industry
        register("large_distillation_tower", true, false, false);
        register("industrial_assembly_line", true, false, false);

        // IV..ST Tier-Specific Manufacturing Centers & Endgame Facilities
        register("precision_manufacturing_center", false, true, false);
        register("nano_manufacturing_center", false, false, false);
        register("plasma_processing_center", false, true, false);
        register("large_fusion_reactor", false, true, false);
        register("quantum_manufacturing_center", false, false, false);
        register("large_matter_replicator", false, false, true);
        register("spacetime_manufacturing_center", false, true, false);

        // 0.2.2 Mineral Beneficiation & Hydro-Metallurgy Machines
        register("large_industrial_sifter", false, false, false);
        register("large_industrial_ore_washer", false, false, false);
        register("large_industrial_flotation_cell", false, false, false);
        register("large_industrial_filter_press", false, false, false);
    }

    private MachineTooltipRegistry() {}

    public static void register(
            String machinePath,
            boolean supportsVariableSize,
            boolean hasSpecialModuleRing,
            boolean hasBlacklistGate) {
        MachineTooltipDefinition def = MachineTooltipDefinition.forMachine(
                machinePath, supportsVariableSize, hasSpecialModuleRing, hasBlacklistGate);
        DEFINITIONS.put(def.machineId(), def);
    }

    @Nullable
    public static MachineTooltipDefinition get(ResourceLocation id) {
        return DEFINITIONS.get(id);
    }

    public static Collection<MachineTooltipDefinition> all() {
        return Collections.unmodifiableCollection(DEFINITIONS.values());
    }

    public static void appendMachineTooltip(
            ResourceLocation machineId,
            List<Component> out,
            TooltipFlag flag) {
        MachineTooltipDefinition tip = DEFINITIONS.get(machineId);
        UnifiedMultiblockDefinition structDef = UnifiedStructureRegistry.get(machineId);
        if (tip == null || structDef == null) {
            return;
        }

        // Header: live min tier + real architectural dimensions (single or variable range)
        TechTier minTier = structDef.minTier();
        String sizeStr = formatRealDimensions(structDef);
        out.add(Component.translatable("tooltip." + MIB.ID + ".controller.tier_size_v2",
                minTier.code(), sizeStr).withStyle(ChatFormatting.GOLD));

        boolean shift = flag.hasShiftDown();
        boolean ctrl = flag.hasControlDown();

        if (!shift && !ctrl) {
            // Layer 1: Default view — concise, strictly differentiated per machine
            out.add(Component.translatable(tip.shortDescriptionKey()).withStyle(ChatFormatting.WHITE));
            out.add(Component.translatable(tip.uniqueMechanismKey()).withStyle(ChatFormatting.AQUA));
            out.add(Component.translatable(tip.defaultConditionKey()).withStyle(ChatFormatting.YELLOW));
            out.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift_or_ctrl")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }

        if (shift) {
            // Layer 2: Shift detailed industrial mechanism view
            out.add(Component.translatable("tooltip." + MIB.ID + ".section.mechanism_details")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            out.add(labeled("principle", tip.workingPrincipleKey(), ChatFormatting.WHITE));
            out.add(labeled("recipes", tip.supportedRecipesKey(), ChatFormatting.AQUA));
            out.add(labeled("structure", tip.structureRequirementsKey(), ChatFormatting.GRAY));
            out.add(labeled("modules", tip.specialModulesKey(), ChatFormatting.LIGHT_PURPLE));
            out.add(labeled("params", tip.processingParamsKey(), ChatFormatting.YELLOW));
            out.add(labeled("byproducts", tip.byproductOutputKey(), ChatFormatting.GREEN));
            out.add(labeled("role", tip.industrialRoleKey(), ChatFormatting.DARK_AQUA));
            out.add(labeled("limits", tip.limitationsKey(), ChatFormatting.RED));
        }

        if (ctrl) {
            // Layer 3: Ctrl MIB modular capabilities (dynamically computed for THIS machine)
            out.add(Component.translatable("tooltip." + MIB.ID + ".section.mib_capabilities")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            out.add(Component.translatable("tooltip." + MIB.ID + ".ctrl.permanent_memory")
                    .withStyle(ChatFormatting.GREEN));

            int minParallel = minTier.defaultMaxParallel();
            int maxParallel = TechTier.ST.defaultMaxParallel();
            if (minTier == TechTier.ST) {
                out.add(Component.translatable("tooltip." + MIB.ID + ".ctrl.parallel_st_only", maxParallel)
                        .withStyle(ChatFormatting.YELLOW));
            } else {
                out.add(Component.translatable("tooltip." + MIB.ID + ".ctrl.parallel_range",
                        minTier.code(), TechTier.ST.code(), minParallel, maxParallel)
                        .withStyle(ChatFormatting.YELLOW));
            }

            if (minTier.isAtLeast(TechTier.IV)) {
                out.add(Component.translatable("tooltip." + MIB.ID + ".ctrl.threads_native",
                        minTier.defaultMaxThreads(), TechTier.ST.defaultMaxThreads())
                        .withStyle(ChatFormatting.AQUA));
            } else {
                out.add(Component.translatable("tooltip." + MIB.ID + ".ctrl.threads_upgradeable",
                        TechTier.IV.code(), TechTier.IV.defaultMaxThreads(), TechTier.ST.defaultMaxThreads())
                        .withStyle(ChatFormatting.AQUA));
            }

            if (tip.supportsVariableSize()) {
                out.add(Component.translatable("tooltip." + MIB.ID + ".ctrl.variable_geometry",
                        structDef.modernVariants().size()).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            out.add(Component.translatable("tooltip." + MIB.ID + ".ctrl.upgrade_and_terminal")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private static Component labeled(String labelSuffix, String valueKey, ChatFormatting valueColor) {
        return Component.translatable("tooltip." + MIB.ID + ".label." + labelSuffix)
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" "))
                .append(Component.translatable(valueKey).withStyle(valueColor));
    }

    public static String formatRealDimensions(UnifiedMultiblockDefinition def) {
        List<StructureVariant> modern = def.modernVariants();
        if (modern.size() <= 1) {
            StructureVariant v = def.defaultVariant();
            return v.width() + "x" + v.height() + "x" + v.depth();
        }
        int minW = Integer.MAX_VALUE, maxW = Integer.MIN_VALUE;
        int minH = Integer.MAX_VALUE, maxH = Integer.MIN_VALUE;
        int minD = Integer.MAX_VALUE, maxD = Integer.MIN_VALUE;
        for (StructureVariant v : modern) {
            minW = Math.min(minW, v.width());
            maxW = Math.max(maxW, v.width());
            minH = Math.min(minH, v.height());
            maxH = Math.max(maxH, v.height());
            minD = Math.min(minD, v.depth());
            maxD = Math.max(maxD, v.depth());
        }
        String w = minW == maxW ? String.valueOf(minW) : "(" + minW + "-" + maxW + ")";
        String h = minH == maxH ? String.valueOf(minH) : "(" + minH + "-" + maxH + ")";
        String d = minD == maxD ? String.valueOf(minD) : "(" + minD + "-" + maxD + ")";
        return w + "x" + h + "x" + d;
    }
}
