package com.mib.modern_industrialization_beyond;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.guideme.GuideMEPageValidator;
import guideme.compiler.tags.RecipeTypeMappingSupplier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ServiceLoader;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class GuideMEValidationTest {
    @Test
    void allGuideMEPagesPassRealMdxAstContextLinksAndParityValidation() throws Exception {
        Path root = Path.of("src/main/resources/assets/modern_industrialization/mi_guidebook");
        assertTrue(Files.isDirectory(root), "GuideME directory must exist: " + root.toAbsolutePath());

        GuideMEPageValidator.ValidationReport report =
                GuideMEPageValidator.validateDirectory(root, null, false);

        assertTrue(report.enPageCount() >= 41, "Expected >= 41 EN pages, got " + report.enPageCount());
        assertEquals(report.enPageCount(), report.zhPageCount(), "EN and ZH page counts must match 1:1");
        assertTrue(report.multiblockShapeTagsChecked() >= 60,
                "Expected >= 60 MultiblockShape tags audited across EN/ZH, got " + report.multiblockShapeTagsChecked());
        assertTrue(report.recipeTagsChecked() >= 12,
                "Expected >= 12 Recipe tags audited across EN/ZH, got " + report.recipeTagsChecked());

        if (!report.passed()) {
            String details = report.issues().stream()
                    .map(GuideMEPageValidator.ValidationIssue::toString)
                    .collect(Collectors.joining("\n"));
            fail("GuideME MDX validation found " + report.issues().size() + " issue(s):\n" + details);
        }
    }

    @Test
    void recipeTypeMappingSupplierServiceRegistrationPresent() {
        boolean foundMib = ServiceLoader.load(RecipeTypeMappingSupplier.class).stream()
                .anyMatch(p -> p.type().getName().equals(
                        "com.mib.modern_industrialization_beyond.client.guideme.MIBRecipeTypeContributions"));
        assertTrue(foundMib, "META-INF/services/guideme.compiler.tags.RecipeTypeMappingSupplier must expose MIBRecipeTypeContributions");
    }
}
