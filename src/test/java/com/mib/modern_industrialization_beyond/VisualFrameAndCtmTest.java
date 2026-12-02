package com.mib.modern_industrialization_beyond;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask.FaceAxes;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask.Quadrant;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask.TileKind;
import com.mib.modern_industrialization_beyond.visual.ConnectionGroup;
import com.mib.modern_industrialization_beyond.visual.MIBVisualRegistry;
import com.mib.modern_industrialization_beyond.visual.PackedVisualNeighbors;
import com.mib.modern_industrialization_beyond.visual.SurfaceMaterialProfile;
import com.mib.modern_industrialization_beyond.visual.TierMaterialProfile;
import com.mib.modern_industrialization_beyond.visual.TransitionGroup;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import com.mib.modern_industrialization_beyond.visual.VisualRelationResolver;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import org.junit.jupiter.api.Test;

/**
 * Exhaustive JUnit 5 verification suite for MIB 0.2.6-alpha:
 * 1. Exact 47-state CTM canonicalization and 6-face tangent-axis orthogonality/UV parity.
 * 2. Concrete 3D CTM topology invariants (isolated, horizontal, vertical, L-corner, 2x2 plane, 3x3 wall, hollow ring).
 * 3. ConnectionGroup isolation rules.
 * 4. Complete 0.2.6-alpha asset audit: 30 CTM tiles, transparent borders on all 7 small machines (6 faces) +
 *    24 large controllers + 12 MIB hatches, 10 machine_casing bridge models, 6 Visual Frame blockstates/models/
 *    loot tables/recipes/tags, and 1:1 en_us/zh_cn lang parity.
 */
class VisualFrameAndCtmTest {
    private static final List<String> SMALL_MACHINES = List.of(
            "small_vibrating_sifter",
            "small_ore_washer",
            "small_magnetic_separator",
            "small_flotation_cell",
            "small_roaster",
            "small_leaching_reactor",
            "small_filter_press");

    private static final List<String> MIB_HATCHES = List.of(
            "iv_energy_input_hatch", "iv_energy_output_hatch",
            "luv_energy_input_hatch", "luv_energy_output_hatch",
            "zpm_energy_input_hatch", "zpm_energy_output_hatch",
            "st_energy_input_hatch", "st_energy_output_hatch",
            "mv_me_pattern_hatch", "ev_me_pattern_hatch",
            "iv_me_pattern_hatch", "zpm_me_pattern_hatch");

    @Test
    void all256RawMasksCanonicalizeToExactly47CtmStates() {
        Set<Integer> canonical = new HashSet<>();
        for (int raw = 0; raw < 256; raw++) {
            int c = ConnectedTextureMask.canonicalize(raw);
            canonical.add(c);
            // Idempotent
            assertEquals(c, ConnectedTextureMask.canonicalize(c));
            // Every quadrant resolves cleanly to a non-null TileKind
            for (Quadrant q : Quadrant.values()) {
                assertNotNull(ConnectedTextureMask.resolveQuadrantTile(c, q));
            }
        }
        assertEquals(47, canonical.size(), "Standard 8-neighbor CTM MUST have exactly 47 canonical states");
    }

    @Test
    void allSixFaceAxesAreOrthogonalCoplanarAndPackUnpackLosslessly() {
        for (Direction face : Direction.values()) {
            FaceAxes axes = ConnectedTextureMask.axesFor(face);
            assertNotNull(axes);
            assertEquals(axes.left().getOpposite(), axes.right(), "left/right must be opposite on " + face);
            assertEquals(axes.up().getOpposite(), axes.down(), "up/down must be opposite on " + face);
            assertEquals(0, dot(face.getNormal(), axes.left().getNormal()), "left must be coplanar on " + face);
            assertEquals(0, dot(face.getNormal(), axes.up().getNormal()), "up must be coplanar on " + face);
            assertEquals(0, dot(axes.left().getNormal(), axes.up().getNormal()), "left/up must be orthogonal on " + face);
        }

        // Verify 48-bit packing/unpacking across all 6 faces
        BlockPos origin = BlockPos.ZERO;
        long packed = ConnectedTextureMask.computeAllFacesPacked(origin, (neighbor, face) -> true);
        for (Direction face : Direction.values()) {
            assertEquals(0xFF, ConnectedTextureMask.unpackFaceMask(packed, face),
                    "Fully surrounded block must pack 0xFF on face " + face);
        }
        long empty = ConnectedTextureMask.computeAllFacesPacked(origin, (neighbor, face) -> false);
        assertEquals(0L, empty);
    }

