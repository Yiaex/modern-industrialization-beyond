package com.mib.modern_industrialization_beyond.client.guideme;

import aztech.modern_industrialization.guidebook.MIGuide;
import com.mib.modern_industrialization_beyond.MIB;
import guideme.GuidePage;
import guideme.color.SymbolicColor;
import guideme.compiler.PageCompiler;
import guideme.compiler.ParsedGuidePage;
import guideme.document.block.LytBlock;
import guideme.document.block.LytBlockContainer;
import guideme.document.block.LytDocument;
import guideme.document.block.LytNode;
import guideme.document.block.LytParagraph;
import guideme.document.flow.LytFlowContent;
import guideme.document.flow.LytFlowParent;
import guideme.document.flow.LytFlowSpan;
import guideme.document.flow.LytFlowText;
import guideme.internal.GuideRegistry;
import guideme.internal.MutableGuide;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Live client-side GuideME full compilation verifier.
 * Compiles every loaded page in MI's live {@link MIGuide} through GuideME's real
 * {@link PageCompiler#compile} pipeline and inspects the resulting {@link LytDocument}
 * for any {@link SymbolicColor#ERROR_TEXT} error nodes.
 */
public final class MIBGuideMEClientVerifier {
    public record ClientAuditResult(int totalPages, int mibPages, List<String> errors) {}

    private MIBGuideMEClientVerifier() {}

    public static ClientAuditResult auditLiveGuide() {
        List<String> errors = new ArrayList<>();
        MutableGuide guide = GuideRegistry.getById(MIGuide.ID);
        if (guide == null) {
            errors.add("MIGuide (" + MIGuide.ID + ") is not registered in GuideRegistry");
            return new ClientAuditResult(0, 0, errors);
        }

        int total = 0;
        int mibCount = 0;
        for (ParsedGuidePage parsed : guide.getPages()) {
            total++;
            ResourceLocation id = parsed.getId();
            boolean isMib = id.getPath().startsWith("beyond")
                    || id.getPath().contains("beyond_")
                    || id.getPath().contains("permanent_memory")
                    || id.getPath().equals("lategame/fusion_reactor.md")
                    || id.getPath().equals("lategame/replicator.md")
                    || id.getPath().equals("lategame/quantum_tier.md")
                    || id.getPath().equals("index.md")
                    || id.getPath().equals("endgame.md");
            if (isMib) {
                mibCount++;
            }
            try {
                GuidePage compiled = PageCompiler.compile(guide, guide.getExtensions(), parsed);
                List<String> pageErrors = new ArrayList<>();
                collectErrors(compiled.document(), pageErrors);
                for (String err : pageErrors) {
                    errors.add(id + ": " + err);
                }
            } catch (Exception e) {
                errors.add(id + ": exception during PageCompiler.compile: " + e.getMessage());
            }
        }

        MIB.LOGGER.info("MIB GuideME live client audit complete: totalPages={}, mibPages={}, errors={}",
                total, mibCount, errors.size());
        return new ClientAuditResult(total, mibCount, errors);
    }

    private static void collectErrors(LytNode node, List<String> out) {
        if (node instanceof LytParagraph paragraph) {
            for (LytFlowContent content : paragraph.getContent()) {
                collectFlowErrors(content, out);
            }
        }
        if (node instanceof LytDocument doc) {
            for (LytBlock block : doc.getBlocks()) {
                collectErrors(block, out);
            }
        } else {
            for (LytNode child : node.getChildren()) {
                collectErrors(child, out);
            }
        }
    }

    private static void collectFlowErrors(LytFlowContent content, List<String> out) {
        if (content instanceof LytFlowSpan span) {
            if (span.getStyle() != null && span.getStyle().color() == SymbolicColor.ERROR_TEXT) {
                StringBuilder sb = new StringBuilder();
                extractText(span, sb);
                String text = sb.toString().trim();
                out.add(text.isEmpty() ? "ERROR_TEXT span" : text.replace('\n', ' '));
                return;
            }
            for (LytFlowContent child : span.getChildren()) {
                collectFlowErrors(child, out);
            }
        }
    }

    private static void extractText(LytFlowContent content, StringBuilder sb) {
        if (content instanceof LytFlowText txt) {
            sb.append(txt.getText());
        } else if (content instanceof LytFlowSpan span) {
            for (LytFlowContent child : span.getChildren()) {
                extractText(child, sb);
            }
        }
    }
}
