package com.mib.modern_industrialization_beyond;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mib.modern_industrialization_beyond.machine.tooltip.MachineTooltipDefinition;
import com.mib.modern_industrialization_beyond.machine.tooltip.MachineTooltipRegistry;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MachineTooltipDifferentiationTest {
    @Test
    void all20MachinesHaveUniqueBilingualMechanismTooltips() throws Exception {
        JsonObject en = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/modern_industrialization_beyond/lang/en_us.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject zh = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/modern_industrialization_beyond/lang/zh_cn.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();

        assertEquals(en.keySet(), zh.keySet(), "en_us.json and zh_cn.json must maintain strict 1:1 key parity");
        assertTrue(MachineTooltipRegistry.all().size() >= 20, "Must define independent mechanisms for >= 20 large machines");

        Set<String> enShorts = new HashSet<>();
        Set<String> zhShorts = new HashSet<>();
        Set<String> enMechs = new HashSet<>();
        Set<String> zhMechs = new HashSet<>();
        Set<String> enPrinciples = new HashSet<>();
        Set<String> zhPrinciples = new HashSet<>();
        Set<String> enRoles = new HashSet<>();
        Set<String> zhRoles = new HashSet<>();

        for (MachineTooltipDefinition def : MachineTooltipRegistry.all()) {
            List<String> keys = List.of(
                    def.shortDescriptionKey(),
                    def.uniqueMechanismKey(),
                    def.defaultConditionKey(),
                    def.workingPrincipleKey(),
                    def.supportedRecipesKey(),
                    def.structureRequirementsKey(),
                    def.specialModulesKey(),
                    def.processingParamsKey(),
                    def.byproductOutputKey(),
                    def.industrialRoleKey(),
                    def.limitationsKey());
            for (String k : keys) {
                assertTrue(en.has(k) && !en.get(k).getAsString().isBlank(), "Missing EN key: " + k);
                assertTrue(zh.has(k) && !zh.get(k).getAsString().isBlank(), "Missing ZH key: " + k);
            }
            assertTrue(enShorts.add(en.get(def.shortDescriptionKey()).getAsString()),
                    "Duplicate EN short description for " + def.machineId());
            assertTrue(zhShorts.add(zh.get(def.shortDescriptionKey()).getAsString()),
                    "Duplicate ZH short description for " + def.machineId());
            assertTrue(enMechs.add(en.get(def.uniqueMechanismKey()).getAsString()),
                    "Duplicate EN unique mechanism for " + def.machineId());
            assertTrue(zhMechs.add(zh.get(def.uniqueMechanismKey()).getAsString()),
                    "Duplicate ZH unique mechanism for " + def.machineId());
            assertTrue(enPrinciples.add(en.get(def.workingPrincipleKey()).getAsString()),
                    "Duplicate EN working principle for " + def.machineId());
            assertTrue(zhPrinciples.add(zh.get(def.workingPrincipleKey()).getAsString()),
                    "Duplicate ZH working principle for " + def.machineId());
            assertTrue(enRoles.add(en.get(def.industrialRoleKey()).getAsString()),
                    "Duplicate EN industrial role for " + def.machineId());
            assertTrue(zhRoles.add(zh.get(def.industrialRoleKey()).getAsString()),
                    "Duplicate ZH industrial role for " + def.machineId());
        }

        // Explicitly check Large Industrial Assembler vs Large Industrial Macerator differ completely
        MachineTooltipDefinition asm = MachineTooltipRegistry.get(MIB.id("large_industrial_assembler"));
        MachineTooltipDefinition mac = MachineTooltipRegistry.get(MIB.id("large_industrial_macerator"));
        assertNotNull(asm);
        assertNotNull(mac);
        assertNotEquals(zh.get(asm.shortDescriptionKey()).getAsString(), zh.get(mac.shortDescriptionKey()).getAsString());
        assertNotEquals(zh.get(asm.uniqueMechanismKey()).getAsString(), zh.get(mac.uniqueMechanismKey()).getAsString());
        assertNotEquals(zh.get(asm.defaultConditionKey()).getAsString(), zh.get(mac.defaultConditionKey()).getAsString());
    }
}
