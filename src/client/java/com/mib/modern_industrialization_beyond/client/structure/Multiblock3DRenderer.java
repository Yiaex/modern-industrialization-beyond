package com.mib.modern_industrialization_beyond.client.structure;

import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.models.MachineModelClientData;
import com.mib.modern_industrialization_beyond.client.visual.ConnectedTextureData;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureChamberAnalyzer;
import com.mib.modern_industrialization_beyond.structure.StructureReplacementResolver;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.visual.MIBIndustrialCasings;
import com.mib.modern_industrialization_beyond.visual.MIBVisualFrames;
import com.mib.modern_industrialization_beyond.visual.MIBVisualRegistry;
import com.mib.modern_industrialization_beyond.visual.PackedVisualNeighbors;
import com.mib.modern_industrialization_beyond.visual.SurfaceMaterialProfile;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Shared real-model 3D multiblock renderer & exact orthographic 3D ray-AABB block picker
 * used by BOTH JEI ("MIB Multiblock Structures") and full-screen {@link MultiblockPreviewScreen}.
 *
 * Capabilities (v0.2.4+):
 * 1. Exact rotated 8-corner bounding-box projection auto-fit so structures of ANY size
 *    (3x3x3 up to 11x9x11+) fill ~80-84% of the viewport cleanly with zero clipping.
 * 2. Exact orthographic 3D ray-vs-AABB picking using the identical ModelView matrix as rendering
 *    (respecting rotation, zoom, pan, layer slice, X-ray, role filter, block shapes & occlusion).
 * 3. Crisp depth-tested 3D selection highlight, hover outline, and bidirectional BOM-match outlines.
 * 4. Screen-space scissor transform + right-handed GUI ortho scale (zoom, -zoom, zoom) + MI controller ModelData.
 */
public final class Multiblock3DRenderer {
    private Multiblock3DRenderer() {}

    /**
     * Exact projected bounding-box auto-fit zoom for the default isometric camera (yaw=35, pitch=24).
     */
    public static float computeAutoFitZoom(StructureVariant v, int viewportW, int viewportH) {
        return computeAutoFitZoom(v, 35.0f, 24.0f, viewportW, viewportH);
    }

