package com.mib.modern_industrialization_beyond;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mib.modern_industrialization_beyond.machine.tooltip.MachineTooltipRegistry;
import com.mib.modern_industrialization_beyond.prospecting.VeinMapScanner;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinDefinition;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinOreEntry;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Pure JUnit 5 verification for 0.2.2-alpha:
 * - Bilingual 1:1 en_us / zh_cn parity across all keys (zero missing / empty values)
 * - Optional AE2 & JEI package isolation audit (zero leaked appeng.* / mezz.jei.* imports)
 * - 24 large machines registered in MachineTooltipRegistry
 * - Distinct mineral palette colors & geometric icons across all 18 veins
 */
public class Release022AuditTest {
    private static final Path PROJECT_ROOT = Path.of("").toAbsolutePath();

    @Test
    void langFilesHaveStrictOneToOneParityAndNoBlankValues() throws IOException {
        Path langDir = PROJECT_ROOT.resolve("src/main/resources/assets/modern_industrialization_beyond/lang");
        JsonObject en = JsonParser.parseString(Files.readString(langDir.resolve("en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject zh = JsonParser.parseString(Files.readString(langDir.resolve("zh_cn.json"), StandardCharsets.UTF_8)).getAsJsonObject();

        assertEquals(en.keySet(), zh.keySet(), "en_us.json and zh_cn.json MUST have exact 1:1 key parity");
        assertTrue(en.size() >= 990, "Expected >= 990 bilingual localization keys, found " + en.size());
        for (String key : en.keySet()) {
            assertFalse(en.get(key).getAsString().isBlank(), "Blank en_us value for " + key);
            assertFalse(zh.get(key).getAsString().isBlank(), "Blank zh_cn value for " + key);
        }
    }

    @Test
    void optionalAe2AndJeiImportsAreStrictlyIsolated() throws IOException {
        Path srcRoot = PROJECT_ROOT.resolve("src");
        try (Stream<Path> files = Files.walk(srcRoot)) {
            files.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                String norm = PROJECT_ROOT.relativize(p).toString().replace('\\', '/');
                if (norm.startsWith("src/test/")) return;
                try {
                    String content = Files.readString(p, StandardCharsets.UTF_8);
                    boolean inAe2Pkg = norm.contains("/integration/ae2/") || norm.contains("/client/ae2/")
                            || norm.endsWith("/client/integration/jei/ViewerDispatchTransfer.java");
                    boolean inJeiPkg = norm.contains("/client/integration/jei/")
                            || norm.endsWith("/client/mixin/JeiLookupHistoryMixin.java");
                    if (norm.endsWith("/client/mixin/JeiLookupHistoryMixin.java")) {
                        assertTrue(content.contains("@Pseudo"), "JEI lookup mixin must be safe when JEI is absent");
                    }
                    if (!inAe2Pkg) {
                        assertFalse(content.contains("import appeng."),
                                "Leaked appeng.* import outside isolated AE2 package in " + norm);
                    }
                    if (!inJeiPkg) {
                        assertFalse(content.contains("import mezz.jei."),
                                "Leaked mezz.jei.* import outside isolated JEI package in " + norm);
                    }
                } catch (IOException e) {
                    fail(e);
                }
            });
        }
    }

    @Test
    void all24LargeMachinesRegisteredAndVeinMapPaletteRich() {
        assertEquals(24, MachineTooltipRegistry.all().size(), "Expected all 24 MIB large machines in MachineTooltipRegistry");

        VeinRegistry.initDefaults();
        Set<Integer> colors = new HashSet<>();
        Set<Integer> patterns = new HashSet<>();
        for (VeinDefinition def : VeinRegistry.all()) {
            for (VeinOreEntry ore : def.primaryOres()) {
                String path = ore.primaryDisplayId().getPath();
                colors.add(VeinMapScanner.pickMineralColor(path));
                patterns.add(VeinMapScanner.pickMineralPattern(path, 0));
            }
            for (VeinOreEntry ore : def.rareOres()) {
                String path = ore.primaryDisplayId().getPath();
                colors.add(VeinMapScanner.pickMineralColor(path));
                patterns.add(VeinMapScanner.pickMineralPattern(path, 3));
            }
        }
        assertTrue(colors.size() >= 14, "Expected rich distinct mineral color palette (>=14), got " + colors.size());
        assertTrue(patterns.size() >= 3, "Expected multiple accessible geometric mineral icons (>=3), got " + patterns.size());
    }
}
