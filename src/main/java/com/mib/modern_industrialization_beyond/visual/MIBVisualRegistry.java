package com.mib.modern_industrialization_beyond.visual;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.models.MachineModelClientData;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.visual.SurfaceMaterialProfile.RenderStrategy;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * Central unified visual profile registry covering ALL eligible MIB structural blocks AND
 * verified Modern Industrialization 2.5.13 native multiblock structural blocks:
 * - All 9 tech tier hulls (each with its OWN unique materialId — ZERO tier convergence!)
 * - All 6 MIB replaceable Visual Frames
 * - MIB structural glass, load-bearing frames, architectural modules, cores, processors & special modules
 * - Verified MI 2.5.13 native multiblock casings, pipe casings, and coils (never overwrites MI textures!)
 * - Live MachineBlockEntity / HatchBlockEntity casing inheritance awareness
 */
public final class MIBVisualRegistry {
    private static final Map<ResourceLocation, SurfaceMaterialProfile> BLOCK_PROFILES = new LinkedHashMap<>();
    private static final Map<ResourceLocation, SurfaceMaterialProfile> CASING_KEY_PROFILES = new LinkedHashMap<>();

    /**
     * Verified MI 2.5.13 native multiblock casings (audited directly from modern-industrialization-2.5.13.jar).
     * Pair format: { blockPath, machineCasingKeyPath (or null if no standalone MachineCasing key) }.
     */
    private static final List<String[]> MI_NATIVE_CASINGS = List.of(
            new String[] { "bronze_machine_casing", "bronze" },
            new String[] { "steel_machine_casing", "steel" },
            new String[] { "bronze_plated_bricks", "bronze_plated_bricks" },
            new String[] { "fire_clay_bricks", "firebricks" },
            new String[] { "heatproof_machine_casing", "heatproof_machine_casing" },
            new String[] { "frostproof_machine_casing", "frostproof_machine_casing" },
            new String[] { "clean_stainless_steel_machine_casing", "clean_stainless_steel_machine_casing" },
            new String[] { "solid_titanium_machine_casing", "solid_titanium_machine_casing" },
            new String[] { "blastproof_casing", null },
            new String[] { "nuclear_casing", "nuclear_casing" },
            new String[] { "plasma_handling_iridium_machine_casing", "plasma_handling_iridium_machine_casing" },
            new String[] { "fusion_chamber", null },
            new String[] { "advanced_machine_casing", null },
            new String[] { "turbo_machine_casing", null },
            new String[] { "highly_advanced_machine_casing", "titanium" },
            new String[] { "quantum_machine_casing", null }
    );

    /** Verified MI 2.5.13 native multiblock pipe casings (load-bearing conduit frames). */
    private static final List<String[]> MI_NATIVE_PIPES = List.of(
            new String[] { "bronze_machine_casing_pipe", null },
            new String[] { "steel_machine_casing_pipe", null },
            new String[] { "stainless_steel_machine_casing_pipe", "stainless_steel_machine_casing_pipe" },
            new String[] { "titanium_machine_casing_pipe", "titanium_machine_casing_pipe" },
            new String[] { "iridium_machine_casing_pipe", null },
            new String[] { "nuclear_alloy_machine_casing_pipe", null }
    );

    /** Verified MI 2.5.13 native multiblock heating/superconductor coils. */
    private static final List<String> MI_NATIVE_COILS = List.of(
            "cupronickel_coil",
            "kanthal_coil",
            "superconductor_coil"
    );

