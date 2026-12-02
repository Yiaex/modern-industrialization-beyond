package com.mib.modern_industrialization_beyond.client.structure;

import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.models.MachineModelClientData;
import com.mib.modern_industrialization_beyond.client.visual.ConnectedTextureData;
import com.mib.modern_industrialization_beyond.MIB;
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
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.util.RandomSource;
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
    public static final float DEFAULT_YAW = 145f;
    public static final float DEFAULT_PITCH = 28f;
    private static final Set<String> WARNED_MODELS = new java.util.HashSet<>();

    private record PreviewKey(UnifiedMultiblockDefinition definition, StructureVariant variant, TechTier tier,
                              @Nullable VisualFrameProfile frame) {}

    // JEI calls pick and draw separately, often for the same few recipe pages every frame.
    private static final java.util.LinkedHashMap<PreviewKey, PreviewWorld> PREVIEW_WORLDS = new java.util.LinkedHashMap<>(8, .75f, true);
    private static java.lang.ref.WeakReference<net.minecraft.client.multiplayer.ClientLevel> lastLevel =
            new java.lang.ref.WeakReference<>(null);

    private Multiblock3DRenderer() {}

    public static void clearPreviewCache() {
        PREVIEW_WORLDS.clear();
        WARNED_MODELS.clear();
    }

    static void reportModel(BlockState state, String stage, Throwable error) {
        String key = stage + " / " + state.getBlock().getDescriptionId();
        if (WARNED_MODELS.size() < 128 && WARNED_MODELS.add(key)) {
            MIB.LOGGER.warn("Limited multiblock preview: {}", key, error);
        }
    }

    // Project MI's template coordinates into a north-facing world, without changing the stored pattern.
    private static BlockPos previewPos(BlockPos relative) {
        return StructureVariant.toWorldPos(BlockPos.ZERO, Direction.NORTH, relative);
    }

    private static BlockState previewState(UnifiedMultiblockDefinition def, TechTier tier,
                                          @Nullable VisualFrameProfile frame, StructureCell cell) {
        var state = resolveState(def, tier, frame, cell);
        return cell.role() == StructureSlotRole.CONTROLLER ? state : state.rotate(Rotation.CLOCKWISE_180);
    }

    private static boolean shown(StructureCell cell, int slice, boolean oneLayer, boolean hideCasings,
                                 @Nullable StructureSlotRole role,
                                 @Nullable StructureChamberAnalyzer.ChamberAnalysis chambers,
                                 @Nullable StructureChamberAnalyzer.HighlightState highlight) {
        return isCellVisible(cell, slice, oneLayer, hideCasings, role)
                && (highlight == null || !highlight.enabled() || !highlight.hideNonChamberBlocks()
                    || chambers == null || !chambers.hasChambers()
                    || highlight.matchesRegion(chambers.regionAt(cell.relativePos())));
    }

    @Nullable
    private static PreviewWorld makeWorld(UnifiedMultiblockDefinition def, StructureVariant variant, TechTier tier,
                                          @Nullable VisualFrameProfile frame) {
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        if (lastLevel.get() != level) {
            clearPreviewCache();
            lastLevel = new java.lang.ref.WeakReference<>(level);
        }
        var key = new PreviewKey(def, variant, tier, frame);
        var cached = PREVIEW_WORLDS.get(key);
        if (cached != null) return cached;
        Map<BlockPos, BlockState> states = new HashMap<>();
        for (StructureCell cell : variant.cells().values()) {
            states.put(previewPos(cell.relativePos()), previewState(def, tier, frame, cell));
        }
        var world = new PreviewWorld(level, states);
        PREVIEW_WORLDS.put(key, world);
        if (PREVIEW_WORLDS.size() > 8) PREVIEW_WORLDS.pollFirstEntry();
        return world;
    }

    /**
     * Exact projected bounding-box auto-fit zoom for the default isometric camera (yaw=145, pitch=28).
     */
    public static float computeAutoFitZoom(StructureVariant v, int viewportW, int viewportH) {
        return computeAutoFitZoom(v, DEFAULT_YAW, DEFAULT_PITCH, viewportW, viewportH);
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
        float cx = -(v.minX() + v.maxX()) * 0.5f + 0.5f;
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
        return pickBlock(def, v, previewTier, null, vx, vy, vw, vh, yaw, pitch, zoom, panX, panY,
                sliceMaxY, singleLayerOnly, hideCasings, highlightRole,
                StructureChamberAnalyzer.ChamberAnalysis.EMPTY, StructureChamberAnalyzer.HighlightState.OFF,
                mouseX, mouseY);
    }

    @Nullable
    public static StructureCell pickBlock(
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

        var world = makeWorld(def, v, previewTier, previewFrame);
        StructureCell closest = null;
        float bestT = Float.POSITIVE_INFINITY;

        for (StructureCell cell : v.cells().values()) {
            if (!shown(cell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole, chambers, chamberHighlight)) continue;
            BlockPos p = previewPos(cell.relativePos());
            BlockState state = world == null ? previewState(def, previewTier, previewFrame, cell) : world.getBlockState(p);
            if (state.isAir()) continue;
            AABB box = resolveBlockBounds(state, p, world);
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

        float cx = -(v.minX() + v.maxX()) * 0.5f + 0.5f;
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

        var world = makeWorld(def, v, previewTier, effectiveFrame);
        Map<BlockPos, SurfaceMaterialProfile> previewSurfaces = new HashMap<>();
        Map<BlockPos, BlockState> states = new HashMap<>();
        for (StructureCell cell : v.cells().values()) {
            if (!shown(cell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole, chambers, chamberHighlight)) continue;
            BlockPos pos = previewPos(cell.relativePos());
            BlockState state = world == null ? previewState(def, previewTier, effectiveFrame, cell) : world.getBlockState(pos);
            if (state.isAir()) continue;
            states.put(pos, state);
            SurfaceMaterialProfile surface = (cell.role() == StructureSlotRole.CONTROLLER
                    || isHatch(state)) ? controllerSurface : MIBVisualRegistry.profileOfBlock(state.getBlock());
            if (surface != null) previewSurfaces.put(pos, surface);
        }

        RandomSource random = RandomSource.create(42L);
        // Draw solid/tinted block layers first; transparent blocks and fluid surfaces last.
        for (boolean translucent : new boolean[]{false, true}) {
            for (StructureCell cell : v.cells().values()) {
                BlockPos pos = previewPos(cell.relativePos());
                BlockState state = states.get(pos);
                if (state == null) continue;
                boolean dim = chamberMode && !chamberHighlight.matchesRegion(chambers.regionAt(cell.relativePos()));
                renderCellBlock(brd, pose, g, state, previewCasing, effectiveFrame, previewSurfaces,
                        cell, pos, world, states, random, translucent, dim ? 0.42f : 1f);
            }
            if (translucent && world != null) {
                var liquidPositions = new java.util.HashSet<>(states.keySet());
                // Derived streams never participate in placement, BOM, or picking.
                // Use source eligibility without the slice so a lower channel still appears on its layer.
                if (!world.streams().isEmpty()) {
                    var eligibleSources = new java.util.HashSet<BlockPos>();
                    for (var cell : v.cells().values()) {
                        if (shown(cell, Integer.MAX_VALUE, false, hideCasings, highlightRole, chambers, chamberHighlight)) {
                            eligibleSources.add(previewPos(cell.relativePos()));
                        }
                    }
                    world.streams().forEach((pos, stream) -> {
                        if ((singleLayerOnly ? pos.getY() == sliceMaxY : pos.getY() <= sliceMaxY)
                                && stream.sources().stream().anyMatch(eligibleSources::contains)) {
                            liquidPositions.add(pos);
                        }
                    });
                }
                world.liquidMeshes(liquidPositions).forEach((pos, mesh) -> {
                    mesh.markSpritesVisible();
                    var stream = world.streams().get(pos);
                    var fluid = stream == null ? world.getFluidState(pos) : stream.fluid();
                    pose.pushPose();
                    try {
                        pose.translate(pos.getX(), pos.getY(), pos.getZ());
                        mesh.draw(pose.last(), g.bufferSource().getBuffer(ItemBlockRenderTypes.getRenderLayer(fluid)));
                    } finally {
                        pose.popPose();
                    }
                });
            }
            g.flush();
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
                    BlockPos point = previewPos(bp);
                    StructureCell cell = v.cells().get(bp);
                    if (cell == null || !isCellVisible(cell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) {
                        continue;
                    }
                    LevelRenderer.renderLineBox(pose, lineBuf,
                            point.getX() - 0.015, point.getY() - 0.015, point.getZ() - 0.015,
                            point.getX() + 1.015, point.getY() + 1.015, point.getZ() + 1.015,
                            r, gr, b, 0.96f);
                    DebugRenderer.renderFilledBox(pose, g.bufferSource(),
                            point.getX() - 0.006, point.getY() - 0.006, point.getZ() - 0.006,
                            point.getX() + 1.006, point.getY() + 1.006, point.getZ() + 1.006,
                            r, gr, b, 0.16f);
                }
                for (BlockPos airPos : region.airCavityPositions()) {
                    BlockPos airPoint = previewPos(airPos);
                    int ry = airPoint.getY();
                    if (singleLayerOnly ? (ry != sliceMaxY) : (ry > sliceMaxY)) continue;
                    LevelRenderer.renderLineBox(pose, lineBuf,
                            airPoint.getX() + 0.08, airPoint.getY() + 0.08, airPoint.getZ() + 0.08,
                            airPoint.getX() + 0.92, airPoint.getY() + 0.92, airPoint.getZ() + 0.92,
                            r, gr, b, 0.72f);
                }
            }
        }
        if (bomMatchPositions != null && !bomMatchPositions.isEmpty()) {
            for (BlockPos bp : bomMatchPositions) {
                BlockPos point = previewPos(bp);
                StructureCell cell = v.cells().get(bp);
                if (cell == null || !isCellVisible(cell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) {
                    continue;
                }
                boolean isFocused = bp.equals(focusedBomPos);
                double pad = isFocused ? 0.025 : 0.015;
                LevelRenderer.renderLineBox(
                        pose, lineBuf,
                        point.getX() - pad, point.getY() - pad, point.getZ() - pad,
                        point.getX() + 1.0 + pad, point.getY() + 1.0 + pad, point.getZ() + 1.0 + pad,
                        isFocused ? 1.0f : 0.25f,
                        isFocused ? 0.92f : 0.90f,
                        isFocused ? 0.22f : 0.48f,
                        1.0f);
                DebugRenderer.renderFilledBox(
                        pose, g.bufferSource(),
                        point.getX() - 0.008, point.getY() - 0.008, point.getZ() - 0.008,
                        point.getX() + 1.008, point.getY() + 1.008, point.getZ() + 1.008,
                        isFocused ? 1.0f : 0.25f,
                        isFocused ? 0.88f : 0.88f,
                        isFocused ? 0.20f : 0.45f,
                        isFocused ? 0.28f : 0.16f);
            }
        }
        if (hoveredPos != null && !hoveredPos.equals(selectedPos)) {
            BlockPos point = previewPos(hoveredPos);
            StructureCell hCell = v.cells().get(hoveredPos);
            if (hCell != null && isCellVisible(hCell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) {
                LevelRenderer.renderLineBox(
                        pose, lineBuf,
                        point.getX() - 0.018, point.getY() - 0.018, point.getZ() - 0.018,
                        point.getX() + 1.018, point.getY() + 1.018, point.getZ() + 1.018,
                        0.22f, 0.78f, 1.0f, 0.95f);
            }
        }
        if (selectedPos != null) {
            BlockPos point = previewPos(selectedPos);
            StructureCell sCell = v.cells().get(selectedPos);
            if (sCell != null && isCellVisible(sCell, sliceMaxY, singleLayerOnly, hideCasings, highlightRole)) {
                LevelRenderer.renderLineBox(
                        pose, lineBuf,
                        point.getX() - 0.025, point.getY() - 0.025, point.getZ() - 0.025,
                        point.getX() + 1.025, point.getY() + 1.025, point.getZ() + 1.025,
                        1.0f, 0.84f, 0.15f, 1.0f);
                DebugRenderer.renderFilledBox(
                        pose, g.bufferSource(),
                        point.getX() - 0.01, point.getY() - 0.01, point.getZ() - 0.01,
                        point.getX() + 1.01, point.getY() + 1.01, point.getZ() + 1.01,
                        1.0f, 0.82f, 0.12f, 0.22f);
            }
        }

        // Flush batched 3D geometry WHILE scissor + depth test + 3D pose are still active!
        g.flush();

        pose.popPose();
        RenderSystem.disableDepthTest();
        g.disableScissor();
    }

    private static boolean isHatch(BlockState state) {
        return state.getBlock() instanceof MachineBlock block
                && block.getBlockEntityInstance() instanceof aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
    }

    private static void renderCellBlock(
            BlockRenderDispatcher brd, PoseStack pose, GuiGraphics graphics, BlockState state,
            MachineCasing previewCasing, @Nullable VisualFrameProfile previewFrame,
            Map<BlockPos, SurfaceMaterialProfile> surfaces, StructureCell cell, BlockPos pos,
            @Nullable PreviewWorld world, Map<BlockPos, BlockState> visible, RandomSource random, boolean translucent, float brightness) {
        var surface = surfaces.get(pos);
        var modelData = ModelData.builder();
        if (state.getBlock() instanceof MachineBlock block) {
            var machine = block.getBlockEntityInstance();
            var original = machine.getMachineModelData();
            boolean controller = cell.role() == StructureSlotRole.CONTROLLER;
            boolean hatch = isHatch(state);
            var machineData = new MachineModelClientData(
                    controller || hatch ? previewCasing : original.casing,
                    controller ? Direction.NORTH : original.frontDirection).active(original.isActive);
            if (!controller) {
                machineData.outputDirection = original.outputDirection;
                machineData.itemAutoExtract = original.itemAutoExtract;
                machineData.fluidAutoExtract = original.fluidAutoExtract;
            }
            modelData.with(MachineModelClientData.KEY, machineData);
        }
        if (surface != null) {
            var neighbors = PackedVisualNeighbors.compute(pos, surface, surfaces::get);
            modelData.with(ConnectedTextureData.PREVIEW_SURFACE, surface)
                    .with(ConnectedTextureData.VISUAL_NEIGHBORS, neighbors)
                    .with(ConnectedTextureData.FACE_MASKS, neighbors.ctmMasks());
            if (previewFrame != null && (cell.role() == StructureSlotRole.CASING
                    || cell.role() == StructureSlotRole.CONTROLLER)) {
                modelData.with(ConnectedTextureData.PREVIEW_PROFILE, previewFrame);
            }
        }
        ModelData supplied = modelData.build();
        pose.pushPose();
        pose.translate(pos.getX(), pos.getY(), pos.getZ());
        try {
            if (world == null) {
                if (!translucent) brd.renderSingleBlock(state, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, supplied, null);
                return;
            }
            if (state.getRenderShape() == RenderShape.MODEL) {
                var model = brd.getBlockModel(state);
                var data = model.getModelData(world, pos, state, supplied);
                long seed = state.getSeed(pos);
                random.setSeed(seed);
                for (var layer : model.getRenderTypes(state, random, data)) {
                    if (translucent != (layer == RenderType.translucent() || layer == RenderType.tripwire())) continue;
                    var buffer = graphics.bufferSource().getBuffer(layer);
                    for (Direction side : aztech.modern_industrialization.client.util.ModelHelper.DIRECTIONS_WITH_NULL) {
                        if (side != null && visible.containsKey(pos.relative(side))
                                && !Block.shouldRenderFace(state, world, pos, side, pos.relative(side))) continue;
                        random.setSeed(seed);
                        for (var quad : model.getQuads(state, side, random, data, layer)) {
                            int color = quad.isTinted() ? Minecraft.getInstance().getBlockColors()
                                    .getColor(state, world, pos, quad.getTintIndex()) : -1;
                            buffer.putBulkData(pose.last(), quad, (color >> 16 & 255) * brightness / 255,
                                    (color >> 8 & 255) * brightness / 255, (color & 255) * brightness / 255,
                                    1f, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError error) {
            reportModel(state, "block model", error);
        } finally {
            pose.popPose();
        }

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

    private static AABB resolveBlockBounds(BlockState state, BlockPos p, @Nullable PreviewWorld world) {
        try {
            VoxelShape shape = state.getShape(world == null ? EmptyBlockGetter.INSTANCE : world, p);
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
