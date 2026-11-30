package com.mib.modern_industrialization_beyond.guideme;

import aztech.modern_industrialization.MIRegistries;
import aztech.modern_industrialization.compat.rei.machines.MachineCategoryParams;
import aztech.modern_industrialization.compat.rei.machines.ReiMachineRecipes;
import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.init.MIMachineRecipeTypes;
import aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import aztech.modern_industrialization.machines.multiblocks.SimpleMember;
import com.mib.modern_industrialization_beyond.recipe.MIBRecipeTypes;
import guideme.compiler.Frontmatter;
import guideme.compiler.FrontmatterNavigation;
import guideme.compiler.IdUtils;
import guideme.compiler.PageCompiler;
import guideme.compiler.ParsedGuidePage;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import guideme.libs.mdast.mdx.model.MdxJsxFlowElement;
import guideme.libs.mdast.mdx.model.MdxJsxTextElement;
import guideme.libs.mdast.model.MdAstImage;
import guideme.libs.mdast.model.MdAstLink;
import guideme.libs.mdast.model.MdAstNode;
import guideme.libs.mdast.model.MdAstParent;
import guideme.libs.unist.UnistNode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Automated GuideME MDX + registry + recipe + multiblock + link + bilingual parity validator.
 * Uses GuideME's real {@link PageCompiler#parse} AST and {@link IdUtils#resolveLink} rules
 * so every defect is caught with exact file path and 1-based line number.
 */
public final class GuideMEPageValidator {
    public static final String MI_NAMESPACE = "modern_industrialization";
    public static final String GUIDEBOOK_RESOURCE_PREFIX = "assets/modern_industrialization/mi_guidebook/";

    /**
     * Exact set of top-level / block / flow MDX tag names registered by GuideME 21.1.22 DefaultExtensions.
     */
    public static final Set<String> REGISTERED_CONTENT_TAGS = Set.of(
            "div", "a", "Color", "ItemLink", "FloatingImage", "br",
            "Recipe", "RecipeFor", "RecipesFor",
            "ItemGrid", "CategoryIndex", "BlockImage", "ItemImage",
            "Row", "Column", "GameScene", "SubPages",
            "CommandLink", "PlayerName", "KeyBind", "OptionalSection");

    /**
     * Exact set of MDX tag names valid ONLY inside a {@code <GameScene>} element
     * (GuideME DefaultExtensions + Modern Industrialization MultiblockShapeCompiler).
     */
    public static final Set<String> REGISTERED_SCENE_TAGS = Set.of(
            "Entity", "Block", "ImportStructure", "IsometricCamera",
            "BlockAnnotation", "BoxAnnotation", "LineAnnotation",
            "DiamondAnnotation", "BlockAnnotationTemplate", "RemoveBlocks",
            "MultiblockShape");

    public record ValidationIssue(String file, int line, String category, String message) {
        @Override
        public String toString() {
            return "[" + category + "] " + file + ":" + line + " -> " + message;
        }
    }

    public record ValidationReport(
            int totalPagesScanned,
            int enPageCount,
            int zhPageCount,
            int recipeTagsChecked,
            int multiblockShapeTagsChecked,
            int linkRefsChecked,
            int imageRefsChecked,
            List<ValidationIssue> issues) {
        public boolean passed() {
            return issues.isEmpty();
        }
    }

    private GuideMEPageValidator() {}