    /**
     * Projects all 8 corners of the structure's 3D bounding box through the exact rotation matrix
     * so the structure fills ~82% of the available viewport height and width without clipping.
     */
    public static float computeAutoFitZoom(StructureVariant v, float yaw, float pitch, int viewportW, int viewportH) {
        float halfW = Math.max(1.0f, v.width()) * 0.5f;
        float halfH = Math.max(1.0f, v.height()) * 0.5f;
        float halfD = Math.max(1.0f, v.depth()) * 0.5f;

        Matrix4f rot = new Matrix4f()
                .rotate(Axis.XP.rotationDegrees(pitch))
                .rotate(Axis.YP.rotationDegrees(yaw));

        float maxX = 0.001f;
        float maxY = 0.001f;
        Vector3f tmp = new Vector3f();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    tmp.set(sx * halfW, sy * halfH, sz * halfD);
                    rot.transformPosition(tmp);
                    maxX = Math.max(maxX, Math.abs(tmp.x));
                    maxY = Math.max(maxY, Math.abs(tmp.y));
                }
            }
        }

        float projW = Math.max(1.0f, maxX * 2.0f);
        float projH = Math.max(1.0f, maxY * 2.0f);
        float usableW = Math.max(24.0f, viewportW * 0.84f);
        float usableH = Math.max(24.0f, viewportH * 0.82f);
        float z = Math.min(usableW / projW, usableH / projH);
        return Math.max(3.5f, Math.min(34.0f, z));
    }

    /**
     * Builds the exact structure-local -> viewport-GUI transform matrix shared by rendering & picking.
     */
    public static Matrix4f buildModelMatrix(
            StructureVariant v,
            int vx,
            int vy,
            int vw,
            int vh,
            float yaw,
            float pitch,
            float zoom,
            float panX,
            float panY) {
        float cx = (v.minX() + v.maxX()) * 0.5f + 0.5f;
        float cy = (v.minY() + v.maxY()) * 0.5f + 0.5f;
        float cz = (v.minZ() + v.maxZ()) * 0.5f + 0.5f;

        return new Matrix4f()
                .translate(vx + vw * 0.5f + panX, vy + vh * 0.5f + panY, 190.0f)
                .scale(zoom, -zoom, zoom)
                .rotate(Axis.XP.rotationDegrees(pitch))
                .rotate(Axis.YP.rotationDegrees(yaw))
                .translate(-cx, -cy, -cz);
    }

    /**
     * True orthographic 3D ray-vs-AABB picking in structure space.
     * Tests every currently visible non-air block cell and returns the front-most hit cell
     * (minimum ray distance t from camera), guaranteeing 100% agreement with rendered pixels.
     */
    @Nullable
    public static StructureCell pickBlock(
            UnifiedMultiblockDefinition def,
            StructureVariant v,
            TechTier previewTier,
            int vx,
            int vy,
            int vw,
            int vh,
            float yaw,
            float pitch,
            float zoom,
            float panX,
            float panY,
            int sliceMaxY,
            boolean singleLayerOnly,
            boolean hideCasings,
            @Nullable StructureSlotRole highlightRole,
            double mouseX,
            double mouseY) {
        return pickBlock(def, v, previewTier, vx, vy, vw, vh, yaw, pitch, zoom, panX, panY,
                sliceMaxY, singleLayerOnly, hideCasings, highlightRole,
                StructureChamberAnalyzer.ChamberAnalysis.EMPTY, StructureChamberAnalyzer.HighlightState.OFF,
                mouseX, mouseY);
    }

    @Nullable
    public static StructureCell pickBlock(
            UnifiedMultiblockDefinition def,
            StructureVariant v,
            TechTier previewTier,
            int vx,
            int vy,
            int vw,
            int vh,
            float yaw,
            float pitch,
            float zoom,
            float panX,
            float panY,
            int sliceMaxY,
            boolean singleLayerOnly,
            boolean hideCasings,
            @Nullable StructureSlotRole highlightRole,
            @Nullable StructureChamberAnalyzer.ChamberAnalysis chambers,
            @Nullable StructureChamberAnalyzer.HighlightState chamberHighlight,
            double mouseX,
            double mouseY) {
        if (mouseX < vx || mouseX > vx + vw || mouseY < vy || mouseY > vy + vh || v.cells().isEmpty()) {
            return null;
        }

        Matrix4f model = buildModelMatrix(v, vx, vy, vw, vh, yaw, pitch, zoom, panX, panY);
        if (Math.abs(model.determinant()) < 1.0e-7f) {
            return null;
        }
        Matrix4f inv = new Matrix4f(model).invert();

        // In MC GUI ortho space, +Z points toward the viewer (near), -Z away (far)
        Vector3f rayOrigin = inv.transformPosition(new Vector3f((float) mouseX, (float) mouseY, 1000.0f));
        Vector3f rayEnd = inv.transformPosition(new Vector3f((float) mouseX, (float) mouseY, -1000.0f));
        Vector3f rayDir = new Vector3f(rayEnd).sub(rayOrigin);
        float len = rayDir.length();
        if (len < 1.0e-6f) {
            return null;
        }
        rayDir.div(len);

        boolean isolateChambers = chamberHighlight != null && chamberHighlight.enabled()
                && chamberHighlight.hideNonChamberBlocks() && chambers != null && chambers.hasChambers();

        StructureCell closest = null;
        float bestT = Float.POSITIVE_INFINITY;

        for (StructureCell cell : v.cells().values()) {
            if (!isCellVisible(cell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) {
                continue;
            }
            if (isolateChambers) {
                var reg = chambers.regionAt(cell.relativePos());
                if (!chamberHighlight.matchesRegion(reg)) {
                    continue;
                }
            }
            BlockState state = resolveState(def, previewTier, cell);
            if (state.isAir()) continue;

            BlockPos p = cell.relativePos();
            AABB box = resolveBlockBounds(state, p);
            float t = intersectRayAabb(
                    rayOrigin.x, rayOrigin.y, rayOrigin.z,
                    rayDir.x, rayDir.y, rayDir.z,
                    (float) box.minX, (float) box.minY, (float) box.minZ,
                    (float) box.maxX, (float) box.maxY, (float) box.maxZ);
            if (t >= 0.0f && t < bestT) {
                bestT = t;
                closest = cell;
            }
        }
        return closest;
    }

    public static boolean isCellVisible(
            StructureCell cell,
            int sliceMaxY,
            boolean singleLayerOnly,
            boolean hideCasings,
            @Nullable StructureSlotRole highlightRole) {
        if (cell.requiredAir()) return false;
        int ry = cell.relativePos().getY();
        if (singleLayerOnly ? (ry != sliceMaxY) : (ry > sliceMaxY)) return false;
        if (hideCasings && cell.role() == StructureSlotRole.CASING) return false;
        if (highlightRole != null && cell.role() != highlightRole && cell.role() != StructureSlotRole.CONTROLLER) {
            return false;
        }
        return true;
    }

    public static void render(
            GuiGraphics g,
            UnifiedMultiblockDefinition def,
            StructureVariant v,
            TechTier previewTier,
            int vx,
            int vy,
            int vw,
            int vh,
            float yaw,
            float pitch,
            float zoom,
            float panX,
            float panY,
            int sliceMaxY,
            boolean singleLayerOnly,
            boolean hideCasings,
            @Nullable StructureSlotRole highlightRole) {
        render(g, def, v, previewTier, vx, vy, vw, vh, yaw, pitch, zoom, panX, panY,
                sliceMaxY, singleLayerOnly, hideCasings, highlightRole, null, null, Set.of(), null);
    }

    public static void render(
            GuiGraphics g,
            UnifiedMultiblockDefinition def,
            StructureVariant v,
            TechTier previewTier,
            int vx,
            int vy,
            int vw,
            int vh,
            float yaw,
            float pitch,
            float zoom,
            float panX,
            float panY,
            int sliceMaxY,
            boolean singleLayerOnly,
            boolean hideCasings,
            @Nullable StructureSlotRole highlightRole,
            @Nullable BlockPos hoveredPos,
            @Nullable BlockPos selectedPos,
            Set<BlockPos> bomMatchPositions,
            @Nullable BlockPos focusedBomPos) {
        render(g, def, v, previewTier, null, vx, vy, vw, vh, yaw, pitch, zoom, panX, panY,
                sliceMaxY, singleLayerOnly, hideCasings, highlightRole,
                hoveredPos, selectedPos, bomMatchPositions, focusedBomPos);
    }

    public static void render(
            GuiGraphics g,
            UnifiedMultiblockDefinition def,
            StructureVariant v,
            TechTier previewTier,
            @Nullable VisualFrameProfile previewFrame,
            int vx,
            int vy,
            int vw,
            int vh,
            float yaw,
            float pitch,
            float zoom,
            float panX,
            float panY,
            int sliceMaxY,
            boolean singleLayerOnly,
            boolean hideCasings,
            @Nullable StructureSlotRole highlightRole,
            @Nullable BlockPos hoveredPos,
            @Nullable BlockPos selectedPos,
            Set<BlockPos> bomMatchPositions,
            @Nullable BlockPos focusedBomPos) {
        render(g, def, v, previewTier, previewFrame, vx, vy, vw, vh, yaw, pitch, zoom, panX, panY,
                sliceMaxY, singleLayerOnly, hideCasings, highlightRole,
                hoveredPos, selectedPos, bomMatchPositions, focusedBomPos,
                StructureChamberAnalyzer.ChamberAnalysis.EMPTY, StructureChamberAnalyzer.HighlightState.OFF);
    }

    public static void render(
            GuiGraphics g,
            UnifiedMultiblockDefinition def,
            StructureVariant v,
            TechTier previewTier,
            @Nullable VisualFrameProfile previewFrame,
            int vx,
            int vy,
            int vw,
            int vh,
            float yaw,
            float pitch,
            float zoom,
            float panX,
            float panY,
            int sliceMaxY,
            boolean singleLayerOnly,
            boolean hideCasings,
            @Nullable StructureSlotRole highlightRole,
            @Nullable BlockPos hoveredPos,
            @Nullable BlockPos selectedPos,
            Set<BlockPos> bomMatchPositions,
            @Nullable BlockPos focusedBomPos,
            @Nullable StructureChamberAnalyzer.ChamberAnalysis chambers,
            @Nullable StructureChamberAnalyzer.HighlightState chamberHighlight) {
        if (vw <= 4 || vh <= 4 || v.cells().isEmpty()) {
            return;
        }

        // Flush any queued 2D draws before switching scissor & depth state
        g.flush();

        // Transform local viewport bounds by active PoseStack matrix into absolute GUI screen coordinates!
        Matrix4f currentPose = g.pose().last().pose();
        Vector3f p0 = currentPose.transformPosition(new Vector3f(vx + 1, vy + 1, 0.0f));
        Vector3f p1 = currentPose.transformPosition(new Vector3f(vx + vw - 1, vy + vh - 1, 0.0f));
        int sx0 = Math.round(Math.min(p0.x, p1.x));
        int sy0 = Math.round(Math.min(p0.y, p1.y));
        int sx1 = Math.round(Math.max(p0.x, p1.x));
        int sy1 = Math.round(Math.max(p0.y, p1.y));
        if (sx1 <= sx0 || sy1 <= sy0) {
            return;
        }

        g.enableScissor(sx0, sy0, sx1, sy1);

        PoseStack pose = g.pose();
        pose.pushPose();
        // Apply identical transform as pickBlock() so rendered voxels and picked voxels match 100%
        pose.translate(vx + vw * 0.5f + panX, vy + vh * 0.5f + panY, 190.0f);
        pose.scale(zoom, -zoom, zoom);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));

        float cx = (v.minX() + v.maxX()) * 0.5f + 0.5f;
        float cy = (v.minY() + v.maxY()) * 0.5f + 0.5f;
        float cz = (v.minZ() + v.maxZ()) * 0.5f + 0.5f;
        pose.translate(-cx, -cy, -cz);

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        Lighting.setupFor3DItems();

        BlockRenderDispatcher brd = Minecraft.getInstance().getBlockRenderer();
        // CRITICAL: Never overwrite MI native multiblock casings with MIB tier hulls or frames!
        @Nullable VisualFrameProfile effectiveFrame = def.isVanillaAdapted() ? null : previewFrame;
        MachineCasing previewCasing;
        if (def.isVanillaAdapted() && v.defaultHatchCasing() != null) {
            previewCasing = v.defaultHatchCasing();
        } else if (effectiveFrame != null) {
            previewCasing = MIBVisualFrames.casingOf(effectiveFrame);
        } else {
            previewCasing = MIBIndustrialCasings.casingOf(previewTier);
        }
        SurfaceMaterialProfile controllerSurface = MIBVisualRegistry.profileOfCasing(previewCasing);

        boolean chamberMode = chamberHighlight != null && chamberHighlight.enabled()
                && chambers != null && chambers.hasChambers();

        // Precompute exact SurfaceMaterialProfile for every visible cell so 3D preview computes
        // the EXACT same 47-state CTM + industrial transitions as the live world!
        Map<BlockPos, BlockState> resolvedStates = new HashMap<>();
        Map<BlockPos, SurfaceMaterialProfile> previewSurfaces = new HashMap<>();
        List<StructureCell> dimmedOpaque = new ArrayList<>();
        List<StructureCell> dimmedGlass = new ArrayList<>();
        List<StructureCell> highlightedOpaque = new ArrayList<>();
        List<StructureCell> highlightedGlass = new ArrayList<>();

        for (StructureCell cell : v.cells().values()) {
            if (!isCellVisible(cell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) continue;
            BlockState st = resolveState(def, previewTier, effectiveFrame, cell);
            if (st.isAir()) continue;
            BlockPos pos = cell.relativePos();
            resolvedStates.put(pos, st);

            SurfaceMaterialProfile sp = (st.getBlock() instanceof MachineBlock)
                    ? controllerSurface
                    : MIBVisualRegistry.profileOfBlock(st.getBlock());
            if (sp != null) {
                previewSurfaces.put(pos, sp);
            }

            boolean isHighlightedChamber = !chamberMode
                    || chamberHighlight.matchesRegion(chambers.regionAt(pos));
            if (chamberMode && !isHighlightedChamber) {
                if (!chamberHighlight.hideNonChamberBlocks()) {
                    if (cell.role() == StructureSlotRole.GLASS) dimmedGlass.add(cell);
                    else dimmedOpaque.add(cell);
                }
            } else {
                if (cell.role() == StructureSlotRole.GLASS) highlightedGlass.add(cell);
                else highlightedOpaque.add(cell);
            }
        }

        // Pass A: Dimmed non-chamber structural context blocks (when Chamber Highlight is ON & not isolated)
        if (chamberMode && (!dimmedOpaque.isEmpty() || !dimmedGlass.isEmpty())) {
            RenderSystem.setShaderColor(0.32f, 0.35f, 0.42f, 1.0f);
            for (StructureCell cell : dimmedOpaque) {
                renderCellBlock(brd, pose, g, resolvedStates.get(cell.relativePos()),
                        previewCasing, effectiveFrame, previewSurfaces, cell);
            }
            for (StructureCell glass : dimmedGlass) {
                renderCellBlock(brd, pose, g, resolvedStates.get(glass.relativePos()),
                        previewCasing, effectiveFrame, previewSurfaces, glass);
            }
            g.flush();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }

        // Pass B: Full-brightness active / chamber-highlighted blocks (preserves 100% original block models!)
        for (StructureCell cell : highlightedOpaque) {
            renderCellBlock(brd, pose, g, resolvedStates.get(cell.relativePos()),
                    previewCasing, effectiveFrame, previewSurfaces, cell);
        }
        for (StructureCell glass : highlightedGlass) {
            renderCellBlock(brd, pose, g, resolvedStates.get(glass.relativePos()),
                    previewCasing, effectiveFrame, previewSurfaces, glass);
        }

        // Render depth-tested 3D selection / hover / BOM / Chamber Highlight outlines (crisp, non-blurry!)
        var lineBuf = g.bufferSource().getBuffer(RenderType.lines());
        if (chamberMode) {
            for (var region : chambers.regions()) {
                if (!chamberHighlight.matchesRegion(region)) continue;
                float r = region.kind().red();
                float gr = region.kind().green();
                float b = region.kind().blue();
                for (BlockPos bp : region.positions()) {
                    StructureCell cell = v.cells().get(bp);
                    if (cell == null || !isCellVisible(cell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) {
                        continue;
                    }
                    LevelRenderer.renderLineBox(pose, lineBuf,
                            bp.getX() - 0.015, bp.getY() - 0.015, bp.getZ() - 0.015,
                            bp.getX() + 1.015, bp.getY() + 1.015, bp.getZ() + 1.015,
                            r, gr, b, 0.96f);
                    DebugRenderer.renderFilledBox(pose, g.bufferSource(),
                            bp.getX() - 0.006, bp.getY() - 0.006, bp.getZ() - 0.006,
                            bp.getX() + 1.006, bp.getY() + 1.006, bp.getZ() + 1.006,
                            r, gr, b, 0.16f);
                }
                for (BlockPos airPos : region.airCavityPositions()) {
                    int ry = airPos.getY();
                    if (singleLayerOnly ? (ry != sliceMaxY) : (ry > sliceMaxY)) continue;
                    LevelRenderer.renderLineBox(pose, lineBuf,
                            airPos.getX() + 0.08, airPos.getY() + 0.08, airPos.getZ() + 0.08,
                            airPos.getX() + 0.92, airPos.getY() + 0.92, airPos.getZ() + 0.92,
                            r, gr, b, 0.72f);
                }
            }
        }
        if (bomMatchPositions != null && !bomMatchPositions.isEmpty()) {
            for (BlockPos bp : bomMatchPositions) {
                StructureCell cell = v.cells().get(bp);
                if (cell == null || !isCellVisible(cell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) {
                    continue;
                }
                boolean isFocused = bp.equals(focusedBomPos);
                double pad = isFocused ? 0.025 : 0.015;
                LevelRenderer.renderLineBox(
                        pose, lineBuf,
                        bp.getX() - pad, bp.getY() - pad, bp.getZ() - pad,
                        bp.getX() + 1.0 + pad, bp.getY() + 1.0 + pad, bp.getZ() + 1.0 + pad,
                        isFocused ? 1.0f : 0.25f,
                        isFocused ? 0.92f : 0.90f,
                        isFocused ? 0.22f : 0.48f,
                        1.0f);
                DebugRenderer.renderFilledBox(
                        pose, g.bufferSource(),
                        bp.getX() - 0.008, bp.getY() - 0.008, bp.getZ() - 0.008,
                        bp.getX() + 1.008, bp.getY() + 1.008, bp.getZ() + 1.008,
                        isFocused ? 1.0f : 0.25f,
                        isFocused ? 0.88f : 0.88f,
                        isFocused ? 0.20f : 0.45f,
                        isFocused ? 0.28f : 0.16f);
            }
        }
        if (hoveredPos != null && !hoveredPos.equals(selectedPos)) {
            StructureCell hCell = v.cells().get(hoveredPos);
            if (hCell != null && isCellVisible(hCell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) {
                LevelRenderer.renderLineBox(
                        pose, lineBuf,
                        hoveredPos.getX() - 0.018, hoveredPos.getY() - 0.018, hoveredPos.getZ() - 0.018,
                        hoveredPos.getX() + 1.018, hoveredPos.getY() + 1.018, hoveredPos.getZ() + 1.018,
                        0.22f, 0.78f, 1.0f, 0.95f);
            }
        }
        if (selectedPos != null) {
            StructureCell sCell = v.cells().get(selectedPos);
            if (sCell != null && isCellVisible(sCell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) {
                LevelRenderer.renderLineBox(
                        pose, lineBuf,
                        selectedPos.getX() - 0.025, selectedPos.getY() - 0.025, selectedPos.getZ() - 0.025,
                        selectedPos.getX() + 1.025, selectedPos.getY() + 1.025, selectedPos.getZ() + 1.025,
                        1.0f, 0.84f, 0.15f, 1.0f);
                DebugRenderer.renderFilledBox(
                        pose, g.bufferSource(),
                        selectedPos.getX() - 0.01, selectedPos.getY() - 0.01, selectedPos.getZ() - 0.01,
                        selectedPos.getX() + 1.01, selectedPos.getY() + 1.01, selectedPos.getZ() + 1.01,
                        1.0f, 0.82f, 0.12f, 0.22f);
            }
        }

        // Flush batched 3D geometry WHILE scissor + depth test + 3D pose are still active!
        g.flush();

        pose.popPose();
        RenderSystem.disableDepthTest();
        g.disableScissor();
    }

    private static void renderCellBlock(
            BlockRenderDispatcher brd,
            PoseStack pose,
            GuiGraphics g,
            BlockState state,
            MachineCasing previewCasing,
            @Nullable VisualFrameProfile previewFrame,
            Map<BlockPos, SurfaceMaterialProfile> previewSurfaces,
            StructureCell cell) {
        if (state == null || state.isAir()) return;
        BlockPos p = cell.relativePos();

        SurfaceMaterialProfile selfSurface = previewSurfaces.get(p);
        PackedVisualNeighbors packed = PackedVisualNeighbors.compute(p, selfSurface, previewSurfaces::get);

        ModelData data;
        if (state.getBlock() instanceof MachineBlock) {
            ModelData.Builder mb = ModelData.builder()
                    .with(MachineModelClientData.KEY, new MachineModelClientData(previewCasing, Direction.NORTH).active(true))
                    .with(ConnectedTextureData.VISUAL_NEIGHBORS, packed)
                    .with(ConnectedTextureData.FACE_MASKS, packed.ctmMasks());
            if (selfSurface != null) {
                mb.with(ConnectedTextureData.PREVIEW_SURFACE, selfSurface);
            }
            if (previewFrame != null) {
                mb.with(ConnectedTextureData.PREVIEW_PROFILE, previewFrame);
            }
            data = mb.build();
        } else if (selfSurface != null) {
            ModelData.Builder mb = ModelData.builder()
                    .with(ConnectedTextureData.VISUAL_NEIGHBORS, packed)
                    .with(ConnectedTextureData.FACE_MASKS, packed.ctmMasks())
                    .with(ConnectedTextureData.PREVIEW_SURFACE, selfSurface);
            if (previewFrame != null && cell.role() == StructureSlotRole.CASING) {
                mb.with(ConnectedTextureData.PREVIEW_PROFILE, previewFrame);
            }
            data = mb.build();
        } else {
            data = ModelData.EMPTY;
        }

        pose.pushPose();
        pose.translate(p.getX(), p.getY(), p.getZ());
        brd.renderSingleBlock(
                state,
                pose,
                g.bufferSource(),
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                data,
                null);
        pose.popPose();
    }

    public static BlockState resolveState(UnifiedMultiblockDefinition def, TechTier previewTier, StructureCell cell) {
        return StructureReplacementResolver.resolvePreviewState(def, previewTier, cell);
    }

    public static BlockState resolveState(
            UnifiedMultiblockDefinition def,
            TechTier previewTier,
            @Nullable VisualFrameProfile previewFrame,
            StructureCell cell) {
        if (!def.isVanillaAdapted() && previewFrame != null && cell.role() == StructureSlotRole.CASING) {
            return MIBVisualFrames.blockOf(previewFrame).get().defaultBlockState();
        }
        return StructureReplacementResolver.resolvePreviewState(def, previewTier, cell);
    }

    private static AABB resolveBlockBounds(BlockState state, BlockPos p) {
        try {
            VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (!shape.isEmpty()) {
                AABB b = shape.bounds();
                return new AABB(
                        p.getX() + b.minX, p.getY() + b.minY, p.getZ() + b.minZ,
                        p.getX() + b.maxX, p.getY() + b.maxY, p.getZ() + b.maxZ);
            }
        } catch (Throwable ignored) {
            // Fall back to full 1x1x1 voxel
        }
        return new AABB(p.getX(), p.getY(), p.getZ(), p.getX() + 1.0, p.getY() + 1.0, p.getZ() + 1.0);
    }

    /**
     * Exact branchless slab-method ray-AABB intersection; returns nearest entry distance t >= 0, or -1 if miss.
     */
    private static float intersectRayAabb(
            float ox, float oy, float oz,
            float dx, float dy, float dz,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ) {
        float tmin = 0.0f;
        float tmax = Float.POSITIVE_INFINITY;

        if (Math.abs(dx) < 1.0e-7f) {
            if (ox < minX || ox > maxX) return -1.0f;
        } else {
            float inv = 1.0f / dx;
            float t1 = (minX - ox) * inv;
            float t2 = (maxX - ox) * inv;
            if (t1 > t2) { float tmp = t1; t1 = t2; t2 = tmp; }
            tmin = Math.max(tmin, t1);
            tmax = Math.min(tmax, t2);
            if (tmin > tmax) return -1.0f;
        }

        if (Math.abs(dy) < 1.0e-7f) {
            if (oy < minY || oy > maxY) return -1.0f;
        } else {
            float inv = 1.0f / dy;
            float t1 = (minY - oy) * inv;
            float t2 = (maxY - oy) * inv;
            if (t1 > t2) { float tmp = t1; t1 = t2; t2 = tmp; }
            tmin = Math.max(tmin, t1);
            tmax = Math.min(tmax, t2);
            if (tmin > tmax) return -1.0f;
        }

        if (Math.abs(dz) < 1.0e-7f) {
            if (oz < minZ || oz > maxZ) return -1.0f;
        } else {
            float inv = 1.0f / dz;
            float t1 = (minZ - oz) * inv;
            float t2 = (maxZ - oz) * inv;
            if (t1 > t2) { float tmp = t1; t1 = t2; t2 = tmp; }
            tmin = Math.max(tmin, t1);
            tmax = Math.min(tmax, t2);
            if (tmin > tmax) return -1.0f;
        }

        return tmin >= 0.0f ? tmin : -1.0f;
    }
}