    static {
        // 1. All 9 Tech Tiers — EVERY SINGLE TIER has BOTH its dedicated Industrial Machine Casing
        //    (casing_lv..casing_st, primary multiblock surface) AND its distinct Tier Machine Hull (tier_lv..tier_st)!
        for (TierMaterialProfile tierProfile : TierMaterialProfile.values()) {
            registerBlockAndCasing(
                    tierProfile.industrialCasingBlockId(),
                    tierProfile.industrialCasingKey(),
                    tierProfile.industrialCasingProfile());
            registerBlockAndCasing(
                    tierProfile.hullBlockId(),
                    tierProfile.casingKey(),
                    tierProfile.surfaceProfile());
        }

        // 2. All 6 MIB Replaceable Visual Frames — each has its OWN dedicated 5-tile CTM set & materialId
        for (VisualFrameProfile frame : VisualFrameProfile.values()) {
            SurfaceMaterialProfile sp = new SurfaceMaterialProfile(
                    "frame_" + frame.id(),
                    RenderStrategy.DEDICATED_5TILE_CTM,
                    frame.id(),
                    frame.connectionGroup(),
                    TransitionGroup.CASING_METAL,
                    15 + frame.ordinal(),
                    false);
            registerBlockAndCasing(frame.blockId(), frame.casingKey(), sp);
        }

        // 3. MIB Structural Glass (dedicated transparent CTM + metallic window frame transitions!)
        registerBlockOnly(MIB.id("industrial_glass"), new SurfaceMaterialProfile(
                "mib_industrial_glass",
                RenderStrategy.DEDICATED_5TILE_CTM,
                "industrial_glass",
                null,
                TransitionGroup.STRUCTURAL_GLASS,
                30,
                true));
        registerBlockOnly(MIB.id("reaction_vessel_glass"), new SurfaceMaterialProfile(
                "mib_reaction_vessel_glass",
                RenderStrategy.DEDICATED_5TILE_CTM,
                "reaction_vessel_glass",
                null,
                TransitionGroup.STRUCTURAL_GLASS,
                31,
                true));

        // 4. MIB Heavy Load-Bearing Structural Frames (dedicated CTM + bolted flange transitions!)
        registerBlockOnly(MIB.id("structural_frame"), new SurfaceMaterialProfile(
                "mib_structural_frame",
                RenderStrategy.DEDICATED_5TILE_CTM,
                "structural_frame",
                null,
                TransitionGroup.LOAD_FRAME,
                25,
                false));
        registerBlockOnly(MIB.id("precision_conveyor_frame"), new SurfaceMaterialProfile(
                "mib_precision_conveyor_frame",
                RenderStrategy.DEDICATED_5TILE_CTM,
                "precision_conveyor_frame",
                null,
                TransitionGroup.LOAD_FRAME,
                26,
                false));

        // 5. MIB Functional Architectural Modules (preserve unique artwork, add flush mounting bezel transitions!)
        for (String modPath : List.of(
                "grinding_gearbox",
                "hydraulic_press_cylinder",
                "electrode_array",
                "centrifuge_rotor_casing",
                "vacuum_chamber_module",
                "magnetic_confinement_coil",
                "quantum_compute_matrix")) {
            registerBlockOnly(MIB.id(modPath), new SurfaceMaterialProfile(
                    "mib_mod_" + modPath,
                    RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                    null,
                    null,
                    TransitionGroup.FUNCTIONAL_MODULE,
                    28,
                    false));
        }

        // 6. MIB Modular Upgrade Blocks (Parallel Cores, Multicore Processors, Special Modules)
        for (TechTier tier : TechTier.values()) {
            String corePath = tier.idName() + "_parallel_core";
            registerBlockOnly(MIB.id(corePath), new SurfaceMaterialProfile(
                    "mib_core_" + corePath,
                    RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                    null,
                    null,
                    TransitionGroup.FUNCTIONAL_MODULE,
                    28,
                    false));
            if (tier.isMultithreadingAllowed()) {
                String procPath = tier.idName() + "_multicore_processor";
                registerBlockOnly(MIB.id(procPath), new SurfaceMaterialProfile(
                        "mib_proc_" + procPath,
                        RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                        null,
                        null,
                        TransitionGroup.FUNCTIONAL_MODULE,
                        28,
                        false));
            }
        }
        for (String specialPath : List.of(
                "nichrome_coil",
                "superalloy_coil",
                "plasma_coil",
                "superconducting_cooling_module",
                "cryogenic_flux_cooling_module",
                "cleanroom_filter_module",
                "dimensional_anchor_module")) {
            registerBlockOnly(MIB.id(specialPath), new SurfaceMaterialProfile(
                    "mib_special_" + specialPath,
                    RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                    null,
                    null,
                    TransitionGroup.FUNCTIONAL_MODULE,
                    28,
                    false));
        }

        // 7. Verified MI 2.5.13 Native Multiblock Casings (100% preserves MI original textures!)
        for (String[] pair : MI_NATIVE_CASINGS) {
            ResourceLocation blockId = MI.id(pair[0]);
            ResourceLocation casingKey = pair[1] != null ? MI.id(pair[1]) : null;
            SurfaceMaterialProfile sp = new SurfaceMaterialProfile(
                    "mi_" + pair[0],
                    RenderStrategy.NATIVE_SPRITE_CTM,
                    null,
                    null,
                    TransitionGroup.MI_NATIVE_CASING,
                    12,
                    false);
            registerBlockAndCasing(blockId, casingKey, sp);
        }

        // 8. Verified MI 2.5.13 Native Pipe Casings (Load-Bearing / Conduit Frames)
        for (String[] pair : MI_NATIVE_PIPES) {
            ResourceLocation blockId = MI.id(pair[0]);
            ResourceLocation casingKey = pair[1] != null ? MI.id(pair[1]) : null;
            SurfaceMaterialProfile sp = new SurfaceMaterialProfile(
                    "mi_" + pair[0],
                    RenderStrategy.NATIVE_SPRITE_CTM,
                    null,
                    null,
                    TransitionGroup.LOAD_FRAME,
                    24,
                    false);
            registerBlockAndCasing(blockId, casingKey, sp);
        }

        // 9. Verified MI 2.5.13 Native Coils (Functional Modules)
        for (String coilPath : MI_NATIVE_COILS) {
            ResourceLocation blockId = MI.id(coilPath);
            registerBlockOnly(blockId, new SurfaceMaterialProfile(
                    "mi_" + coilPath,
                    RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                    null,
                    null,
                    TransitionGroup.FUNCTIONAL_MODULE,
                    28,
                    false));
        }

        // 10. Vanilla glass used in MI Large Tanks (preserves vanilla texture & transparency, adds clean connected edges + metal window mullions!)
        registerBlockOnly(ResourceLocation.withDefaultNamespace("glass"), new SurfaceMaterialProfile(
                "vanilla_glass",
                RenderStrategy.NATIVE_SPRITE_CTM,
                null,
                null,
                TransitionGroup.STRUCTURAL_GLASS,
                30,
                true));

        // 11. Additional MI MachineCasing keys for linked hatches (Coke Oven bricks, bricked boilers, steel crate)
        for (String extraCasing : List.of("bricks", "bricked_bronze", "bricked_steel", "steel_crate")) {
            CASING_KEY_PROFILES.put(MI.id(extraCasing), new SurfaceMaterialProfile(
                    "mi_" + extraCasing,
                    RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                    null,
                    null,
                    TransitionGroup.MI_NATIVE_CASING,
                    12,
                    false));
        }
    }

