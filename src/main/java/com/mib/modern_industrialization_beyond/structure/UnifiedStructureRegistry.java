package com.mib.modern_industrialization_beyond.structure;

import aztech.modern_industrialization.compat.rei.machines.ReiMachineRecipes;
import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.multiblocks.HatchFlags;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import aztech.modern_industrialization.machines.multiblocks.SimpleMember;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition.BuildCapability;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition.StructureOrigin;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Central registry for all {@link UnifiedMultiblockDefinition}s:
 * - Holds all MIB v2 architectural multiblocks (plus legacy v1 migration definitions).
 * - Automatically adapts every real vanilla MI & third-party MI addon multiblock from
 *   {@link ReiMachineRecipes#multiblockShapes} with accurate slot roles, inferred tech tier,
 *   preserved original MI casings, and honest auto-build capability auditing.
 */
public final class UnifiedStructureRegistry {
    private static final Map<ResourceLocation, UnifiedMultiblockDefinition> REGISTRY = new LinkedHashMap<>();
    private static boolean vanillaSynced = false;

    private UnifiedStructureRegistry() {}

    public static synchronized void register(UnifiedMultiblockDefinition definition) {
        REGISTRY.put(definition.machineId(), definition);
    }

    @Nullable
    public static UnifiedMultiblockDefinition get(ResourceLocation machineId) {
        return REGISTRY.get(machineId);
    }

    public static Collection<UnifiedMultiblockDefinition> all() {
        return Collections.unmodifiableCollection(REGISTRY.values());
    }

    public static List<UnifiedMultiblockDefinition> allMibDefinitions() {
        return REGISTRY.values().stream()
                .filter(d -> d.origin() == StructureOrigin.MIB)
                .toList();
    }

    public static List<UnifiedMultiblockDefinition> allVanillaAdaptedDefinitions() {
        return REGISTRY.values().stream()
                .filter(UnifiedMultiblockDefinition::isVanillaAdapted)
                .toList();
    }

    public static List<UnifiedMultiblockDefinition> allByOrigin(@Nullable StructureOrigin origin) {
        if (origin == null) {
            return allUnifiedOrdered();
        }
        return REGISTRY.values().stream()
                .filter(d -> d.origin() == origin)
                .toList();
    }

    /**
     * Returns all structures in deterministic order: MIB structures first (preserving registration order),
     * followed by MI Native structures sorted by path, followed by any third-party MI addon structures.
     */
    public static List<UnifiedMultiblockDefinition> allUnifiedOrdered() {
        List<UnifiedMultiblockDefinition> out = new ArrayList<>(REGISTRY.size());
        out.addAll(allMibDefinitions());
        REGISTRY.values().stream()
                .filter(d -> d.origin() == StructureOrigin.MI_NATIVE)
                .sorted(Comparator.comparing(d -> d.machineId().getPath()))
                .forEach(out::add);
        REGISTRY.values().stream()
                .filter(d -> d.origin() == StructureOrigin.ADDON)
                .sorted(Comparator.comparing(d -> d.machineId().toString()))
                .forEach(out::add);
        return Collections.unmodifiableList(out);
    }

    /**
     * Discovers and adapts every registered MI & third-party addon multiblock shape into
     * {@link UnifiedMultiblockDefinition}s. Cached once after FMLCommonSetupEvent.
     */
    public static synchronized void syncVanillaMIMultiblocks() {
        if (vanillaSynced) {
            return;
        }
        vanillaSynced = true;

        Map<ResourceLocation, List<ReiMachineRecipes.MultiblockShape>> grouped = new LinkedHashMap<>();
        for (ReiMachineRecipes.MultiblockShape shape : ReiMachineRecipes.multiblockShapes) {
            if (REGISTRY.containsKey(shape.machine())) {
                // Already registered natively by MIB with richer role/variant metadata
                continue;
            }
            grouped.computeIfAbsent(shape.machine(), k -> new ArrayList<>()).add(shape);
        }

        int buildableCount = 0;
        int previewOnlyCount = 0;
        for (Map.Entry<ResourceLocation, List<ReiMachineRecipes.MultiblockShape>> entry : grouped.entrySet()) {
            ResourceLocation machineId = entry.getKey();
            List<StructureVariant> variants = new ArrayList<>();
            int idx = 0;
            TechTier inferredTier = TechTier.LV;
            for (ReiMachineRecipes.MultiblockShape shape : entry.getValue()) {
                idx++;
                String alt = shape.alternative() != null && !shape.alternative().isBlank()
                        ? shape.alternative()
                        : ("variant_" + idx);
                StructureVariant adapted = adaptMIShape(machineId, alt, idx, shape.shapeTemplate());
                variants.add(adapted);
                if (idx == 1) {
                    inferredTier = inferTierFromMIShape(machineId, shape.shapeTemplate());
                }
            }
            if (!variants.isEmpty()) {
                StructureOrigin origin = "modern_industrialization".equals(machineId.getNamespace())
                        ? StructureOrigin.MI_NATIVE
                        : StructureOrigin.ADDON;
                CapabilityCheck cap = evaluateBuildCapability(machineId, variants.getFirst());
                if (cap.capability() == BuildCapability.FULL_BUILD_AND_DISMANTLE) {
                    buildableCount++;
                } else {
                    previewOnlyCount++;
                }
                REGISTRY.put(machineId, new UnifiedMultiblockDefinition(
                        machineId,
                        inferredTier,
                        true,
                        origin,
                        cap.capability(),
                        cap.reason(),
                        variants));
            }
        }
        MIB.LOGGER.info("UnifiedStructureRegistry synced: {} MIB + {} vanilla/addon MI multiblocks ({} buildable, {} preview-only).",
                allMibDefinitions().size(), allVanillaAdaptedDefinitions().size(), buildableCount, previewOnlyCount);
    }

    public static StructureVariant adaptMIShape(
            ResourceLocation machineId,
            String variantId,
            int sizeTier,
            ShapeTemplate template) {
        Map<BlockPos, StructureCell> cells = new LinkedHashMap<>();
        cells.put(BlockPos.ZERO, new StructureCell(
                BlockPos.ZERO,
                StructureSlotRole.CONTROLLER,
                null,
                null,
                () -> {
                    Block b = BuiltInRegistries.BLOCK.get(machineId);
                    return b != null && b != Blocks.AIR ? List.of(b) : List.of();
                },
                false,
                "role." + MIB.ID + ".controller"));

        Block hatchCasingBlock = null;
        if (template.hatchCasing != null && template.hatchCasing.imitatedBlock != null) {
            try {
                hatchCasingBlock = template.hatchCasing.imitatedBlock.get();
            } catch (Throwable ignored) {
                hatchCasingBlock = null;
            }
        }

        for (Map.Entry<BlockPos, SimpleMember> e : template.simpleMembers.entrySet()) {
            BlockPos pos = e.getKey();
            if (pos.equals(BlockPos.ZERO)) {
                continue;
            }
            SimpleMember member = e.getValue();
            HatchFlags flags = template.hatchFlags.get(pos);
            BlockState previewState = member.getPreviewState();
            Block previewBlock = previewState.getBlock();
            boolean isRequiredAir = previewState.isAir();

            StructureSlotRole role = classifyMISlotRole(previewBlock, flags, hatchCasingBlock);
            String roleHint = switch (role) {
                case GLASS -> "role." + MIB.ID + ".glass";
                case FRAME -> "role." + MIB.ID + ".frame";
                case SPECIAL_MODULE -> "role." + MIB.ID + ".special_module";
                case CASING -> (flags != null && !flags.values().isEmpty())
                        ? "role." + MIB.ID + ".casing_or_hatch"
                        : "role." + MIB.ID + ".casing";
                default -> "role." + MIB.ID + ".structural";
            };

            cells.put(pos, new StructureCell(
                    pos,
                    role,
                    member,
                    flags,
                    () -> List.of(member.getPreviewState().getBlock()),
                    isRequiredAir,
                    roleHint));
        }

        return new StructureVariant(
                variantId,
                1,
                "variant." + MIB.ID + "." + variantId,
                sizeTier,
                cells,
                null,
                null,
                null,
                template.hatchCasing);
    }

    private static StructureSlotRole classifyMISlotRole(
            Block block,
            @Nullable HatchFlags flags,
            @Nullable Block hatchCasingBlock) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        String path = id != null ? id.getPath() : "";
        if (block instanceof TransparentBlock || path.contains("glass")) {
            return StructureSlotRole.GLASS;
        }
        if (path.endsWith("_coil") || path.contains("_coil_")) {
            return StructureSlotRole.SPECIAL_MODULE;
        }
        if (path.contains("_pipe") || path.contains("frame") || path.contains("chain")) {
            return StructureSlotRole.FRAME;
        }
        if ((flags != null && !flags.values().isEmpty())
                || (hatchCasingBlock != null && block == hatchCasingBlock)
                || path.contains("casing")
                || path.contains("brick")
                || path.contains("hull")) {
            return StructureSlotRole.CASING;
        }
        return StructureSlotRole.MECHANICAL;
    }

    private static TechTier inferTierFromMIShape(ResourceLocation machineId, ShapeTemplate template) {
        String idPath = machineId.getPath();
        MachineCasing hc = template.hatchCasing;
        String casingPath = hc != null ? hc.key.getPath() : "";

        if (idPath.contains("fusion") || idPath.contains("plasma") || casingPath.contains("iridium") || casingPath.contains("superconductor")) {
            return TechTier.QT;
        }
        if (idPath.contains("nuclear") || casingPath.contains("nuclear") || casingPath.contains("titanium") || casingPath.equals("ev")) {
            return TechTier.EV;
        }
        if (idPath.contains("distillation") || idPath.contains("vacuum_freezer") || idPath.contains("implosion")
                || idPath.contains("large_diesel") || idPath.contains("large_steam_turbine") || idPath.contains("pressurizer")
                || casingPath.contains("stainless") || casingPath.contains("frostproof") || casingPath.equals("hv")) {
            return TechTier.HV;
        }
        if (idPath.contains("electric_blast") || idPath.contains("oil_drilling") || idPath.contains("heat_exchanger")
                || idPath.contains("electric_quarry") || casingPath.contains("heatproof") || casingPath.equals("mv")) {
            return TechTier.MV;
        }
        return TechTier.LV;
    }

    private record CapabilityCheck(BuildCapability capability, String reason) {}

    /**
     * Strictly audits whether a real adapted MI multiblock can be safely auto-built & dismantled
     * (every non-air structural block & controller must resolve to a valid registered block with a real Item).
     */
    private static CapabilityCheck evaluateBuildCapability(ResourceLocation machineId, StructureVariant variant) {
        Block controller = BuiltInRegistries.BLOCK.get(machineId);
        if (controller == null || controller == Blocks.AIR || controller.asItem() == Items.AIR) {
            return new CapabilityCheck(BuildCapability.PREVIEW_ONLY, "missing_controller_item");
        }
        for (StructureCell cell : variant.cells().values()) {
            if (cell.role() == StructureSlotRole.CONTROLLER || cell.requiredAir()) {
                continue;
            }
            BlockState st = cell.previewState();
            if (st == null || st.isAir()) {
                return new CapabilityCheck(BuildCapability.PREVIEW_ONLY, "unresolved_block_state");
            }
            Block b = st.getBlock();
            if (b == Blocks.AIR || b.asItem() == Items.AIR) {
                ResourceLocation bid = BuiltInRegistries.BLOCK.getKey(b);
                return new CapabilityCheck(BuildCapability.PREVIEW_ONLY, "unplaceable_block:" + bid);
            }
        }
        return new CapabilityCheck(BuildCapability.FULL_BUILD_AND_DISMANTLE, "");
    }
}
