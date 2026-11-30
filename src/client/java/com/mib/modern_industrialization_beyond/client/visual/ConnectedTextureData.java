package com.mib.modern_industrialization_beyond.client.visual;

import com.mib.modern_industrialization_beyond.visual.PackedVisualNeighbors;
import com.mib.modern_industrialization_beyond.visual.SurfaceMaterialProfile;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * Client-side NeoForge {@link ModelProperty} keys for MIB's zero-mixin 47-state CTM,
 * symmetric heterogeneous Transition Overlays, and 3D multiblock preview visual injection.
 */
public final class ConnectedTextureData {
    /** Combined 48-bit CTM + 72-bit 4-edge transition mask across all 6 faces. */
    public static final ModelProperty<PackedVisualNeighbors> VISUAL_NEIGHBORS = new ModelProperty<>();

    /** Legacy/compact 48-bit 6-face x 8-neighbor CTM mask (kept synchronized for compatibility). */
    public static final ModelProperty<Long> FACE_MASKS = new ModelProperty<>();

    /** Optional Visual Frame profile override (used by 3D preview frame switching). */
    public static final ModelProperty<VisualFrameProfile> PREVIEW_PROFILE = new ModelProperty<>();

    /** Optional explicit SurfaceMaterialProfile override (used by 3D preview for tier/MI fidelity). */
    public static final ModelProperty<SurfaceMaterialProfile> PREVIEW_SURFACE = new ModelProperty<>();

    private ConnectedTextureData() {}
}