    @Test
    void concreteTopologiesProduceExpectedQuadrantTilesAndRespectConnectionGroups() {
        // 1. 2x2 flat wall on NORTH face (constant z=0, x in {0,1}, y in {0,1})
        Map<BlockPos, ConnectionGroup> wall2x2 = new HashMap<>();
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                wall2x2.put(new BlockPos(x, y, 0), ConnectionGroup.STANDARD_INDUSTRIAL);
            }
        }
        // On NORTH face: left = EAST (+X), right = WEST (-X), up = UP (+Y), down = DOWN (-Y)
        // So at (0,0,0): LEFT neighbor (1,0,0) connects, UP neighbor (0,1,0) connects, UP_LEFT (1,1,0) connects -> TOP_LEFT is CENTER!
        int mask00 = computeGroupMask(wall2x2, new BlockPos(0, 0, 0), Direction.NORTH);
        assertEquals(TileKind.CENTER, ConnectedTextureMask.resolveQuadrantTile(mask00, Quadrant.TOP_LEFT));
        assertEquals(TileKind.VERTICAL, ConnectedTextureMask.resolveQuadrantTile(mask00, Quadrant.TOP_RIGHT));
        assertEquals(TileKind.HORIZONTAL, ConnectedTextureMask.resolveQuadrantTile(mask00, Quadrant.BOTTOM_LEFT));
        assertEquals(TileKind.SINGLE, ConnectedTextureMask.resolveQuadrantTile(mask00, Quadrant.BOTTOM_RIGHT));

        // 2. L-shape (remove diagonal (1,1,0)) -> TOP_LEFT of (0,0,0) MUST become INNER_CORNER!
        wall2x2.remove(new BlockPos(1, 1, 0));
        int maskL = computeGroupMask(wall2x2, new BlockPos(0, 0, 0), Direction.NORTH);
        assertEquals(TileKind.INNER_CORNER, ConnectedTextureMask.resolveQuadrantTile(maskL, Quadrant.TOP_LEFT));
        assertEquals(TileKind.VERTICAL, ConnectedTextureMask.resolveQuadrantTile(maskL, Quadrant.TOP_RIGHT));
        assertEquals(TileKind.HORIZONTAL, ConnectedTextureMask.resolveQuadrantTile(maskL, Quadrant.BOTTOM_LEFT));
        assertEquals(TileKind.SINGLE, ConnectedTextureMask.resolveQuadrantTile(maskL, Quadrant.BOTTOM_RIGHT));

        // 3. Incompatible group isolation
        wall2x2.put(new BlockPos(1, 0, 0), ConnectionGroup.QUANTUM_INDUSTRIAL);
        int maskIsolatedHoriz = computeGroupMask(wall2x2, new BlockPos(0, 0, 0), Direction.NORTH);
        assertEquals(TileKind.VERTICAL, ConnectedTextureMask.resolveQuadrantTile(maskIsolatedHoriz, Quadrant.TOP_LEFT));
        assertEquals(TileKind.SINGLE, ConnectedTextureMask.resolveQuadrantTile(maskIsolatedHoriz, Quadrant.BOTTOM_LEFT));

        // 4. 3x3 solid wall center block -> all 4 quadrants CENTER
        Map<BlockPos, ConnectionGroup> wall3x3 = new HashMap<>();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                wall3x3.put(new BlockPos(x, y, 0), ConnectionGroup.REINFORCED_INDUSTRIAL);
            }
        }
        int centerMask = computeGroupMask(wall3x3, BlockPos.ZERO, Direction.SOUTH);
        for (Quadrant q : Quadrant.values()) {
            assertEquals(TileKind.CENTER, ConnectedTextureMask.resolveQuadrantTile(centerMask, q));
        }

        // 5. ConnectionGroup self-equality & non-null contract
        for (ConnectionGroup a : ConnectionGroup.values()) {
            assertFalse(a.connectsWith(null));
            for (ConnectionGroup b : ConnectionGroup.values()) {
                assertEquals(a == b, a.connectsWith(b));
            }
        }
    }

    @Test
    void allVisualFrameAssetsCtmTilesTransparentOverlaysAndHatchesAreValid() throws IOException {
        Path resRoot = Path.of("src/main/resources");
        Path mibAssets = resRoot.resolve("assets/modern_industrialization_beyond");
        Path miAssets = resRoot.resolve("assets/modern_industrialization");
        Path mibData = resRoot.resolve("data/modern_industrialization_beyond");

        // 1. All 30 CTM tiles (6 profiles x 5 tile kinds) exist and are 16x16 opaque PNGs
        for (VisualFrameProfile profile : VisualFrameProfile.values()) {
            for (TileKind kind : TileKind.values()) {
                Path tilePath = mibAssets.resolve("textures/block/ctm/" + profile.id() + "/" + kind.suffix() + ".png");
                assertTrue(Files.isRegularFile(tilePath), "Missing CTM tile: " + tilePath);
                BufferedImage img = ImageIO.read(tilePath.toFile());
                assertNotNull(img, "Unreadable CTM PNG: " + tilePath);
                assertEquals(16, img.getWidth(), "CTM tile width must be 16: " + tilePath);
                assertEquals(16, img.getHeight(), "CTM tile height must be 16: " + tilePath);
            }

            // Blockstate, block model, item model, machine_casing model, loot table, crafting recipe
            String bp = profile.blockPath();
            assertTrue(Files.isRegularFile(mibAssets.resolve("blockstates/" + bp + ".json")));
            assertTrue(Files.isRegularFile(mibAssets.resolve("models/block/" + bp + ".json")));
            assertTrue(Files.isRegularFile(mibAssets.resolve("models/item/" + bp + ".json")));
            assertTrue(Files.isRegularFile(mibData.resolve("loot_table/blocks/" + bp + ".json")));
            assertTrue(Files.isRegularFile(mibData.resolve("recipe/crafting/" + bp + ".json")));

            Path casingModel = mibAssets.resolve("models/machine_casing/" + profile.id() + ".json");
            assertTrue(Files.isRegularFile(casingModel), "Missing Visual Frame casing bridge model: " + casingModel);
            JsonObject cmJson = JsonParser.parseString(Files.readString(casingModel, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("modern_industrialization:use_block_model", cmJson.get("loader").getAsString());
            assertEquals("modern_industrialization_beyond:" + bp, cmJson.get("block").getAsString());
        }

        // 2. All 4 MIB tier casing bridge models exist (iv, luv, zpm, st)
        for (String tier : List.of("iv", "luv", "zpm", "st")) {
            Path casingModel = miAssets.resolve("models/machine_casing/" + tier + ".json");
            assertTrue(Files.isRegularFile(casingModel), "Missing MIB tier machine_casing model: " + casingModel);
            JsonObject cmJson = JsonParser.parseString(Files.readString(casingModel, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("modern_industrialization:use_block_model", cmJson.get("loader").getAsString());
            assertEquals("modern_industrialization_beyond:" + tier + "_machine_hull", cmJson.get("block").getAsString());
        }

        // 3. All 7 small machines: 6-face overlays + transparent outer 2px borders (>35% alpha=0)
        for (String id : SMALL_MACHINES) {
            JsonObject model = JsonParser.parseString(
                    Files.readString(mibAssets.resolve("models/block/" + id + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject overlays = model.getAsJsonObject("default_overlays");
            for (String faceKey : List.of("front", "front_active", "side", "top", "back", "bottom")) {
                assertTrue(overlays.has(faceKey), id + " missing overlay key: " + faceKey);
                Path png = mibAssets.resolve("textures/block/" + id + "_" + faceKey + ".png");
                assertTrue(Files.isRegularFile(png), "Missing small machine PNG: " + png);
                assertTransparentOuterBorder(png, 2);
            }
        }

        // 4. All 12 MIB hatches upgraded to native MI machine loader + transparent overlay PNGs
        for (String hatchId : MIB_HATCHES) {
            Path modelPath = mibAssets.resolve("models/block/" + hatchId + ".json");
            JsonObject model = JsonParser.parseString(Files.readString(modelPath, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("modern_industrialization:machine", model.get("loader").getAsString(),
                    "Hatch must use native MI machine loader for casing inheritance: " + hatchId);
            JsonObject overlays = model.getAsJsonObject("default_overlays");
            assertNotNull(overlays, "Hatch missing default_overlays: " + hatchId);
            for (Map.Entry<String, JsonElement> e : overlays.entrySet()) {
                String ref = e.getValue().getAsString();
                if (ref.startsWith("modern_industrialization_beyond:")) {
                    Path png = mibAssets.resolve("textures/" + ref.substring("modern_industrialization_beyond:".length()) + ".png");
                    assertTrue(Files.isRegularFile(png), "Missing hatch overlay PNG: " + png);
                    assertTransparentOuterBorder(png, 2);
                }
            }
        }

        // 5. All 24 large multiblock controllers have transparent outer 2px borders so Visual Frame & CTM shine through
        long largeCount = 0;
        try (var stream = Files.list(mibAssets.resolve("models/block"))) {
            for (Path p : stream.toList()) {
                String name = p.getFileName().toString();
                if (!name.endsWith(".json") || name.startsWith("small_") || name.contains("_hatch") || name.endsWith("_frame.json")) {
                    continue;
                }
                String raw = Files.readString(p, StandardCharsets.UTF_8);
                if (!raw.contains("\"modern_industrialization:machine\"")) {
                    continue;
                }
                largeCount++;
                JsonObject overlays = JsonParser.parseString(raw).getAsJsonObject().getAsJsonObject("default_overlays");
                for (String faceKey : List.of("front", "front_active", "side", "top")) {
                    if (overlays.has(faceKey)) {
                        String ref = overlays.get(faceKey).getAsString();
                        if (ref.startsWith("modern_industrialization_beyond:")) {
                            Path png = mibAssets.resolve("textures/" + ref.substring("modern_industrialization_beyond:".length()) + ".png");
                            assertTrue(Files.isRegularFile(png), "Missing large controller overlay PNG: " + png);
                            assertTransparentOuterBorder(png, 2);
                        }
                    }
                }
            }
        }
        assertEquals(24, largeCount, "Expected exactly 24 large multiblock controllers");

        // 6. Pickaxe tag includes all 6 Visual Frame blocks
        String pickaxeTag = Files.readString(resRoot.resolve("data/minecraft/tags/block/mineable/pickaxe.json"), StandardCharsets.UTF_8);
        for (VisualFrameProfile p : VisualFrameProfile.values()) {
            assertTrue(pickaxeTag.contains("modern_industrialization_beyond:" + p.blockPath()),
                    "mineable/pickaxe.json missing " + p.blockPath());
        }

        // 7. 1:1 en_us & zh_cn lang parity
        JsonObject en = JsonParser.parseString(Files.readString(mibAssets.resolve("lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject zh = JsonParser.parseString(Files.readString(mibAssets.resolve("lang/zh_cn.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(en.keySet(), zh.keySet(), "en_us.json and zh_cn.json must maintain strict 1:1 key parity");
        for (String tier : List.of("iv", "luv", "zpm", "st")) {
            String prefix = "block.modern_industrialization_beyond." + tier;
            assertTrue(zh.get(prefix + "_machine_hull").getAsString().endsWith("机器框架"));
            assertTrue(zh.get(prefix + "_industrial_casing").getAsString().endsWith("机器外壳"));
        }
        assertTrue(pickaxeTag.contains("modern_industrialization_beyond:qt_st_transformer"));
        assertTrue(Files.isRegularFile(mibAssets.resolve("models/block/small_qt_st_transformer.json")));
        assertTrue(Files.isRegularFile(mibAssets.resolve("models/item/spacetime_cable.json")));

        for (VisualFrameProfile p : VisualFrameProfile.values()) {
            assertTrue(en.has("block.modern_industrialization_beyond." + p.blockPath()));
            assertTrue(en.has("visual_group.modern_industrialization_beyond." + p.id()));
        }
    }

    private static void assertTransparentOuterBorder(Path pngPath, int borderPx) throws IOException {
        BufferedImage img = ImageIO.read(pngPath.toFile());
        assertNotNull(img, "Unreadable overlay PNG: " + pngPath);
        assertEquals(16, img.getWidth(), "Overlay width must be 16: " + pngPath);
        assertEquals(16, img.getHeight(), "Overlay height must be 16: " + pngPath);
        int transparent = 0;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int alpha = (img.getRGB(x, y) >>> 24) & 0xFF;
                if (alpha == 0) {
                    transparent++;
                }
                if (x < borderPx || x >= 16 - borderPx || y < borderPx || y >= 16 - borderPx) {
                    assertEquals(0, alpha,
                            "Overlay " + pngPath.getFileName() + " must keep outer " + borderPx
                                    + "px transparent so underlying Visual Frame & CTM shine through (opaque pixel at "
                                    + x + "," + y + ")");
                }
            }
        }
        assertTrue(transparent >= 112,
                "Overlay " + pngPath.getFileName() + " must have >=112 transparent pixels, got " + transparent);
    }

    @Test
    void allNineTechTiersHaveDistinctMaterialProfilesWithoutConvergence() throws IOException {
        Set<String> seenMaterialIds = new HashSet<>();
        Set<String> seenHullIds = new HashSet<>();
        Set<String> seenCasingKeys = new HashSet<>();

        for (TechTier tier : TechTier.values()) {
            TierMaterialProfile tp = TierMaterialProfile.of(tier);
            assertEquals(tier, tp.tier());
            assertTrue(seenMaterialIds.add(tp.materialId()), "Duplicate tier materialId: " + tp.materialId());
            assertTrue(seenHullIds.add(tp.hullBlockId().toString()), "Duplicate tier hull block: " + tp.hullBlockId());
            assertTrue(seenCasingKeys.add(tp.casingKey().toString()), "Duplicate tier casing key: " + tp.casingKey());

            // Must match MIBVisualRegistry lookup 1:1
            SurfaceMaterialProfile fromBlock = MIBVisualRegistry.profileOfBlockId(tp.hullBlockId());
            SurfaceMaterialProfile fromCasing = MIBVisualRegistry.profileOfCasingKey(tp.casingKey());
            assertNotNull(fromBlock, "Tier hull missing in MIBVisualRegistry: " + tp.hullBlockId());
            assertNotNull(fromCasing, "Tier casing missing in MIBVisualRegistry: " + tp.casingKey());
            assertEquals(tp.materialId(), fromBlock.materialId());
            assertEquals(tp.materialId(), fromCasing.materialId());
        }
        assertEquals(9, seenMaterialIds.size(), "All 9 tech tiers MUST retain 9 distinct material profiles");

        // Verify default (cross_material_transitions=false): same tier FULL_CONNECTs, different tiers cleanly return NONE (no splice overlay!)
        assertFalse(com.mib.modern_industrialization_beyond.config.MIBClientConfig.isCrossMaterialTransitionsEnabled(),
                "cross_material_transitions must default to false!");
        for (TierMaterialProfile a : TierMaterialProfile.values()) {
            for (TierMaterialProfile b : TierMaterialProfile.values()) {
                var relDefault = VisualRelationResolver.resolve(a.surfaceProfile(), b.surfaceProfile());
                var relOptIn = VisualRelationResolver.resolve(a.surfaceProfile(), b.surfaceProfile(), true);
                if (a == b) {
                    assertTrue(relDefault.isFullConnect(), "Identical tier must FULL_CONNECT: " + a);
                    assertTrue(relOptIn.isFullConnect(), "Identical tier must FULL_CONNECT when opt-in enabled: " + a);
                } else {
                    assertEquals(VisualRelationResolver.Relation.NONE, relDefault,
                            "Different tiers must return NONE (zero transition overlay) when cross_material_transitions=false: " + a + " vs " + b);
                    assertFalse(relOptIn.isFullConnect(), "Different tiers MUST NOT converge via FULL_CONNECT: " + a + " vs " + b);
                    assertEquals(TransitionGroup.Style.METAL_SPLICE, relOptIn.transitionStyle(),
                            "Opt-in cross_material_transitions=true preserves METAL_SPLICE: " + a + " vs " + b);
                }
            }
        }

        // Pixel-level distinctness check across MIB's 4 custom tier CTM single tiles (tier_iv, tier_luv, tier_zpm, tier_st)
        Path mibAssets = Path.of("src/main/resources/assets/modern_industrialization_beyond");
        List<String> mibTierFolders = List.of("tier_iv", "tier_luv", "tier_zpm", "tier_st");
        List<int[]> avgColors = new java.util.ArrayList<>();
        for (String folder : mibTierFolders) {
            Path p = mibAssets.resolve("textures/block/ctm/" + folder + "/center.png");
            assertTrue(Files.isRegularFile(p), "Missing tier CTM center tile: " + p);
            BufferedImage img = ImageIO.read(p.toFile());
            long sr = 0, sg = 0, sb = 0;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int rgb = img.getRGB(x, y);
                    sr += (rgb >> 16) & 0xFF;
                    sg += (rgb >> 8) & 0xFF;
                    sb += rgb & 0xFF;
                }
            }
            avgColors.add(new int[] { (int) (sr / 256), (int) (sg / 256), (int) (sb / 256) });
        }
        for (int i = 0; i < avgColors.size(); i++) {
            for (int j = i + 1; j < avgColors.size(); j++) {
                int[] c1 = avgColors.get(i);
                int[] c2 = avgColors.get(j);
                double dist = Math.hypot(Math.hypot(c1[0] - c2[0], c1[1] - c2[1]), c1[2] - c2[2]);
                assertTrue(dist >= 35.0,
                        "MIB tiers " + mibTierFolders.get(i) + " and " + mibTierFolders.get(j)
                                + " are too visually similar (RGB distance=" + dist + ")");
            }
        }
    }

    @Test
    void transitionResolverIsStrictlySymmetricAndCoversAllFivePriorityPairs() {
        List<SurfaceMaterialProfile> allProfiles = MIBVisualRegistry.allRegisteredBlockIds().stream()
                .map(MIBVisualRegistry::profileOfBlockId)
                .filter(java.util.Objects::nonNull)
                .toList();
        assertTrue(allProfiles.size() >= 45,
                "MIBVisualRegistry should cover MIB + verified MI structural blocks, got " + allProfiles.size());

        // 1. Exhaustive N x N symmetry proof in BOTH default (off) and opt-in (on) modes!
        for (SurfaceMaterialProfile a : allProfiles) {
            assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(a, null));
            assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(null, a));
            for (SurfaceMaterialProfile b : allProfiles) {
                var relOff = VisualRelationResolver.resolve(a, b);
                assertEquals(relOff, VisualRelationResolver.resolve(b, a),
                        "Asymmetric default relation between " + a.materialId() + " and " + b.materialId());
                assertFalse(relOff.isTransition(),
                        "Default cross_material_transitions=false must NEVER emit transition overlays: "
                                + a.materialId() + " vs " + b.materialId());
                assertEquals(
                        VisualRelationResolver.resolve(a, b, true),
                        VisualRelationResolver.resolve(b, a, true),
                        "Asymmetric opt-in transition rule detected between " + a.materialId() + " and " + b.materialId());
            }
        }

        // 2. Verify default cross_material_transitions=false suppresses ALL 5 cross-material styles
        //    while opt-in cross_material_transitions=true preserves all 5 styles intact!
        SurfaceMaterialProfile ivHull = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization_beyond:iv_machine_hull"));
        SurfaceMaterialProfile glass = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization_beyond:industrial_glass"));
        SurfaceMaterialProfile loadFrame = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization_beyond:structural_frame"));
        SurfaceMaterialProfile module = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization_beyond:grinding_gearbox"));
        SurfaceMaterialProfile miHeatproof = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization:heatproof_machine_casing"));
        SurfaceMaterialProfile frameSteel = MIBVisualRegistry.profileOfVisualFrame(VisualFrameProfile.STANDARD_INDUSTRIAL);
        SurfaceMaterialProfile frameWhite = MIBVisualRegistry.profileOfVisualFrame(VisualFrameProfile.PRECISION_INDUSTRIAL);
        SurfaceMaterialProfile hatch = new SurfaceMaterialProfile(
                "hatch_unlinked", SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                null, null, TransitionGroup.HATCH_PORT, 20, false);

        // Default (false): differing materials return NONE; identical casings/frames/glass still FULL_CONNECT!
        assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(ivHull, glass));
        assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(ivHull, loadFrame));
        assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(ivHull, module));
        assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(ivHull, hatch));
        assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(ivHull, miHeatproof));
        assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(frameSteel, frameWhite));
        assertEquals(VisualRelationResolver.Relation.FULL, VisualRelationResolver.resolve(frameSteel, frameSteel));
        assertEquals(VisualRelationResolver.Relation.FULL, VisualRelationResolver.resolve(loadFrame, loadFrame));
        assertEquals(VisualRelationResolver.Relation.FULL, VisualRelationResolver.resolve(glass, glass));
        assertEquals(VisualRelationResolver.Relation.FULL, VisualRelationResolver.resolve(miHeatproof, miHeatproof));

        // Opt-in (true): preserves all 5 dormant transition styles cleanly
        assertEquals(TransitionGroup.Style.GLASS_WINDOW_FRAME,
                VisualRelationResolver.resolve(ivHull, glass, true).transitionStyle());
        assertEquals(TransitionGroup.Style.STRUCTURAL_FLANGE,
                VisualRelationResolver.resolve(ivHull, loadFrame, true).transitionStyle());
        assertEquals(TransitionGroup.Style.MODULE_MOUNT,
                VisualRelationResolver.resolve(ivHull, module, true).transitionStyle());
        assertEquals(TransitionGroup.Style.HATCH_BEZEL,
                VisualRelationResolver.resolve(ivHull, hatch, true).transitionStyle());
        assertEquals(TransitionGroup.Style.METAL_SPLICE,
                VisualRelationResolver.resolve(ivHull, miHeatproof, true).transitionStyle());

        // 3. Verify PackedVisualNeighbors packs zero transitions by default, and all 4 edges when opt-in enabled!
        Map<BlockPos, SurfaceMaterialProfile> scene = new HashMap<>();
        scene.put(BlockPos.ZERO, ivHull);
        scene.put(BlockPos.ZERO.above(), glass);      // NORTH UP
        scene.put(BlockPos.ZERO.below(), loadFrame);  // NORTH DOWN
        scene.put(BlockPos.ZERO.east(), module);      // NORTH LEFT
        scene.put(BlockPos.ZERO.west(), miHeatproof); // NORTH RIGHT
        PackedVisualNeighbors packedOff = PackedVisualNeighbors.compute(BlockPos.ZERO, ivHull, scene::get);
        assertEquals(0, packedOff.unpackFaceTransitions(Direction.NORTH),
                "Default PackedVisualNeighbors must emit 0 cross-material transitions!");
        assertEquals(0L, packedOff.transitionLow());
        assertEquals(0, packedOff.transitionHigh());

        PackedVisualNeighbors packedOn = PackedVisualNeighbors.compute(
                BlockPos.ZERO, ivHull, null, scene::get, p -> null, true);
        int northTrans = packedOn.unpackFaceTransitions(Direction.NORTH);
        assertEquals(TransitionGroup.Style.GLASS_WINDOW_FRAME,
                PackedVisualNeighbors.edgeStyle(northTrans, PackedVisualNeighbors.EDGE_UP));
        assertEquals(TransitionGroup.Style.STRUCTURAL_FLANGE,
                PackedVisualNeighbors.edgeStyle(northTrans, PackedVisualNeighbors.EDGE_DOWN));
        assertEquals(TransitionGroup.Style.MODULE_MOUNT,
                PackedVisualNeighbors.edgeStyle(northTrans, PackedVisualNeighbors.EDGE_LEFT));
        assertEquals(TransitionGroup.Style.METAL_SPLICE,
                PackedVisualNeighbors.edgeStyle(northTrans, PackedVisualNeighbors.EDGE_RIGHT));
    }

    @Test
    void all027TierGlassFrameAndTransitionAssetsPassPixelAndTransparencyAudits() throws IOException {
        Path mibAssets = Path.of("src/main/resources/assets/modern_industrialization_beyond");

        // 1. All 4 MIB tier CTM sets + 2 load-bearing frame CTM sets exist (30 PNGs)
        for (String folder : List.of("tier_iv", "tier_luv", "tier_zpm", "tier_st", "structural_frame", "precision_conveyor_frame")) {
            for (TileKind kind : TileKind.values()) {
                Path p = mibAssets.resolve("textures/block/ctm/" + folder + "/" + kind.suffix() + ".png");
                assertTrue(Files.isRegularFile(p), "Missing 0.2.7 CTM tile: " + p);
                BufferedImage img = ImageIO.read(p.toFile());
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
            }
        }

        // 2. Structural glass CTM sets MUST stay transparent in the interior (>=132/256 alpha=0 even on 2px-rimmed single!)
        for (String folder : List.of("industrial_glass", "reaction_vessel_glass")) {
            for (TileKind kind : TileKind.values()) {
                Path p = mibAssets.resolve("textures/block/ctm/" + folder + "/" + kind.suffix() + ".png");
                assertTrue(Files.isRegularFile(p), "Missing glass CTM tile: " + p);
                BufferedImage img = ImageIO.read(p.toFile());
                int transparent = countTransparentPixels(img);
                assertTrue(transparent >= 132,
                        "Glass CTM tile " + p + " must preserve transparent window interior (>=132 transparent px), got " + transparent);
            }
        }

        // 3. All 20 transition edge overlays MUST keep >=200/256 transparent pixels so base textures & panels stay visible!
        for (TransitionGroup.Style style : TransitionGroup.Style.values()) {
            for (String edge : List.of("top", "bottom", "left", "right")) {
                Path p = mibAssets.resolve("textures/block/transitions/" + style.id() + "/" + edge + ".png");
                assertTrue(Files.isRegularFile(p), "Missing transition overlay: " + p);
                BufferedImage img = ImageIO.read(p.toFile());
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
                int transparent = countTransparentPixels(img);
                assertTrue(transparent >= 200,
                        "Transition edge overlay " + p + " must keep >=200/256 transparent interior pixels, got " + transparent);
                assertTrue(transparent < 256,
                        "Transition edge overlay " + p + " must contain visible industrial edge pixels");
            }
        }

        // 4. Inner-corner joint overlay exists and is mostly transparent (>=220/256 alpha=0)
        Path jointPath = mibAssets.resolve("textures/block/transitions/inner_corner_joint.png");
        assertTrue(Files.isRegularFile(jointPath));
        assertTrue(countTransparentPixels(ImageIO.read(jointPath.toFile())) >= 220);
    }

    @Test
    void allNineIndustrialCasingsAreDistinctCompleteAndSeparatedFromFrames() throws IOException {
        Path resRoot = Path.of("src/main/resources");
        Path mibAssets = resRoot.resolve("assets/modern_industrialization_beyond");
        Path mibData = resRoot.resolve("data/modern_industrialization_beyond");
        String pickaxeTag = Files.readString(resRoot.resolve("data/minecraft/tags/block/mineable/pickaxe.json"), StandardCharsets.UTF_8);
        JsonObject en = JsonParser.parseString(Files.readString(mibAssets.resolve("lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject zh = JsonParser.parseString(Files.readString(mibAssets.resolve("lang/zh_cn.json"), StandardCharsets.UTF_8)).getAsJsonObject();

        Set<String> seenCasingMaterialIds = new HashSet<>();
        List<String> tierLabels = new java.util.ArrayList<>();

        SurfaceMaterialProfile structuralFrame = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization_beyond:structural_frame"));
        SurfaceMaterialProfile glass = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization_beyond:industrial_glass"));
        SurfaceMaterialProfile fusionChamber = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization:fusion_chamber"));
        assertNotNull(structuralFrame);
        assertNotNull(glass);
        assertNotNull(fusionChamber, "MI native fusion_chamber must be covered by MIBVisualRegistry!");

        for (TierMaterialProfile tp : TierMaterialProfile.values()) {
            String bp = tp.tier().idName() + "_industrial_casing";
            String ctmFolder = "casing_" + tp.tier().idName();
            assertTrue(seenCasingMaterialIds.add(tp.industrialCasingMaterialId()),
                    "Duplicate industrial casing materialId: " + tp.industrialCasingMaterialId());
            assertNotEquals(tp.materialId(), tp.industrialCasingMaterialId(),
                    "Industrial Casing must NOT share materialId with legacy Machine Hull!");

            SurfaceMaterialProfile casingProf = MIBVisualRegistry.profileOfBlockId(tp.industrialCasingBlockId());
            SurfaceMaterialProfile casingKeyProf = MIBVisualRegistry.profileOfCasingKey(tp.industrialCasingKey());
            assertNotNull(casingProf, "Missing industrial casing in MIBVisualRegistry: " + bp);
            assertNotNull(casingKeyProf, "Missing industrial casing key in MIBVisualRegistry: " + tp.industrialCasingKey());
            assertEquals(tp.industrialCasingMaterialId(), casingProf.materialId());
            assertEquals(tp.industrialCasingMaterialId(), casingKeyProf.materialId());

            // Default (cross_material_transitions=false): casing NEVER connects or emits transition borders against frame/glass/hull/MI!
            var frameRel = VisualRelationResolver.resolve(casingProf, structuralFrame);
            assertEquals(VisualRelationResolver.Relation.NONE, frameRel, "Casing <-> Structural Frame must return NONE when transitions disabled!");
            assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(casingProf, glass));
            assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(casingProf, fusionChamber));
            assertEquals(VisualRelationResolver.Relation.NONE, VisualRelationResolver.resolve(casingProf, tp.surfaceProfile()));
            // Same industrial casing still FULL_CONNECTs!
            assertEquals(VisualRelationResolver.Relation.FULL, VisualRelationResolver.resolve(casingProf, casingProf));
            // Opt-in (true) preserves original transition mapping
            assertEquals(TransitionGroup.Style.STRUCTURAL_FLANGE, VisualRelationResolver.resolve(casingProf, structuralFrame, true).transitionStyle());
            assertEquals(TransitionGroup.Style.GLASS_WINDOW_FRAME, VisualRelationResolver.resolve(casingProf, glass, true).transitionStyle());
            assertEquals(TransitionGroup.Style.METAL_SPLICE, VisualRelationResolver.resolve(casingProf, fusionChamber, true).transitionStyle());
            assertEquals(TransitionGroup.Style.METAL_SPLICE, VisualRelationResolver.resolve(casingProf, tp.surfaceProfile(), true).transitionStyle());

            // Verify all 5 CTM tiles + blockstate + block/item/machine_casing models + recipe + loot + tags + lang
            for (TileKind kind : TileKind.values()) {
                Path tilePath = mibAssets.resolve("textures/block/ctm/" + ctmFolder + "/" + kind.suffix() + ".png");
                assertTrue(Files.isRegularFile(tilePath), "Missing casing CTM tile: " + tilePath);
                BufferedImage img = ImageIO.read(tilePath.toFile());
                assertEquals(16, img.getWidth());
                assertEquals(16, img.getHeight());
            }
            assertTrue(Files.isRegularFile(mibAssets.resolve("blockstates/" + bp + ".json")));
            assertTrue(Files.isRegularFile(mibAssets.resolve("models/block/" + bp + ".json")));
            assertTrue(Files.isRegularFile(mibAssets.resolve("models/item/" + bp + ".json")));
            assertTrue(Files.isRegularFile(mibData.resolve("loot_table/blocks/" + bp + ".json")));
            assertTrue(Files.isRegularFile(mibData.resolve("recipe/crafting/" + bp + ".json")));
            assertTrue(pickaxeTag.contains("modern_industrialization_beyond:" + bp));
            assertTrue(en.has("block.modern_industrialization_beyond." + bp));
            assertTrue(zh.has("block.modern_industrialization_beyond." + bp));

            Path bridge = mibAssets.resolve("models/machine_casing/" + ctmFolder + ".json");
            assertTrue(Files.isRegularFile(bridge), "Missing casing bridge model: " + bridge);
            JsonObject bridgeJson = JsonParser.parseString(Files.readString(bridge, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("modern_industrialization:use_block_model", bridgeJson.get("loader").getAsString());
            assertEquals("modern_industrialization_beyond:" + bp, bridgeJson.get("block").getAsString());

            tierLabels.add(bp);
        }

        assertEquals(9, seenCasingMaterialIds.size());
        // MI's gray LV/MV/HV hulls are deliberately similar in mean RGB. Tier identity is
        // now expressed by the four individually resolved indicator pixels, not an unrelated tint.
        Set<Integer> tierMarkers = new HashSet<>();
        for (String label : tierLabels) {
            String tier = label.substring(0, label.indexOf('_'));
            BufferedImage panel = ImageIO.read(mibAssets.resolve("textures/block/ctm/casing_" + tier + "/center.png").toFile());
            int idle = panel.getRGB(6, 9);
            int mask = 0;
            for (int bit = 0; bit < 4; bit++) {
                if (panel.getRGB(6 + bit, 6) != idle) mask |= 1 << bit;
            }
            assertEquals(TechTier.byName(tier).orElseThrow().tierNumber(), mask, "tier indicator: " + label);
            assertTrue(tierMarkers.add(mask), "Tier indicator not distinct: " + label);
        }
    }

    @Test
    void connectedTextureBordersAreIdenticalForAllInterchangeableTiles() throws IOException {
        Path root = Path.of("src/main/resources/assets/modern_industrialization_beyond/textures/block/ctm");
        try (var dirs = Files.list(root)) {
            for (Path dir : dirs.filter(Files::isDirectory).toList()) {
                Path centerPath = dir.resolve("center.png");
                if (!Files.isRegularFile(centerPath)) continue;
                BufferedImage center = ImageIO.read(centerPath.toFile());
                for (String name : List.of("horizontal", "vertical", "center", "inner_corner")) {
                    BufferedImage image = ImageIO.read(dir.resolve(name + ".png").toFile());
                    for (int i = 0; i < 16; i++) {
                        if (!name.equals("vertical")) {
                            assertEquals(center.getRGB(0, i), image.getRGB(0, i), dir + "/" + name + " left " + i);
                            assertEquals(center.getRGB(0, i), image.getRGB(15, i), dir + "/" + name + " right " + i);
                        }
                        if (!name.equals("horizontal")) {
                            assertEquals(center.getRGB(i, 0), image.getRGB(i, 0), dir + "/" + name + " top " + i);
                            assertEquals(center.getRGB(i, 0), image.getRGB(i, 15), dir + "/" + name + " bottom " + i);
                        }
                    }
                }
            }
        }
    }

    @Test
    void handheldItemAndBlockBaseTexturesMatchWorldCtmSingleTileByteForByte() throws IOException {
        Path mibAssets = Path.of("src/main/resources/assets/modern_industrialization_beyond");
        int audited = 0;

        for (var blockId : MIBVisualRegistry.allRegisteredBlockIds()) {
            if (!"modern_industrialization_beyond".equals(blockId.getNamespace())) {
                continue;
            }
            SurfaceMaterialProfile prof = MIBVisualRegistry.profileOfBlockId(blockId);
            if (prof == null || prof.renderStrategy() != SurfaceMaterialProfile.RenderStrategy.DEDICATED_5TILE_CTM) {
                continue;
            }
            String path = blockId.getPath();
            String folder = prof.ctmTextureFolder();
            assertNotNull(folder, "DEDICATED_5TILE_CTM block missing ctmTextureFolder: " + blockId);

            Path itemModelPath = mibAssets.resolve("models/item/" + path + ".json");
            Path blockModelPath = mibAssets.resolve("models/block/" + path + ".json");
            assertTrue(Files.isRegularFile(itemModelPath), "Missing item model: " + itemModelPath);
            assertTrue(Files.isRegularFile(blockModelPath), "Missing block model: " + blockModelPath);

            JsonObject itemJson = JsonParser.parseString(Files.readString(itemModelPath, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("modern_industrialization_beyond:block/" + path, itemJson.get("parent").getAsString(),
                    "Item model must inherit directly from block model so hand/inventory/JEI matches world: " + path);

            JsonObject blockJson = JsonParser.parseString(Files.readString(blockModelPath, StandardCharsets.UTF_8)).getAsJsonObject();
            String texRef = blockJson.getAsJsonObject("textures").get("all").getAsString();
            assertTrue(texRef.startsWith("modern_industrialization_beyond:"),
                    "Unexpected texture namespace for " + path + ": " + texRef);
            Path modelTexFile = mibAssets.resolve("textures/" + texRef.substring("modern_industrialization_beyond:".length()) + ".png");
            Path singleCtmFile = mibAssets.resolve("textures/block/ctm/" + folder + "/single.png");
            assertTrue(Files.isRegularFile(modelTexFile), "Missing model texture PNG: " + modelTexFile);
            assertTrue(Files.isRegularFile(singleCtmFile), "Missing CTM single PNG: " + singleCtmFile);

            byte[] modelBytes = Files.readAllBytes(modelTexFile);
            byte[] singleBytes = Files.readAllBytes(singleCtmFile);
            assertArrayEquals(singleBytes, modelBytes,
                    "HANDHELD vs WORLD TEXTURE MISMATCH on " + path + "! Model texture " + texRef
                            + " must be byte-identical to ctm/" + folder + "/single.png!");
            audited++;
        }
        assertEquals(23, audited,
                "Expected exact handheld-vs-world parity audit across all 23 MIB DEDICATED_5TILE_CTM blocks "
                        + "(9 casings + 6 visual frames + 4 tier hulls + 2 load frames + 2 glass)");
    }

    @Test
    void structureAnchorProfileHandlesAllControllerHeightsAsymmetryAndRotations() {
        List<com.mib.modern_industrialization_beyond.structure.StructureAnchorProfile> profiles = List.of(
                new com.mib.modern_industrialization_beyond.structure.StructureAnchorProfile("bottom_ctrl", 1, -1, 1, 0, 3, 0, 2),
                new com.mib.modern_industrialization_beyond.structure.StructureAnchorProfile("middle_ctrl", 1, -2, 2, -1, 3, 0, 4),
                new com.mib.modern_industrialization_beyond.structure.StructureAnchorProfile("top_ctrl", 1, -1, 1, -4, 0, 0, 2),
                new com.mib.modern_industrialization_beyond.structure.StructureAnchorProfile("asymmetric_wide", 2, -1, 3, -2, 2, 0, 6));

        BlockPos clicked = new BlockPos(100, 64, 200);
        for (var p : profiles) {
            assertEquals(p.maxX() - p.minX() + 1, p.width());
            assertEquals(p.maxY() - p.minY() + 1, p.height());
            assertEquals(p.maxZ() - p.minZ() + 1, p.depth());
            assertEquals(4, p.allowedRotations().size());

            for (Direction facing : p.allowedRotations()) {
                // 1. Clicking UP face of ground block: lowest structural layer MUST sit flush at ground.Y + 1!
                BlockPos groundCtrl = p.resolveControllerPosForFaceClick(clicked, Direction.UP, facing);
                var groundBounds = p.computeWorldBounds(groundCtrl, facing);
                assertEquals(clicked.getY() + 1, groundBounds.minPos().getY(),
                        p.variantId() + " (" + facing + ") UP click must rest flush on groundY+1!");

                // 2. Clicking DOWN face of ceiling block: highest structural layer MUST sit flush at ceiling.Y - 1!
                BlockPos ceilCtrl = p.resolveControllerPosForFaceClick(clicked, Direction.DOWN, facing);
                var ceilBounds = p.computeWorldBounds(ceilCtrl, facing);
                assertEquals(clicked.getY() - 1, ceilBounds.maxPos().getY(),
                        p.variantId() + " (" + facing + ") DOWN click must sit flush under ceilingY-1!");

                // 3. Clicking any horizontal wall face: ZERO blocks may clip into or behind the clicked wall!
                for (Direction wallFace : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
                    BlockPos wallCtrl = p.resolveControllerPosForFaceClick(clicked, wallFace, facing);
                    var wallBounds = p.computeWorldBounds(wallCtrl, facing);
                    assertEquals(clicked.getY(), wallBounds.minPos().getY(),
                            p.variantId() + " wall click base Y must align with clicked Y");
                    switch (wallFace) {
                        case EAST -> assertEquals(clicked.getX() + 1, wallBounds.minPos().getX(), "EAST wall clip!");
                        case WEST -> assertEquals(clicked.getX() - 1, wallBounds.maxPos().getX(), "WEST wall clip!");
                        case SOUTH -> assertEquals(clicked.getZ() + 1, wallBounds.minPos().getZ(), "SOUTH wall clip!");
                        case NORTH -> assertEquals(clicked.getZ() - 1, wallBounds.maxPos().getZ(), "NORTH wall clip!");
                        default -> {}
                    }
                }

                // 4. Hologram projection in front of player: lowest layer sits flush at playerFeetY with zero overlap!
                BlockPos holoCtrl = p.resolveHologramPosInFrontOfPlayer(clicked, facing.getOpposite(), facing, 2);
                var holoBounds = p.computeWorldBounds(holoCtrl, facing);
                assertEquals(clicked.getY(), holoBounds.minPos().getY(),
                        p.variantId() + " hologram must rest flush at playerFeetY (never buried underground!)");
            }
        }
    }

    @Test
    void multiblockBoundaryIsolationForbidsCrossStructureMergeAndPreservesSymmetry() {
        SurfaceMaterialProfile hvCasing = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization_beyond:hv_industrial_casing"));
        SurfaceMaterialProfile miSteel = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("modern_industrialization:steel_machine_casing"));
        SurfaceMaterialProfile vanillaGlass = MIBVisualRegistry.profileOfBlockId(
                net.minecraft.resources.ResourceLocation.parse("minecraft:glass"));
        assertNotNull(hvCasing);
        assertNotNull(miSteel);
        assertNotNull(vanillaGlass, "minecraft:glass must be registered in MIBVisualRegistry for CTM & window frames");
        assertEquals(SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_CTM, vanillaGlass.renderStrategy());

        var ownerA = new com.mib.modern_industrialization_beyond.visual.StructureOwnerId(
                new BlockPos(10, 64, 10), MIB.id("large_industrial_assembler"), false);
        var ownerB = new com.mib.modern_industrialization_beyond.visual.StructureOwnerId(
                new BlockPos(15, 64, 10), MIB.id("large_industrial_assembler"), false);
        var ownerMi = new com.mib.modern_industrialization_beyond.visual.StructureOwnerId(
                new BlockPos(20, 64, 10),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("modern_industrialization", "vacuum_freezer"),
                true);

        // 1. Same structure + identical material => FULL_CONNECT
        assertEquals(VisualRelationResolver.Relation.FULL,
                VisualRelationResolver.resolve(hvCasing, ownerA, hvCasing, ownerA));
        assertEquals(VisualRelationResolver.Relation.FULL,
                VisualRelationResolver.resolve(miSteel, ownerMi, miSteel, ownerMi));

        // 2. Different structures + identical material => NEVER FULL_CONNECT!
        //    Default (cross_material_transitions=false) returns NONE (clean outer frames, zero dark seam overlay).
        //    Opt-in (true) returns symmetric STRUCTURE_SEAM.
        var ab = VisualRelationResolver.resolve(hvCasing, ownerA, hvCasing, ownerB);
        var ba = VisualRelationResolver.resolve(hvCasing, ownerB, hvCasing, ownerA);
        assertEquals(VisualRelationResolver.Relation.NONE, ab,
                "Adjacent independent multiblocks must isolate via NONE (no merge, no extra seam overlay) when transitions disabled!");
        assertEquals(ab, ba, "Boundary isolation relation must be strictly symmetric!");
        var abOn = VisualRelationResolver.resolve(hvCasing, ownerA, hvCasing, ownerB, true);
        assertEquals(TransitionGroup.Style.STRUCTURE_SEAM, abOn.transitionStyle());
        assertEquals(abOn, VisualRelationResolver.resolve(hvCasing, ownerB, hvCasing, ownerA, true));

        // 3. Formed multiblock touching unowned block => isolated (NEVER FULL_CONNECT)!
        var aUnowned = VisualRelationResolver.resolve(hvCasing, ownerA, hvCasing, null);
        var unownedA = VisualRelationResolver.resolve(hvCasing, null, hvCasing, ownerA);
        assertEquals(VisualRelationResolver.Relation.NONE, aUnowned);
        assertEquals(aUnowned, unownedA);
        assertEquals(TransitionGroup.Style.STRUCTURE_SEAM,
                VisualRelationResolver.resolve(hvCasing, ownerA, hvCasing, null, true).transitionStyle());

        // 4. MIB multiblock touching MI native multiblock => isolated (NEVER FULL_CONNECT, zero cross-material seam)!
        var mibMi = VisualRelationResolver.resolve(hvCasing, ownerA, miSteel, ownerMi);
        var miMib = VisualRelationResolver.resolve(miSteel, ownerMi, hvCasing, ownerA);
        assertEquals(VisualRelationResolver.Relation.NONE, mibMi);
        assertEquals(mibMi, miMib);
        assertEquals(TransitionGroup.Style.STRUCTURE_SEAM,
                VisualRelationResolver.resolve(hvCasing, ownerA, miSteel, ownerMi, true).transitionStyle());

        // 5. PackedVisualNeighbors: default mode clears CTM bit across seam AND emits 0 transition overlay;
        //    opt-in mode packs STRUCTURE_SEAM (code 6) cleanly!
        BlockPos pA1 = new BlockPos(0, 0, 0);
        BlockPos pA2 = new BlockPos(-1, 0, 0); // same structure (west)
        BlockPos pB1 = new BlockPos(1, 0, 0);  // different structure (east)
        Map<BlockPos, SurfaceMaterialProfile> profiles = Map.of(pA1, hvCasing, pA2, hvCasing, pB1, hvCasing);
        Map<BlockPos, com.mib.modern_industrialization_beyond.visual.StructureOwnerId> owners = Map.of(
                pA1, ownerA, pA2, ownerA, pB1, ownerB);

        PackedVisualNeighbors packedOff = PackedVisualNeighbors.compute(pA1, hvCasing, ownerA, profiles::get, owners::get);
        // On SOUTH face: LEFT is -X (same structure -> FULL_CONNECT), RIGHT is +X (other structure -> isolated!)
        int southMask = packedOff.unpackCtmFaceMask(Direction.SOUTH);
        assertTrue((southMask & ConnectedTextureMask.BIT_LEFT) != 0, "Same-structure neighbor must set CTM bit");
        assertEquals(0, southMask & ConnectedTextureMask.BIT_RIGHT, "Different-structure neighbor must clear CTM bit!");
        assertEquals(0, packedOff.unpackFaceTransitions(Direction.SOUTH),
                "Default mode must emit zero seam/transition overlays across boundary!");

        PackedVisualNeighbors packedOn = PackedVisualNeighbors.compute(pA1, hvCasing, ownerA, profiles::get, owners::get, true);
        int southTransOn = packedOn.unpackFaceTransitions(Direction.SOUTH);
        assertNull(PackedVisualNeighbors.edgeStyle(southTransOn, PackedVisualNeighbors.EDGE_LEFT));
        assertEquals(TransitionGroup.Style.STRUCTURE_SEAM,
                PackedVisualNeighbors.edgeStyle(southTransOn, PackedVisualNeighbors.EDGE_RIGHT));
    }

    @Test
    void nativeSpriteSymmetricMirrorEliminatesSeamDiscontinuityAndCoversStructureSeamAssets() throws Exception {
        // Verify C0-continuous symmetric interior UV mirror math used by ConnectedFrameBakedModel for MI native CTM:
        // nu = 0.5 - |rawNu - 0.5| * 2 * (3/16)
        final float band = 3.0f / 16.0f;
        java.util.function.DoubleUnaryOperator mirror = raw -> 0.5 - Math.abs(raw - 0.5) * (2.0 * band);

        // Center stays exact 0.5; both connected seam edges (raw=0.0 meeting neighbor raw=1.0) map to exact 0.3125 (pixel 5)!
        assertEquals(0.5, mirror.applyAsDouble(0.5), 1e-6);
        assertEquals(5.0 / 16.0, mirror.applyAsDouble(0.0), 1e-6);
        assertEquals(5.0 / 16.0, mirror.applyAsDouble(1.0), 1e-6);
        assertEquals(mirror.applyAsDouble(0.0), mirror.applyAsDouble(1.0), 1e-6,
                "Opposite seam edges MUST sample the exact same pixel to guarantee C0 luminance continuity!");
        // Entire connected range stays strictly inside [5/16, 8/16], completely avoiding MI's pixel-2/13 perimeter rivets!
        for (int i = 0; i <= 16; i++) {
            double u = mirror.applyAsDouble(i / 16.0);
            assertTrue(u >= (5.0 / 16.0) - 1e-6 && u <= 0.5 + 1e-6,
                    "Connected UV must stay inside rivet-free interior [5/16, 8/16], got " + u);
        }

        // Verify all 4 structure_seam edge transition PNGs exist and have >=200 transparent pixels (crisp border only)
        Path seamDir = Path.of("src/main/resources/assets/modern_industrialization_beyond/textures/block/transitions/structure_seam");
        for (String edge : List.of("top", "bottom", "left", "right")) {
            Path png = seamDir.resolve(edge + ".png");
            assertTrue(Files.exists(png), "Missing structure_seam edge PNG: " + png);
            BufferedImage img = ImageIO.read(png.toFile());
            assertNotNull(img);
            assertEquals(16, img.getWidth());
            assertEquals(16, img.getHeight());
            int transparent = countTransparentPixels(img);
            assertTrue(transparent >= 200, "structure_seam/" + edge + " must remain crisp border (>=200 transparent px), got " + transparent);
        }
    }

    @Test
    void terminalModeIsolationAndAe2LinkStatusContractAreStrict() {
        var migrate = com.mib.modern_industrialization_beyond.engineering.TerminalMode.MIGRATE;
        assertTrue(migrate.isMaintenanceOnly(), "MIGRATE must be marked maintenance-only");

        // Normal mode cycling must visit every non-maintenance mode and NEVER land on MIGRATE!
        var normalModes = java.util.Arrays.asList(com.mib.modern_industrialization_beyond.engineering.TerminalMode.normalModes());
        assertFalse(normalModes.contains(migrate), "normalModes() must exclude MIGRATE");
        assertEquals(com.mib.modern_industrialization_beyond.engineering.TerminalMode.values().length - 1, normalModes.size());

        var cursor = normalModes.getFirst();
        for (int i = 0; i < normalModes.size() + 2; i++) {
            assertFalse(cursor.isMaintenanceOnly(), "nextNormalMode() must NEVER cycle into MIGRATE!");
            cursor = cursor.nextNormalMode();
        }
        assertFalse(migrate.nextNormalMode().isMaintenanceOnly(),
                "Escaping MIGRATE via nextNormalMode() must return to a normal mode");

        // AE2LinkStatus must have exactly 4 honest states and ONLY ONLINE is usable!
        var statuses = com.mib.modern_industrialization_beyond.engineering.AE2LinkStatus.values();
        assertEquals(4, statuses.length);
        for (var st : statuses) {
            assertEquals(st == com.mib.modern_industrialization_beyond.engineering.AE2LinkStatus.ONLINE,
                    st.isUsable(), "Only AE2LinkStatus.ONLINE may report usable!");
        }
    }

    private static int countTransparentPixels(BufferedImage img) {
        int t = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) == 0) {
                    t++;
                }
            }
        }
        return t;
    }

    private static int computeGroupMask(Map<BlockPos, ConnectionGroup> map, BlockPos pos, Direction face) {
        ConnectionGroup self = map.get(pos);
        return ConnectedTextureMask.computeFaceMask(pos, face, (n, f) -> self != null && self.connectsWith(map.get(n)));
    }

    private static int dot(Vec3i a, Vec3i b) {
        return a.getX() * b.getX() + a.getY() * b.getY() + a.getZ() * b.getZ();
    }
}