    /**
     * Validate all GuideME pages directly from a source directory (e.g. for JUnit tests / CI).
     * When {@code runtimeRegistriesAvailable} is false, AST / tag-context / link / image / parity checks run;
     * when {@code recipeManager != null}, full live recipe + handler + controller + item checks also run.
     */
    public static ValidationReport validateDirectory(
            Path guidebookRoot,
            @Nullable RecipeManager recipeManager,
            boolean checkRegistries) throws IOException {
        Map<String, String> pages = new java.util.LinkedHashMap<>();
        try (Stream<Path> stream = Files.walk(guidebookRoot)) {
            List<Path> mdFiles = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".md"))
                    .sorted()
                    .toList();
            for (Path p : mdFiles) {
                String rel = guidebookRoot.relativize(p).toString().replace('\\', '/');
                pages.put(rel, Files.readString(p, StandardCharsets.UTF_8));
            }
        }
        return validatePages(pages, path -> Files.exists(guidebookRoot.resolve(path)) || resourceExistsOnClasspath(path),
                recipeManager, checkRegistries);
    }

    /**
     * Validate a map of relative GuideME page paths (e.g. {@code "beyond/iv_precision.md"},
     * {@code "_zh_cn/beyond/iv_precision.md"}) to markdown content.
     */
    public static ValidationReport validatePages(
            Map<String, String> pagesByRelativePath,
            java.util.function.Predicate<String> assetExists,
            @Nullable RecipeManager recipeManager,
            boolean checkRegistries) {
        List<ValidationIssue> issues = new ArrayList<>();
        Set<String> enPages = new LinkedHashSet<>();
        Set<String> zhPages = new LinkedHashSet<>();

        for (String rel : pagesByRelativePath.keySet()) {
            if (rel.startsWith("_zh_cn/")) {
                zhPages.add(rel.substring("_zh_cn/".length()));
            } else if (!rel.startsWith("_")) {
                enPages.add(rel);
            }
        }

        // 1. Bilingual 1:1 parity
        for (String en : enPages) {
            if (!zhPages.contains(en)) {
                issues.add(new ValidationIssue(en, 1, "BILINGUAL_MISSING_ZH",
                        "English page has no matching _zh_cn/" + en));
            }
        }
        for (String zh : zhPages) {
            if (!enPages.contains(zh)) {
                issues.add(new ValidationIssue("_zh_cn/" + zh, 1, "BILINGUAL_MISSING_EN",
                        "Chinese page has no matching English page " + zh));
            }
        }

        int[] counters = new int[4]; // 0=recipes, 1=shapes, 2=links, 3=images
        Set<RecipeType<?>> supportedRecipeTypes = checkRegistries ? collectSupportedRecipeTypes() : Set.of();

        for (Map.Entry<String, String> entry : pagesByRelativePath.entrySet()) {
            String rel = entry.getKey();
            String content = entry.getValue();
            boolean isZh = rel.startsWith("_zh_cn/");
            String canonicalRel = isZh ? rel.substring("_zh_cn/".length()) : rel;
            ResourceLocation pageId = ResourceLocation.fromNamespaceAndPath(MI_NAMESPACE, canonicalRel);
            String language = isZh ? "zh_cn" : "en_us";

            ParsedGuidePage parsed;
            try {
                parsed = PageCompiler.parse("mib-validator", language, pageId, content);
            } catch (Exception e) {
                issues.add(new ValidationIssue(rel, 1, "MDX_PARSE_ERROR",
                        "GuideME PageCompiler.parse threw exception: " + e.getMessage()));
                continue;
            }

            // 2. Frontmatter checks (navigation icon, parent link, item_ids)
            Frontmatter fm = parsed.getFrontmatter();
            FrontmatterNavigation nav = fm != null ? fm.navigationEntry() : null;
            if (nav != null) {
                if (nav.parent() != null) {
                    counters[2]++;
                    if (!pageExists(nav.parent(), enPages, assetExists)) {
                        issues.add(new ValidationIssue(rel, findLine(content, "parent:"), "BROKEN_PARENT",
                                "Frontmatter navigation parent does not exist: " + nav.parent()));
                    }
                }
                if (checkRegistries && nav.iconItemId() != null) {
                    if (!BuiltInRegistries.ITEM.containsKey(nav.iconItemId())) {
                        issues.add(new ValidationIssue(rel, findLine(content, "icon:"), "MISSING_ITEM",
                                "Frontmatter navigation icon item not registered: " + nav.iconItemId()));
                    }
                }
            }
            if (checkRegistries && fm != null && fm.additionalProperties() != null) {
                Object itemIdsObj = fm.additionalProperties().get("item_ids");
                if (itemIdsObj instanceof List<?> list) {
                    for (Object o : list) {
                        if (o instanceof String s) {
                            ResourceLocation itemId = IdUtils.resolveId(s, MI_NAMESPACE);
                            if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
                                issues.add(new ValidationIssue(rel, findLine(content, s), "MISSING_ITEM",
                                        "Frontmatter item_ids entry not registered: " + itemId));
                            }
                        }
                    }
                }
            }

            // 3. Walk real GuideME AST
            walkAst(parsed.getAstRoot(), rel, pageId, false, enPages, assetExists,
                    recipeManager, checkRegistries, supportedRecipeTypes, counters, issues);
        }

        return new ValidationReport(
                pagesByRelativePath.size(),
                enPages.size(),
                zhPages.size(),
                counters[0],
                counters[1],
                counters[2],
                counters[3],
                Collections.unmodifiableList(issues));
    }

    private static void walkAst(
            UnistNode node,
            String relFile,
            ResourceLocation pageId,
            boolean insideGameScene,
            Set<String> mibEnPages,
            java.util.function.Predicate<String> assetExists,
            @Nullable RecipeManager recipeManager,
            boolean checkRegistries,
            Set<RecipeType<?>> supportedRecipeTypes,
            int[] counters,
            List<ValidationIssue> issues) {
        int line = lineOf(node);

        if (node instanceof MdxJsxElementFields jsx) {
            String tag = jsx.name();
            if (tag == null || tag.isEmpty()) {
                issues.add(new ValidationIssue(relFile, line, "INVALID_MDX_TAG", "Anonymous JSX fragment is unsupported"));
                return;
            }

            boolean nextInsideScene = insideGameScene;
            if (insideGameScene) {
                if (!REGISTERED_SCENE_TAGS.contains(tag)) {
                    issues.add(new ValidationIssue(relFile, line, "UNREGISTERED_SCENE_TAG",
                            "Tag <" + tag + "> is not registered as a GuideME SceneElementTagCompiler"));
                }
            } else {
                if (REGISTERED_SCENE_TAGS.contains(tag)) {
                    issues.add(new ValidationIssue(relFile, line, "UNHANDLED_BLOCK_CONTEXT",
                            "Scene element <" + tag + "> must be nested inside <GameScene>, not block/flow context"));
                } else if (!REGISTERED_CONTENT_TAGS.contains(tag)) {
                    issues.add(new ValidationIssue(relFile, line, "UNREGISTERED_MDX_TAG",
                            "Tag <" + tag + "> is not registered in GuideME DefaultExtensions"));
                }
                if ("GameScene".equals(tag)) {
                    nextInsideScene = true;
                }
            }

            // Specific semantic checks for key MDX components
            if ("Recipe".equals(tag)) {
                counters[0]++;
                String idAttr = jsx.getAttributeString("id", null);
                if (idAttr == null || idAttr.isBlank()) {
                    issues.add(new ValidationIssue(relFile, line, "MISSING_ATTR", "<Recipe> missing required 'id' attribute"));
                } else if (checkRegistries && recipeManager != null) {
                    ResourceLocation recipeId = IdUtils.resolveId(idAttr, MI_NAMESPACE);
                    Optional<RecipeHolder<?>> holderOpt = recipeManager.byKey(recipeId);
                    if (holderOpt.isEmpty()) {
                        issues.add(new ValidationIssue(relFile, line, "MISSING_RECIPE",
                                "<Recipe> references non-existent recipe: " + recipeId));
                    } else {
                        RecipeType<?> type = holderOpt.get().value().getType();
                        if (!supportedRecipeTypes.contains(type)) {
                            issues.add(new ValidationIssue(relFile, line, "NO_RECIPE_HANDLER",
                                    "No GuideME RecipeTypeMapping registered for recipe " + recipeId
                                            + " (type=" + BuiltInRegistries.RECIPE_TYPE.getKey(type) + ")"));
                        } else if (holderOpt.get().value() instanceof aztech.modern_industrialization.machines.recipe.MachineRecipe mr
                                && !hasMatchingReiCategory(mr)) {
                            issues.add(new ValidationIssue(relFile, line, "MISSING_REI_CATEGORY",
                                    "MachineRecipe " + recipeId + " (type=" + BuiltInRegistries.RECIPE_TYPE.getKey(type)
                                            + ", eu=" + mr.eu + ") has no matching MachineCategoryParams predicate in ReiMachineRecipes.categories"));
                        }
                    }
                }
            } else if ("RecipeFor".equals(tag) || "RecipesFor".equals(tag)
                    || "ItemImage".equals(tag) || "ItemLink".equals(tag)) {
                String idAttr = jsx.getAttributeString("id", null);
                if (idAttr == null || idAttr.isBlank()) {
                    issues.add(new ValidationIssue(relFile, line, "MISSING_ATTR", "<" + tag + "> missing required 'id' attribute"));
                } else if (checkRegistries) {
                    ResourceLocation itemId = IdUtils.resolveId(idAttr, MI_NAMESPACE);
                    if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
                        issues.add(new ValidationIssue(relFile, line, "MISSING_ITEM",
                                "<" + tag + "> references non-existent item: " + itemId));
                    }
                }
            } else if ("BlockImage".equals(tag)) {
                String idAttr = jsx.getAttributeString("id", null);
                if (idAttr == null || idAttr.isBlank()) {
                    issues.add(new ValidationIssue(relFile, line, "MISSING_ATTR", "<BlockImage> missing required 'id' attribute"));
                } else if (checkRegistries) {
                    ResourceLocation blockId = IdUtils.resolveId(idAttr, MI_NAMESPACE);
                    if (!BuiltInRegistries.BLOCK.containsKey(blockId)) {
                        issues.add(new ValidationIssue(relFile, line, "MISSING_BLOCK",
                                "<BlockImage> references non-existent block: " + blockId));
                    }
                }
            } else if ("MultiblockShape".equals(tag)) {
                counters[1]++;
                String ctrlAttr = jsx.getAttributeString("controller", null);
                if (ctrlAttr == null || ctrlAttr.isBlank()) {
                    issues.add(new ValidationIssue(relFile, line, "MISSING_ATTR",
                            "<MultiblockShape> missing required 'controller' attribute"));
                } else if (checkRegistries) {
                    ResourceLocation ctrlId = IdUtils.resolveId(ctrlAttr, MI_NAMESPACE);
                    if (!BuiltInRegistries.BLOCK.containsKey(ctrlId)) {
                        issues.add(new ValidationIssue(relFile, line, "MISSING_CONTROLLER",
                                "<MultiblockShape> controller block not registered: " + ctrlId));
                    } else {
                        Block block = BuiltInRegistries.BLOCK.get(ctrlId);
                        if (!(block instanceof MachineBlock mb)
                                || !(mb.getBlockEntityInstance() instanceof MultiblockMachineBlockEntity mbe)) {
                            issues.add(new ValidationIssue(relFile, line, "INVALID_CONTROLLER",
                                    "<MultiblockShape> controller is not an MI MultiblockMachineBlockEntity: " + ctrlId));
                        } else {
                            ShapeTemplate shape = mbe.getActiveShape();
                            if (shape == null || shape.simpleMembers.isEmpty()) {
                                issues.add(new ValidationIssue(relFile, line, "EMPTY_SHAPE",
                                        "<MultiblockShape> active ShapeTemplate is empty for: " + ctrlId));
                            } else {
                                for (SimpleMember m : shape.simpleMembers.values()) {
                                    if (m == null || m.getPreviewState() == null) {
                                        issues.add(new ValidationIssue(relFile, line, "NULL_PREVIEW_STATE",
                                                "<MultiblockShape> has null SimpleMember preview state for: " + ctrlId));
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (jsx.children() != null) {
                for (UnistNode child : jsx.children()) {
                    walkAst(child, relFile, pageId, nextInsideScene, mibEnPages, assetExists,
                            recipeManager, checkRegistries, supportedRecipeTypes, counters, issues);
                }
            }
            return;
        }

        if (node instanceof MdAstLink link) {
            if (link.url != null && !link.url.isBlank()
                    && !link.url.startsWith("http://") && !link.url.startsWith("https://")
                    && !link.url.startsWith("#")) {
                counters[2]++;
                String targetUrl = link.url;
                int hashIdx = targetUrl.indexOf('#');
                if (hashIdx >= 0) {
                    targetUrl = targetUrl.substring(0, hashIdx);
                }
                if (!targetUrl.isEmpty()) {
                    try {
                        ResourceLocation resolved = IdUtils.resolveLink(targetUrl, pageId);
                        if (!pageExists(resolved, mibEnPages, assetExists)) {
                            issues.add(new ValidationIssue(relFile, line, "BROKEN_LINK",
                                    "Markdown link '" + link.url + "' resolved to missing page: " + resolved));
                        }
                    } catch (Exception e) {
                        issues.add(new ValidationIssue(relFile, line, "INVALID_LINK",
                                "Invalid link '" + link.url + "': " + e.getMessage()));
                    }
                }
            }
        }

        if (node instanceof MdAstImage image) {
            if (image.url != null && !image.url.isBlank()) {
                counters[3]++;
                try {
                    ResourceLocation resolved = IdUtils.resolveLink(image.url, pageId);
                    if (!assetExists.test(resolved.getPath())) {
                        issues.add(new ValidationIssue(relFile, line, "MISSING_IMAGE",
                                "Image '" + image.url + "' not found at: " + resolved));
                    }
                } catch (Exception e) {
                    issues.add(new ValidationIssue(relFile, line, "INVALID_IMAGE",
                            "Invalid image link '" + image.url + "': " + e.getMessage()));
                }
            }
        }

        if (node instanceof MdAstParent<?> parent && parent.children() != null) {
            for (UnistNode child : parent.children()) {
                walkAst(child, relFile, pageId, insideGameScene, mibEnPages, assetExists,
                        recipeManager, checkRegistries, supportedRecipeTypes, counters, issues);
            }
        }
    }

    private static Set<RecipeType<?>> collectSupportedRecipeTypes() {
        Set<RecipeType<?>> supported = new LinkedHashSet<>();
        supported.add(RecipeType.CRAFTING);
        supported.add(RecipeType.SMELTING);
        supported.add(RecipeType.BLASTING);
        supported.add(RecipeType.SMITHING);
        supported.add(MIRegistries.FORGE_HAMMER_RECIPE_TYPE.get());
        supported.addAll(MIMachineRecipeTypes.getRecipeTypes());
        supported.addAll(MIBRecipeTypes.all());
        return supported;
    }

    public static boolean hasMatchingReiCategory(
            aztech.modern_industrialization.machines.recipe.MachineRecipe recipe) {
        for (MachineCategoryParams p : ReiMachineRecipes.categories.values()) {
            if (p.recipeType == recipe.getType() && p.recipePredicate.test(recipe)) {
                return true;
            }
        }
        return false;
    }

    private static boolean pageExists(
            ResourceLocation resolved,
            Set<String> mibEnPages,
            java.util.function.Predicate<String> assetExists) {
        if (!MI_NAMESPACE.equals(resolved.getNamespace())) {
            return resourceExistsOnClasspath("assets/" + resolved.getNamespace() + "/mi_guidebook/" + resolved.getPath());
        }
        return mibEnPages.contains(resolved.getPath()) || assetExists.test(resolved.getPath());
    }

    public static boolean resourceExistsOnClasspath(String relOrFull) {
        String fullPath = relOrFull.startsWith("assets/") ? relOrFull : GUIDEBOOK_RESOURCE_PREFIX + relOrFull;
        try (InputStream in = GuideMEPageValidator.class.getClassLoader().getResourceAsStream(fullPath)) {
            return in != null;
        } catch (IOException e) {
            return false;
        }
    }

    private static int lineOf(UnistNode node) {
        if (node != null && node.position() != null && node.position().start() != null) {
            return node.position().start().line();
        }
        return 1;
    }

    private static int findLine(String content, String needle) {
        String[] lines = content.split("\r?\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].contains(needle)) {
                return i + 1;
            }
        }
        return 1;
    }
}
