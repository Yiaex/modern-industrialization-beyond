package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.recipe.RecipeFingerprint;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecipeFingerprintTest {
    @Test
    void identicalTokensProduceSameFingerprintAndMutationsChangeIt() {
        var base = List.of("type=modern_industrialization:assembler", "eu=8", "dur=200", "ii:minecraft:iron_ingot*2@1065353216");
        var same = List.of("type=modern_industrialization:assembler", "eu=8", "dur=200", "ii:minecraft:iron_ingot*2@1065353216");
        var mutatedAmount = List.of("type=modern_industrialization:assembler", "eu=8", "dur=200", "ii:minecraft:iron_ingot*4@1065353216");
        var mutatedEu = List.of("type=modern_industrialization:assembler", "eu=16", "dur=200", "ii:minecraft:iron_ingot*2@1065353216");

        assertEquals(RecipeFingerprint.hashCanonicalTokens(base), RecipeFingerprint.hashCanonicalTokens(same));
        assertNotEquals(RecipeFingerprint.hashCanonicalTokens(base), RecipeFingerprint.hashCanonicalTokens(mutatedAmount));
        assertNotEquals(RecipeFingerprint.hashCanonicalTokens(base), RecipeFingerprint.hashCanonicalTokens(mutatedEu));
    }
}