    private static void registerBlockOnly(ResourceLocation blockId, SurfaceMaterialProfile profile) {
        BLOCK_PROFILES.put(blockId, profile);
    }

    private static void registerBlockAndCasing(
            ResourceLocation blockId,
            @Nullable ResourceLocation casingKey,
            SurfaceMaterialProfile profile) {
        BLOCK_PROFILES.put(blockId, profile);
        if (casingKey != null) {
            CASING_KEY_PROFILES.put(casingKey, profile);
        }
    }

    private MIBVisualRegistry() {}

    public static void init() {
        // Trigger static registration after MIBBlocks, MIBVisualFrames, IndustrialArchBlocks & ModuleBlocks
    }

    public static Set<ResourceLocation> allRegisteredBlockIds() {
        return Collections.unmodifiableSet(BLOCK_PROFILES.keySet());
    }

    @Nullable
    public static SurfaceMaterialProfile profileOfBlockId(@Nullable ResourceLocation blockId) {
        return blockId != null ? BLOCK_PROFILES.get(blockId) : null;
    }

    @Nullable
    public static SurfaceMaterialProfile profileOfBlock(@Nullable Block block) {
        if (block == null) {
            return null;
        }
        return BLOCK_PROFILES.get(BuiltInRegistries.BLOCK.getKey(block));
    }

