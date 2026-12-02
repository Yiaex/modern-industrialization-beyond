package com.mib.modern_industrialization_beyond.client.structure;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.textures.FluidSpriteCache;

/** Records vertices until a model draw completes. */
// Adapted from Yiaex/multiblock-viewer (MIT); see project LICENSE.
final class PreviewVertices implements VertexConsumer {
    private static final class Vertex {
        float x, y, z, u, v;
        float nx = 0, ny = 1, nz = 0;
        int r = 255, g = 255, b = 255, a = 255;
        int light = LightTexture.FULL_BRIGHT, overlay = OverlayTexture.NO_OVERLAY;
    }

    private final List<Vertex> vertices = new ArrayList<>();
    private final int x;
    private final int y;
    private final int z;
    private Vertex last;
    private Set<TextureAtlasSprite> sprites = Set.of();

    PreviewVertices(BlockPos pos) {
        x = pos.getX() & 15;
        y = pos.getY() & 15;
        z = pos.getZ() & 15;
    }

    static PreviewVertices liquid(PreviewWorld world, BlockPos pos) {
        var mesh = new PreviewVertices(pos);
        mesh.sprites = Arrays.stream(FluidSpriteCache.getFluidSprites(world, pos, world.getFluidState(pos)))
                .filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
        Minecraft.getInstance().getBlockRenderer().renderLiquid(pos, world, mesh,
                world.getBlockState(pos), world.getFluidState(pos));
        if (mesh.vertices.size() % 4 != 0) {
            throw new IllegalArgumentException("Fluid renderer emitted an incomplete quad");
        }
        return mesh;
    }

    void markSpritesVisible() {
        PreviewFluidSprites.markVisible(sprites);
    }

    boolean isEmpty() {
        return vertices.isEmpty();
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        last = new Vertex();
        last.x = x - this.x;
        last.y = y - this.y;
        last.z = z - this.z;
        vertices.add(last);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        last.r = r;
        last.g = g;
        last.b = b;
        last.a = a;
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        last.u = u;
        last.v = v;
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        last.overlay = u | v << 16;
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        last.light = u | v << 16;
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        last.nx = x;
        last.ny = y;
        last.nz = z;
        return this;
    }

    void draw(PoseStack.Pose pose, VertexConsumer output) {
        for (var vertex : vertices) {
            output.addVertex(pose, vertex.x, vertex.y, vertex.z).setColor(vertex.r, vertex.g, vertex.b, vertex.a)
                    .setUv(vertex.u, vertex.v).setOverlay(vertex.overlay).setLight(vertex.light)
                    .setNormal(pose, vertex.nx, vertex.ny, vertex.nz);
        }
    }
}
