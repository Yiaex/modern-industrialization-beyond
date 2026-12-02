package com.mib.modern_industrialization_beyond.client.visual;

import aztech.modern_industrialization.client.util.ModelHelper;
import aztech.modern_industrialization.client.machines.models.MachineBakedModel;
import aztech.modern_industrialization.client.machines.models.UseBlockModelBakedModel;
import aztech.modern_industrialization.machines.models.MachineModelClientData;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.config.MIBClientConfig;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask.Quadrant;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask.TileKind;
import com.mib.modern_industrialization_beyond.visual.MIBVisualRegistry;
import com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipIndex;
import com.mib.modern_industrialization_beyond.visual.PackedVisualNeighbors;
import com.mib.modern_industrialization_beyond.visual.StructureOwnerId;
import com.mib.modern_industrialization_beyond.visual.SurfaceMaterialProfile;
import com.mib.modern_industrialization_beyond.visual.SurfaceMaterialProfile.RenderStrategy;
import com.mib.modern_industrialization_beyond.visual.TransitionGroup;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Unified, thread-safe NeoForge {@link IDynamicBakedModel} powering MIB 0.2.7-alpha's three-layer
 * industrial visual architecture (zero Mixins, zero external CTM dependency, Sodium/Iris safe):
 *
 * 1. {@link RenderStrategy#DEDICATED_5TILE_CTM}: renders dedicated 5-tile CTM artwork for MIB's
 *    4 distinct tier hulls (IV/LuV/ZPM/ST), 6 replaceable Visual Frames, 2 transparent structural
 *    glass blocks, and 2 load-bearing structural frames.
 * 2. {@link RenderStrategy#NATIVE_SPRITE_CTM}: preserves 100% of MI's authentic hull & multiblock
 *    casing textures (all 5 MI tier hulls LV/MV/HV/EV/QT + 15 MI multiblock casings + 6 MI pipes)
 *    using live interior-UV clamped seamless CTM + subtle inner-corner joints (ZERO tier convergence!).
 * 3. {@link RenderStrategy#NATIVE_SPRITE_TRANSITION_ONLY}: preserves original functional module/coil/
 *    core models untouched while adding crisp directional industrial mounting bezels along seams.
 *
 * On ALL 3 strategies, directional symmetric {@link TransitionGroup.Style} edge overlays render at
 * {@code -0.00024f} (strictly in front of base face {@code 0.0f}, strictly behind MI machine functional
 * panels at {@code -0.0005f} and output overlays at {@code -0.0015f}).
 */
public final class ConnectedFrameBakedModel implements IDynamicBakedModel {
    private static final ChunkRenderTypeSet CUTOUT_MIPPED = ChunkRenderTypeSet.of(RenderType.cutoutMipped());
    private static final ResourceLocation INNER_CORNER_JOINT_TEX = MIB.id("block/transitions/inner_corner_joint");
    private static final float DEPTH_INNER_CORNER = -0.00018f;
    private static final float DEPTH_TRANSITION = -0.00024f;
    /**
     * Rivet-free interior UV half-span (3/16 -> pixels 5..8) used by C0-continuous symmetric
     * mirroring on MI native casings so perimeter rivets (px 2 & 13) and MI's diagonal top-left
     * to bottom-right luminance gradient produce ZERO seam discontinuity across connected blocks!
     */
    private static final float NATIVE_INTERIOR_BAND = 3.0f / 16.0f;

    private static final String[] EDGE_NAMES = { "top", "bottom", "left", "right" };

    private record DedicatedKey(String materialId, Direction face, int canonicalCtm, int faceTransitions) {}
    private record NativeCtmKey(ResourceLocation spriteId, Direction face, int canonicalCtm, int faceTransitions) {}
    private record TransitionOnlyKey(Direction face, int faceTransitions) {}

    private static final ConcurrentHashMap<DedicatedKey, List<BakedQuad>> DEDICATED_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<NativeCtmKey, List<BakedQuad>> NATIVE_CTM_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<TransitionOnlyKey, List<BakedQuad>> TRANSITION_CACHE = new ConcurrentHashMap<>();

    private final BakedModel original;
    private final SurfaceMaterialProfile defaultSurface;

    public ConnectedFrameBakedModel(BakedModel original, SurfaceMaterialProfile defaultSurface) {
        this.original = original;
        this.defaultSurface = defaultSurface;
    }

    /**
     * The MI block-entity renderer needs the native model for its active overlays. Chunk and
     * preview rendering must continue to use this wrapper for connected surfaces.
     */
    public BakedModel originalModel() {
        return original;
    }

    public static void clearCache() {
        DEDICATED_CACHE.clear();
        NATIVE_CTM_CACHE.clear();
        TRANSITION_CACHE.clear();
    }

    @Override
    public ModelData getModelData(
            BlockAndTintGetter level,
            BlockPos pos,
            BlockState state,
            ModelData existingData) {
        // Precomputed 3D multiblock preview data passes straight through untouched
        if (existingData.has(ConnectedTextureData.VISUAL_NEIGHBORS)) {
            return existingData;
        }

        // Preserve any base ModelData produced by wrapped models (e.g. MI MachineBakedModel for hatches!)
        ModelData baseData = original.getModelData(level, pos, state, existingData);
        if (baseData.has(ConnectedTextureData.VISUAL_NEIGHBORS)) {
            return baseData;
        }
        SurfaceMaterialProfile self = resolveLiveSelfProfile(level, pos, baseData);
        StructureOwnerId selfOwner = MultiblockOwnershipIndex.ownerAt(level, pos);
        PackedVisualNeighbors packed = PackedVisualNeighbors.compute(
                pos,
                self,
                selfOwner,
                neighborPos -> MIBVisualRegistry.profileAt(level, neighborPos),
                neighborPos -> MultiblockOwnershipIndex.ownerAt(level, neighborPos));

        // CRITICAL: derive from baseData so MachineModelClientData.KEY is always preserved!
        return baseData.derive()
                .with(ConnectedTextureData.VISUAL_NEIGHBORS, packed)
                .with(ConnectedTextureData.FACE_MASKS, packed.ctmMasks())
                .build();
    }

    private SurfaceMaterialProfile resolveLiveSelfProfile(
            BlockAndTintGetter level, BlockPos pos, ModelData existingData) {
        SurfaceMaterialProfile previewSurface = existingData.get(ConnectedTextureData.PREVIEW_SURFACE);
        if (previewSurface != null) {
            return previewSurface;
        }
        VisualFrameProfile previewFrame = existingData.get(ConnectedTextureData.PREVIEW_PROFILE);
        if (previewFrame != null) {
            return MIBVisualRegistry.profileOfVisualFrame(previewFrame);
        }
        MachineModelClientData machineData = existingData.get(MachineModelClientData.KEY);
        if (machineData != null && machineData.casing != null) {
            SurfaceMaterialProfile fromCasing = MIBVisualRegistry.profileOfCasing(machineData.casing);
            if (fromCasing != null) {
                if (level.getBlockEntity(pos) instanceof HatchBlockEntity) {
                    return new SurfaceMaterialProfile(
                            fromCasing.materialId(),
                            fromCasing.renderStrategy(),
                            fromCasing.ctmTextureFolder(),
                            fromCasing.connectionGroup(),
                            TransitionGroup.HATCH_PORT,
                            TransitionGroup.HATCH_PORT.priority(),
                            false);
                }
                return fromCasing;
            }
        }
        return defaultSurface;
    }

    @Override
    public List<BakedQuad> getQuads(
            @Nullable BlockState state,
            @Nullable Direction side,
            RandomSource rand,
            ModelData modelData,
            @Nullable RenderType renderType) {
        if (side == null) {
            return original.getQuads(state, null, rand, modelData, renderType);
        }
        // A machine wrapper only handles optional hatch trim; never replace machine quads
        // (controller face, machine ports or output arrows) with a full casing face.
        if (original instanceof MachineBakedModel machine) {
            var data = modelData.get(MachineModelClientData.KEY);
            var casing = data != null && data.casing != null ? data.casing : machine.getBaseCasing();
            var casingModel = MachineBakedModel.getCasingModel(casing);
            if (casingModel instanceof ConnectedFrameBakedModel
                    || casingModel instanceof UseBlockModelBakedModel imitation
                    && MIBVisualRegistry.profileOfBlock(imitation.getTargetState().getBlock()) != null) {
                return original.getQuads(state, side, rand, modelData, renderType);
            }
            var quads = original.getQuads(state, side, rand, modelData, renderType);
            int transitions = MIBClientConfig.isCrossMaterialTransitionsEnabled()
                    ? resolveNeighbors(modelData).unpackFaceTransitions(side) : 0;
            return transitions == 0 ? quads : appendTransitions(quads, side, transitions);
        }
        SurfaceMaterialProfile activeSurface = resolveActiveSurface(modelData);
        PackedVisualNeighbors neighbors = resolveNeighbors(modelData);
        int canonicalCtm = ConnectedTextureMask.canonicalize(neighbors.unpackCtmFaceMask(side));
        int faceTransitions = MIBClientConfig.isCrossMaterialTransitionsEnabled()
                ? neighbors.unpackFaceTransitions(side)
                : 0;

        return switch (activeSurface.renderStrategy()) {
            case NATIVE_SPRITE_TRANSITION_ONLY -> {
                List<BakedQuad> orig = original.getQuads(state, side, rand, modelData, renderType);
                if (faceTransitions == 0) {
                    yield orig;
                }
                yield appendTransitions(orig, side, faceTransitions);
            }
            case NATIVE_SPRITE_CTM -> {
                List<BakedQuad> orig = original.getQuads(state, side, rand, modelData, renderType);
                if (canonicalCtm == 0) {
                    yield faceTransitions == 0 ? orig : appendTransitions(orig, side, faceTransitions);
                }
                if (!isSingleFullFace(orig, side)) {
                    yield faceTransitions == 0 ? orig : appendTransitions(orig, side, faceTransitions);
                }
                TextureAtlasSprite nativeSprite = orig.getFirst().getSprite();
                if (isMissingSprite(nativeSprite)) {
                    yield faceTransitions == 0 ? orig : appendTransitions(orig, side, faceTransitions);
                }
                NativeCtmKey key = new NativeCtmKey(nativeSprite.contents().name(), side, canonicalCtm, faceTransitions);
                List<BakedQuad> cached = NATIVE_CTM_CACHE.computeIfAbsent(
                        key, k -> bakeNativeSpriteCtmQuads(nativeSprite, side, canonicalCtm, faceTransitions));
                yield cached.isEmpty() ? orig : cached;
            }
            case DEDICATED_5TILE_CTM -> {
                DedicatedKey key = new DedicatedKey(activeSurface.materialId(), side, canonicalCtm, faceTransitions);
                List<BakedQuad> cached = DEDICATED_CACHE.computeIfAbsent(
                        key, k -> bakeDedicatedCtmQuads(activeSurface, side, canonicalCtm, faceTransitions));
                if (cached.isEmpty()) {
                    yield original.getQuads(state, side, rand, modelData, renderType);
                }
                yield cached;
            }
        };
    }

    private static boolean isSingleFullFace(List<BakedQuad> quads, Direction side) {
        if (quads.size() != 1 || quads.getFirst().isTinted() || quads.getFirst().getDirection() != side) return false;
        int[] vertices = quads.getFirst().getVertices();
        int stride = vertices.length / 4;
        int mask = 0;
        int normal = switch (side.getAxis()) { case X -> 0; case Y -> 1; case Z -> 2; };
        float plane = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1f : 0f;
        for (int i = 0; i < 4; i++) {
            float n = Float.intBitsToFloat(vertices[i * stride + normal]);
            float x = Float.intBitsToFloat(vertices[i * stride + (normal + 1) % 3]);
            float y = Float.intBitsToFloat(vertices[i * stride + (normal + 2) % 3]);
            if (Math.abs(n - plane) > 0.0001f || !isUnitEdge(x) || !isUnitEdge(y)) return false;
            mask |= 1 << ((x > 0.5f ? 1 : 0) | (y > 0.5f ? 2 : 0));
        }
        return mask == 0b1111;
    }

    private static boolean isUnitEdge(float coordinate) {
        return Math.abs(coordinate) < 0.0001f || Math.abs(coordinate - 1f) < 0.0001f;
    }

    private SurfaceMaterialProfile resolveActiveSurface(ModelData modelData) {
        SurfaceMaterialProfile surfaceOverride = modelData.get(ConnectedTextureData.PREVIEW_SURFACE);
        if (surfaceOverride != null) {
            return surfaceOverride;
        }
        VisualFrameProfile frameOverride = modelData.get(ConnectedTextureData.PREVIEW_PROFILE);
        if (frameOverride != null) {
            return MIBVisualRegistry.profileOfVisualFrame(frameOverride);
        }
        return defaultSurface;
    }

    private static PackedVisualNeighbors resolveNeighbors(ModelData modelData) {
        PackedVisualNeighbors packed = modelData.get(ConnectedTextureData.VISUAL_NEIGHBORS);
        if (packed != null) {
            return packed;
        }
        Long legacyMask = modelData.get(ConnectedTextureData.FACE_MASKS);
        if (legacyMask != null && legacyMask != 0L) {
            return new PackedVisualNeighbors(legacyMask, 0L, 0);
        }
        return PackedVisualNeighbors.EMPTY;
    }

    private static List<BakedQuad> appendTransitions(List<BakedQuad> baseQuads, Direction side, int faceTransitions) {
        List<BakedQuad> transQuads = TRANSITION_CACHE.computeIfAbsent(
                new TransitionOnlyKey(side, faceTransitions),
                k -> bakeTransitionOverlayQuads(side, faceTransitions));
        if (transQuads.isEmpty()) {
            return baseQuads;
        }
        List<BakedQuad> combined = new ArrayList<>(baseQuads.size() + transQuads.size());
        combined.addAll(baseQuads);
        combined.addAll(transQuads);
        return combined;
    }

    private static List<BakedQuad> bakeDedicatedCtmQuads(
            SurfaceMaterialProfile surface,
            Direction face,
            int canonicalCtm,
            int faceTransitions) {
        Function<ResourceLocation, TextureAtlasSprite> atlas = blockAtlas();
        if (atlas == null) {
            return List.of();
        }
        QuadBakingVertexConsumer vc = new QuadBakingVertexConsumer();
        List<BakedQuad> quads = new ArrayList<>(6);

        if (canonicalCtm == 0) {
            ResourceLocation tex = surface.ctmTexture(TileKind.SINGLE);
            TextureAtlasSprite single = tex != null ? atlas.apply(tex) : null;
            if (isMissingSprite(single)) {
                return List.of();
            }
            quads.add(bakeSubQuad(vc, face, single, 0.0f, 0.0f, 1.0f, 1.0f, 0.0f));
        } else {
            for (Quadrant quadrant : Quadrant.values()) {
                TileKind tile = ConnectedTextureMask.resolveQuadrantTile(canonicalCtm, quadrant);
                ResourceLocation tex = surface.ctmTexture(tile);
                TextureAtlasSprite sprite = tex != null ? atlas.apply(tex) : null;
                if (isMissingSprite(sprite)) {
                    return List.of();
                }
                quads.add(bakeSubQuad(vc, face, sprite,
                        quadrant.left, quadrant.bottom, quadrant.right, quadrant.top, 0.0f));
            }
        }

        if (faceTransitions != 0) {
            quads.addAll(bakeTransitionOverlayQuads(face, faceTransitions));
        }
        return List.copyOf(quads);
    }

    /**
     * Sprite-preserving 47-state CTM for MI native hulls & multiblock casings:
     * keeps 100% of MI's authentic stitched TextureAtlasSprite while remapping connected quadrant
     * outer edges into the seamless metallic interior [2/16 .. 14/16], plus crisp inner-corner joints.
     */
    private static List<BakedQuad> bakeNativeSpriteCtmQuads(
            TextureAtlasSprite nativeSprite,
            Direction face,
            int canonicalCtm,
            int faceTransitions) {
        Function<ResourceLocation, TextureAtlasSprite> atlas = blockAtlas();
        TextureAtlasSprite cornerJoint = atlas != null ? atlas.apply(INNER_CORNER_JOINT_TEX) : null;
        boolean hasCornerJoint = !isMissingSprite(cornerJoint);

        QuadBakingVertexConsumer vc = new QuadBakingVertexConsumer();
        List<BakedQuad> quads = new ArrayList<>(8);

        for (Quadrant quadrant : Quadrant.values()) {
            TileKind tile = ConnectedTextureMask.resolveQuadrantTile(canonicalCtm, quadrant);
            boolean connectH = (tile == TileKind.HORIZONTAL || tile == TileKind.CENTER || tile == TileKind.INNER_CORNER);
            boolean connectV = (tile == TileKind.VERTICAL || tile == TileKind.CENTER || tile == TileKind.INNER_CORNER);
            quads.add(bakeNativeClampedQuadrant(vc, face, nativeSprite, quadrant, connectH, connectV));
            if (tile == TileKind.INNER_CORNER && hasCornerJoint) {
                quads.add(bakeSubQuad(vc, face, cornerJoint,
                        quadrant.left, quadrant.bottom, quadrant.right, quadrant.top, DEPTH_INNER_CORNER));
            }
        }

        if (faceTransitions != 0) {
            quads.addAll(bakeTransitionOverlayQuads(face, faceTransitions));
        }
        return List.copyOf(quads);
    }

    private static List<BakedQuad> bakeTransitionOverlayQuads(Direction face, int faceTransitions) {
        Function<ResourceLocation, TextureAtlasSprite> atlas = blockAtlas();
        if (atlas == null || faceTransitions == 0) {
            return List.of();
        }
        QuadBakingVertexConsumer vc = new QuadBakingVertexConsumer();
        List<BakedQuad> quads = new ArrayList<>(4);
        for (int edge = 0; edge < 4; edge++) {
            TransitionGroup.Style style = PackedVisualNeighbors.edgeStyle(faceTransitions, edge);
            if (style == null) {
                continue;
            }
            TextureAtlasSprite sprite = atlas.apply(style.edgeTexture(EDGE_NAMES[edge]));
            if (!isMissingSprite(sprite)) {
                quads.add(ModelHelper.bakeSprite(vc, face, sprite, DEPTH_TRANSITION));
            }
        }
        return List.copyOf(quads);
    }

    private static BakedQuad bakeNativeClampedQuadrant(
            QuadBakingVertexConsumer vc,
            Direction face,
            TextureAtlasSprite sprite,
            Quadrant q,
            boolean connectH,
            boolean connectV) {
        vc.setTintIndex(-1);
        vc.setDirection(face);
        vc.setSprite(sprite);
        vc.setShade(true);
        vc.setHasAmbientOcclusion(true);

        Vector3f[] verts = new Vector3f[] {
                new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()
        };
        ModelHelper.square(verts, face, q.left, q.bottom, q.right, q.top, 0.0f);
        Vector2f[] rawUvs = ModelHelper.bakeUvs(verts, sprite, face);

        float u0 = sprite.getU0();
        float v0 = sprite.getV0();
        float uSpan = sprite.getU1() - u0;
        float vSpan = sprite.getV1() - v0;
        float bandSlope = 2.0f * NATIVE_INTERIOR_BAND;

        int nx = face.getStepX();
        int ny = face.getStepY();
        int nz = face.getStepZ();

        for (int i = 0; i < 4; i++) {
            float rawNu = uSpan != 0.0f ? (rawUvs[i].x - u0) / uSpan : 0.0f;
            float rawNv = vSpan != 0.0f ? (rawUvs[i].y - v0) / vSpan : 0.0f;

            // Face-agnostic C0-continuous symmetric interior mirror:
            // - Unconnected outer edge (raw=0 or 1): preserves 100% authentic MI bevel & rivets!
            // - Block center (raw=0.5): always evaluates to exact 0.5 -> zero intra-block jump!
            // - Connected outer seam (raw=0 meets raw=1): BOTH evaluate to (0.5 - NATIVE_INTERIOR_BAND)
            //   = pixel 5 (rivet-free brushed metal interior) -> zero seam luminance jump on ALL 6 faces!
            float nu = connectH ? (0.5f - Math.abs(rawNu - 0.5f) * bandSlope) : rawNu;
            float nv = connectV ? (0.5f - Math.abs(rawNv - 0.5f) * bandSlope) : rawNv;

            vc.addVertex(verts[i].x, verts[i].y, verts[i].z)
                    .setColor(255, 255, 255, 255)
                    .setUv(sprite.getU(nu), sprite.getV(nv))
                    .setNormal(nx, ny, nz);
        }
        return vc.bakeQuad();
    }

    private static BakedQuad bakeSubQuad(
            QuadBakingVertexConsumer vc,
            Direction face,
            TextureAtlasSprite sprite,
            float left,
            float bottom,
            float right,
            float top,
            float depth) {
        vc.setTintIndex(-1);
        vc.setDirection(face);
        vc.setSprite(sprite);
        vc.setShade(true);
        vc.setHasAmbientOcclusion(true);

        Vector3f[] verts = new Vector3f[] {
                new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()
        };
        ModelHelper.square(verts, face, left, bottom, right, top, depth);
        Vector2f[] uvs = ModelHelper.bakeUvs(verts, sprite, face);

        int nx = face.getStepX();
        int ny = face.getStepY();
        int nz = face.getStepZ();
        for (int i = 0; i < 4; i++) {
            vc.addVertex(verts[i].x, verts[i].y, verts[i].z)
                    .setColor(255, 255, 255, 255)
                    .setUv(uvs[i].x, uvs[i].y)
                    .setNormal(nx, ny, nz);
        }
        return vc.bakeQuad();
    }

    @Nullable
    private static Function<ResourceLocation, TextureAtlasSprite> blockAtlas() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null ? mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS) : null;
    }

    private static boolean isMissingSprite(@Nullable TextureAtlasSprite sprite) {
        return sprite == null || MissingTextureAtlasSprite.getLocation().equals(sprite.contents().name());
    }

    @Override
    public boolean useAmbientOcclusion() {
        return original.useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return original.isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return original.usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return original.isCustomRenderer();
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return resolveSingleParticleSprite(defaultSurface, original.getParticleIcon());
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        return resolveSingleParticleSprite(resolveActiveSurface(data), original.getParticleIcon(data));
    }

    private static TextureAtlasSprite resolveSingleParticleSprite(
            SurfaceMaterialProfile surface, TextureAtlasSprite fallback) {
        if (surface.renderStrategy() == RenderStrategy.DEDICATED_5TILE_CTM) {
            Function<ResourceLocation, TextureAtlasSprite> atlas = blockAtlas();
            ResourceLocation tex = surface.ctmTexture(TileKind.SINGLE);
            if (atlas != null && tex != null) {
                TextureAtlasSprite sprite = atlas.apply(tex);
                if (!isMissingSprite(sprite)) {
                    return sprite;
                }
            }
        }
        return fallback;
    }

    @Override
    public ItemTransforms getTransforms() {
        return original.getTransforms();
    }

    @Override
    public ItemOverrides getOverrides() {
        return original.getOverrides();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        if (defaultSurface.translucentOrCutout()) {
            return original.getRenderTypes(state, rand, data);
        }
        // CUTOUT_MIPPED ensures transparent transition & inner-corner pixels discard alpha=0 cleanly
        // with full mipmaps, AO, depth-write, and Sodium/Iris compatibility (matching MI MachineBakedModel!)
        return CUTOUT_MIPPED;
    }
}