    @Nullable
    public static SurfaceMaterialProfile profileOfCasingKey(@Nullable ResourceLocation casingKey) {
        return casingKey != null ? CASING_KEY_PROFILES.get(casingKey) : null;
    }

    @Nullable
    public static SurfaceMaterialProfile profileOfCasing(@Nullable MachineCasing casing) {
        return casing != null ? CASING_KEY_PROFILES.get(casing.key) : null;
    }

    public static SurfaceMaterialProfile profileOfVisualFrame(VisualFrameProfile frame) {
        SurfaceMaterialProfile p = CASING_KEY_PROFILES.get(frame.casingKey());
        if (p != null) {
            return p;
        }
        return new SurfaceMaterialProfile(
                "frame_" + frame.id(),
                RenderStrategy.DEDICATED_5TILE_CTM,
                frame.id(),
                frame.connectionGroup(),
                TransitionGroup.CASING_METAL,
                15 + frame.ordinal(),
                false);
    }

    /**
     * Resolves the active {@link SurfaceMaterialProfile} at any live world position:
     * 1. For {@link MachineBlockEntity} (small machines, large controllers, MI/MIB hatches, vanilla MI machines):
     *    inspects its live {@link MachineModelClientData#casing}. If it is an unlinked {@link HatchBlockEntity},
     *    resolves its default casing / hatch transition group cleanly!
     * 2. For any registered MIB or verified MI structural block: returns its exact profile.
     */
    @Nullable
    public static SurfaceMaterialProfile profileAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof MachineBlockEntity mbe) {
            MachineModelClientData data = mbe.getMachineModelData();
            MachineCasing effectiveCasing = data == null ? null : data.casing;
            // Native MI controllers may intentionally leave ModelData.casing null: their
            // BakedModel supplies its own casing, while the registered shape supplies the
            // equivalent material to neighboring faces. Without this, CTM is one-sided.
            if (effectiveCasing == null && mbe instanceof aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity multi) {
                var shape = multi.getActiveShape();
                if (shape != null) effectiveCasing = shape.hatchCasing;
            }
            SurfaceMaterialProfile casingProfile = effectiveCasing == null ? null : profileOfCasing(effectiveCasing);
            if (be instanceof HatchBlockEntity hatch) {
                if (casingProfile != null) {
                    // Linked hatch shares the parent multiblock's EXACT materialId for seamless FULL_CONNECT
                    // with parent walls, while declaring HATCH_PORT transitionGroup for heterogeneous edges!
                    return new SurfaceMaterialProfile(
                            casingProfile.materialId(),
                            casingProfile.renderStrategy(),
                            casingProfile.ctmTextureFolder(),
                            casingProfile.connectionGroup(),
                            TransitionGroup.HATCH_PORT,
                            TransitionGroup.HATCH_PORT.priority(),
                            false);
                }
                // Unlinked hatch keeps its own distinct hatch identity and transitions via HATCH_BEZEL
                ResourceLocation blockKey = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                return new SurfaceMaterialProfile(
                        "hatch_" + blockKey.getNamespace() + "_" + blockKey.getPath(),
                        RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                        null,
                        null,
                        TransitionGroup.HATCH_PORT,
                        TransitionGroup.HATCH_PORT.priority(),
                        false);
            }
            if (casingProfile != null) {
                return casingProfile;
            }
        }
        SurfaceMaterialProfile registered = profileOfBlock(state.getBlock());
        if (registered != null) {
            return registered;
        }
        // Fallback neighbor recognition for vanilla/modded glass in MI Large Tanks (#c:glass_blocks)
        // so steel_machine_casing emits crisp GLASS_WINDOW_FRAME seams without globally hijacking vanilla glass!
        if (state.is(Tags.Blocks.GLASS_BLOCKS)) {
            ResourceLocation blockKey = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            return new SurfaceMaterialProfile(
                    "tag_glass_" + blockKey.getNamespace() + "_" + blockKey.getPath(),
                    RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                    null,
                    null,
                    TransitionGroup.STRUCTURAL_GLASS,
                    TransitionGroup.STRUCTURAL_GLASS.priority(),
                    true);
        }
        return null;
    }
}
