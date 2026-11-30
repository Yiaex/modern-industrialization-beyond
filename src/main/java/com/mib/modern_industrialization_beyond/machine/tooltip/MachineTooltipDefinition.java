package com.mib.modern_industrialization_beyond.machine.tooltip;

import com.mib.modern_industrialization_beyond.MIB;
import net.minecraft.resources.ResourceLocation;

/**
 * Data-driven tooltip and independent industrial mechanism definition for one MIB large multiblock machine.
 * Every text field maps to a distinct localization key in both {@code en_us.json} and {@code zh_cn.json},
 * while numerical parameters (min tier, dimensions, parallel/thread bounds, structure properties) are
 * read dynamically from {@link com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry}.
 */
public record MachineTooltipDefinition(
        ResourceLocation machineId,
        String shortDescriptionKey,
        String uniqueMechanismKey,
        String defaultConditionKey,
        String workingPrincipleKey,
        String supportedRecipesKey,
        String structureRequirementsKey,
        String specialModulesKey,
        String processingParamsKey,
        String byproductOutputKey,
        String industrialRoleKey,
        String limitationsKey,
        boolean supportsVariableSize,
        boolean hasSpecialModuleRing,
        boolean hasBlacklistGate) {

    public static MachineTooltipDefinition forMachine(
            String machinePath,
            boolean supportsVariableSize,
            boolean hasSpecialModuleRing,
            boolean hasBlacklistGate) {
        String base = "tooltip." + MIB.ID + ".machine." + machinePath + ".";
        return new MachineTooltipDefinition(
                MIB.id(machinePath),
                base + "short",
                base + "mechanism",
                base + "condition",
                base + "principle",
                base + "recipes",
                base + "structure",
                base + "modules",
                base + "params",
                base + "byproducts",
                base + "role",
                base + "limits",
                supportsVariableSize,
                hasSpecialModuleRing,
                hasBlacklistGate);
    }
}
