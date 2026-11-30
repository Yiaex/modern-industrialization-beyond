package com.mib.modern_industrialization_beyond;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Regression tests guarding all 7 MIB small mineral machines against missing MI native
 * output/auto-extract overlay sprites (the root cause of the 0.2.4-alpha crash at
 * {@code MachineBakedModel.getQuads:164}) and verifying runtime casing variant models & textures.
 */
class SmallMachineModelOverlayTest {
    private static final List<String> SMALL_MACHINE_IDS = List.of(
            "small_vibrating_sifter",
            "small_ore_washer",
            "small_magnetic_separator",
            "small_flotation_cell",
            "small_roaster",
            "small_leaching_reactor",
            "small_filter_press");

    private static final List<String> RUNTIME_ELECTRIC_CASINGS = List.of(
            "lv", "mv", "hv", "ev", "superconductor");

    private static final Map<String, String> REQUIRED_MI_OVERLAYS = Map.of(
            "output", "modern_industrialization:block/overlays/output",
            "item_auto", "modern_industrialization:block/overlays/item_auto",
            "fluid_auto", "modern_industrialization:block/overlays/fluid_auto");

    private static final List<String> REQUIRED_MIB_OVERLAY_KEYS = List.of(
            "front", "front_active", "side", "top");

    @Test
    void allSevenSmallMachineModelsDeclareRequiredNativeMIOverlaysAndValidTextures() throws IOException {
        Path assetsRoot = Path.of("src/main/resources/assets/modern_industrialization_beyond");
        ClassLoader cl = SmallMachineModelOverlayTest.class.getClassLoader();

        // Confirm MI 2.5.13 provides every runtime electric casing model used by CasingComponent
        for (String casing : RUNTIME_ELECTRIC_CASINGS) {
            String casingModel = "assets/modern_industrialization/models/machine_casing/" + casing + ".json";
            assertNotNull(cl.getResource(casingModel),
                    "MI runtime casing model missing from classpath: " + casingModel);
        }

        // Confirm MI 2.5.13 provides every required output/auto-extract overlay PNG
        for (Map.Entry<String, String> entry : REQUIRED_MI_OVERLAYS.entrySet()) {
            String texRes = toTextureResourcePath(entry.getValue());
            assertNotNull(cl.getResource(texRes),
                    "MI native overlay texture missing from classpath for '" + entry.getKey() + "': " + texRes);
        }

        for (String id : SMALL_MACHINE_IDS) {
            Path blockstatePath = assetsRoot.resolve("blockstates/" + id + ".json");
            Path itemModelPath = assetsRoot.resolve("models/item/" + id + ".json");
            Path blockModelPath = assetsRoot.resolve("models/block/" + id + ".json");

            assertTrue(Files.isRegularFile(blockstatePath), "Missing blockstate: " + blockstatePath);
            assertTrue(Files.isRegularFile(itemModelPath), "Missing item model: " + itemModelPath);
            assertTrue(Files.isRegularFile(blockModelPath), "Missing block model: " + blockModelPath);

            String expectedModelRef = "modern_industrialization_beyond:block/" + id;
            String blockstateRaw = Files.readString(blockstatePath, StandardCharsets.UTF_8);
            assertTrue(blockstateRaw.contains(expectedModelRef),
                    "Blockstate " + id + " must reference " + expectedModelRef);
            JsonObject itemJson = JsonParser.parseString(Files.readString(itemModelPath, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(expectedModelRef, itemJson.get("parent").getAsString(),
                    "Item model " + id + " must parent " + expectedModelRef);

            JsonObject model = JsonParser.parseString(Files.readString(blockModelPath, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("modern_industrialization:machine", model.get("loader").getAsString(),
                    id + " must use MI native machine model loader");

            String casing = model.get("casing").getAsString();
            assertTrue(RUNTIME_ELECTRIC_CASINGS.contains(casing),
                    id + " has unexpected base casing '" + casing + "'");

            JsonObject overlays = model.getAsJsonObject("default_overlays");
            assertNotNull(overlays, id + " missing default_overlays object");

            // 1. Verify required MI native output / item_auto / fluid_auto overlays
            for (Map.Entry<String, String> req : REQUIRED_MI_OVERLAYS.entrySet()) {
                JsonElement el = overlays.get(req.getKey());
                assertNotNull(el, id + " default_overlays missing mandatory key '" + req.getKey()
                        + "' (causes MachineBakedModel.getQuads NPE!)");
                assertEquals(req.getValue(), el.getAsString(),
                        id + " default_overlays['" + req.getKey() + "'] must use MI native texture");
            }

            // 2. Verify MIB's own front/front_active/side/top textures remain intact and exist on disk
            for (String key : REQUIRED_MIB_OVERLAY_KEYS) {
                JsonElement el = overlays.get(key);
                assertNotNull(el, id + " default_overlays missing MIB texture key '" + key + "'");
                String value = el.getAsString();
                assertEquals("modern_industrialization_beyond:block/" + id + "_" + key, value,
                        id + " default_overlays['" + key + "'] should preserve MIB texture path");
                Path texFile = Path.of("src/main/resources", toTextureResourcePath(value));
                assertTrue(Files.isRegularFile(texFile),
                        "Missing MIB small machine texture file: " + texFile);
            }

            // 3. If tiered_overlays ever gets added, ensure no casing tier clears output/item_auto/fluid_auto
            if (model.has("tiered_overlays")) {
                JsonObject tiered = model.getAsJsonObject("tiered_overlays");
                for (String tierKey : tiered.keySet()) {
                    JsonObject tierObj = tiered.getAsJsonObject(tierKey);
                    for (String reqKey : REQUIRED_MI_OVERLAYS.keySet()) {
                        if (tierObj.has(reqKey)) {
                            assertFalse(tierObj.get(reqKey).isJsonNull(),
                                    id + " tiered_overlays." + tierKey + "." + reqKey + " must not be null");
                        }
                    }
                }
            }
        }
    }

    private static String toTextureResourcePath(String textureId) {
        int colon = textureId.indexOf(':');
        String ns = colon >= 0 ? textureId.substring(0, colon) : "minecraft";
        String path = colon >= 0 ? textureId.substring(colon + 1) : textureId;
        return "assets/" + ns + "/textures/" + path + ".png";
    }
}
