package com.mib.modern_industrialization_beyond.client.structure;

import com.mib.modern_industrialization_beyond.config.MIBClientConfig;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureDiagnostic;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Pure client-side zero-entity 5-state in-world multiblock hologram renderer.
 *
 * 5 Visual Diagnostic States (color + wireframe shape cues for colorblind readability):
 * - CORRECT:         Soft green wireframe (can be hidden cleanly)
 * - MISSING:         Translucent blue real-block ghost model + blue outline
 * - WRONG_BLOCK / AIR_BLOCKED: Bold pulsing red wireframe + inner inset box
 * - WRONG_TIER / WRONG_ORIENTATION: Bold amber/yellow wireframe
 * - OPTIONAL_MODULE: Violet/purple inset wireframe
 */
public final class WorldHologramRenderer {
    private WorldHologramRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (!HologramProjectionManager.isActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }

        int maxDist = MIBClientConfig.SPEC.isLoaded()
                ? MIBClientConfig.INSTANCE.hologramMaxRenderDistance.getAsInt()
                : 64;
        BlockPos anchor = HologramProjectionManager.getAnchorPos();
        if (mc.player.position().distanceToSqr(Vec3.atCenterOf(anchor)) > (double) maxDist * maxDist) {
            return;
        }

        StructureDiagnostic.ScanResult scan = HologramProjectionManager.getOrRefreshScan(level);
        UnifiedMultiblockDefinition def = HologramProjectionManager.getDefinition();
        StructureVariant variant = HologramProjectionManager.getVariant();
        if (scan == null || def == null || variant == null) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        BlockRenderDispatcher blockRenderer = mc.getBlockRenderer();

        float pulse = 0.72f + 0.28f * (float) Math.sin(level.getGameTime() * 0.25);
        float alpha = HologramProjectionManager.getOpacity();

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        // Pass 1: Translucent real-block ghosts for MISSING cells
        for (StructureDiagnostic.CellResult cr : scan.allCells()) {
            if (!passesLayerFilter(cr.relativePos().getY())) continue;
            if (cr.status() != StructureDiagnostic.CellStatus.MISSING) continue;

            StructureCell cell = variant.cells().get(cr.relativePos());
            if (cell == null || cell.requiredAir()) continue;
            BlockState ghostState = resolvePreviewState(def, cell);
            if (ghostState.isAir()) continue;

            BlockPos wp = cr.worldPos();
            poseStack.pushPose();
            poseStack.translate(wp.getX() + 0.08, wp.getY() + 0.08, wp.getZ() + 0.08);
            poseStack.scale(0.84f, 0.84f, 0.84f);
            blockRenderer.renderSingleBlock(
                    ghostState, poseStack, buffers,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY, RenderType.translucent());
            poseStack.popPose();
        }

        // Pass 2: 5-state diagnostic line wireframes
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (StructureDiagnostic.CellResult cr : scan.allCells()) {
            if (!passesLayerFilter(cr.relativePos().getY())) continue;
            if (cr.status() == StructureDiagnostic.CellStatus.CORRECT && HologramProjectionManager.isHideCorrect()) {
                continue;
            }
            BlockPos wp = cr.worldPos();
            double x0 = wp.getX(), y0 = wp.getY(), z0 = wp.getZ();
            double x1 = x0 + 1.0, y1 = y0 + 1.0, z1 = z0 + 1.0;

            switch (cr.status()) {
                case CORRECT -> {
                    LevelRenderer.renderLineBox(poseStack, lines,
                            x0 + 0.03, y0 + 0.03, z0 + 0.03, x1 - 0.03, y1 - 0.03, z1 - 0.03,
                            0.20f, 0.90f, 0.35f, Math.min(0.45f, alpha));
                }
                case MISSING -> {
                    LevelRenderer.renderLineBox(poseStack, lines,
                            x0 + 0.02, y0 + 0.02, z0 + 0.02, x1 - 0.02, y1 - 0.02, z1 - 0.02,
                            0.22f, 0.65f, 1.00f, Math.min(0.95f, alpha + 0.3f));
                }
                case WRONG_BLOCK, AIR_BLOCKED -> {
                    LevelRenderer.renderLineBox(poseStack, lines,
                            x0 - 0.01, y0 - 0.01, z0 - 0.01, x1 + 0.01, y1 + 0.01, z1 + 0.01,
                            1.00f, 0.18f, 0.18f, pulse);
                    // Secondary inner box for clear visual distinction even for colorblind players
                    LevelRenderer.renderLineBox(poseStack, lines,
                            x0 + 0.20, y0 + 0.20, z0 + 0.20, x1 - 0.20, y1 - 0.20, z1 - 0.20,
                            1.00f, 0.45f, 0.20f, pulse);
                }
                case WRONG_TIER, WRONG_ORIENTATION -> {
                    LevelRenderer.renderLineBox(poseStack, lines,
                            x0 + 0.01, y0 + 0.01, z0 + 0.01, x1 - 0.01, y1 - 0.01, z1 - 0.01,
                            1.00f, 0.82f, 0.15f, 0.92f);
                }
                case OPTIONAL_MODULE -> {
                    LevelRenderer.renderLineBox(poseStack, lines,
                            x0 + 0.08, y0 + 0.08, z0 + 0.08, x1 - 0.08, y1 - 0.08, z1 - 0.08,
                            0.78f, 0.35f, 1.00f, 0.85f);
                }
            }
        }

        poseStack.popPose();
        buffers.endBatch();
    }

    private static boolean passesLayerFilter(int relY) {
        return switch (HologramProjectionManager.getLayerMode()) {
            case FULL -> true;
            case SINGLE_LAYER -> relY == HologramProjectionManager.getActiveLayerY();
            case CUMULATIVE -> relY <= HologramProjectionManager.getActiveLayerY();
        };
    }

    private static BlockState resolvePreviewState(UnifiedMultiblockDefinition def, StructureCell cell) {
        if (!def.isVanillaAdapted()) {
            var tier = HologramProjectionManager.getTargetTier();
            if (cell.role() == StructureSlotRole.CASING) {
                return ModuleBlocks.getCasingBlock(tier).defaultBlockState();
            }
            if (cell.role() == StructureSlotRole.PARALLEL_CORE) {
                return ModuleBlocks.getParallelCore(tier).get().defaultBlockState();
            }
            if (cell.role() == StructureSlotRole.PROCESSOR && tier.isMultithreadingAllowed()) {
                return ModuleBlocks.getMulticoreProcessor(tier).get().defaultBlockState();
            }
        }
        return cell.previewState();
    }
}
