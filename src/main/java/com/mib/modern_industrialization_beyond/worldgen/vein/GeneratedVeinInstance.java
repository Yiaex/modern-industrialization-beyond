package com.mib.modern_industrialization_beyond.worldgen.vein;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Immutable, deterministic 3D vein realization for a single 3x3-chunk (48x48 block) region.
 *
 * Guarantees:
 * - Strict containment inside the 48x48 region footprint (with smooth organic taper near edges,
 *   never harsh chunk-border clipping).
 * - Multi-lobe tilted ellipsoids + smooth 3D value-noise undulation + localized rare enrichment nodes.
 * - Vertical and core-to-rim mineral zoning (primary heart, secondary mantle, byproduct fringe,
 *   rare/ultra-rare enrichment pockets).
 * - Pure coordinate-keyed sampling: chunk generation order has ZERO effect on final block output.
 */
public final class GeneratedVeinInstance {
    public record VeinLobe(
            double cx, double cy, double cz,
            double rx, double ry, double rz,
            double cosYaw, double sinYaw,
            double densityFactor) {

        /** Returns normalized squared distance (<= 1.0 is inside lobe). */
        public double normalizedDistSq(double x, double y, double z) {
            double dx = x - cx;
            double dy = y - cy;
            double dz = z - cz;
            double lx = dx * cosYaw + dz * sinYaw;
            double lz = -dx * sinYaw + dz * cosYaw;
            double nx = lx / rx;
            double ny = dy / ry;
            double nz = lz / rz;
            return nx * nx + ny * ny + nz * nz;
        }
    }

    public record EnrichmentNode(double cx, double cy, double cz, double radiusSq) {
        public boolean contains(double x, double y, double z) {
            double dx = x - cx;
            double dy = y - cy;
            double dz = z - cz;
            return (dx * dx + dy * dy + dz * dz) <= radiusSq;
        }
    }

    public enum OreTier {
        PRIMARY, SECONDARY, BYPRODUCT, RARE, ULTRA_RARE
    }

    public record OreSample(VeinOreEntry entry, OreTier tier) {}

    private final VeinRegionCoord region;
    private final long seed;
    @Nullable
    private final VeinDefinition definition;
    private final int centerX;
    private final int centerY;
    private final int centerZ;
    private final int minX;
    private final int maxX;
    private final int minY;
    private final int maxY;
    private final int minZ;
    private final int maxZ;
    private final double richness;
    private final double effectiveDensity;
    private final List<VeinLobe> lobes;
    private final List<EnrichmentNode> rareNodes;

    private GeneratedVeinInstance(
            VeinRegionCoord region,
            long seed,
            @Nullable VeinDefinition definition,
            int centerX, int centerY, int centerZ,
            int minX, int maxX, int minY, int maxY, int minZ, int maxZ,
            double richness,
            double effectiveDensity,
            List<VeinLobe> lobes,
            List<EnrichmentNode> rareNodes) {
        this.region = region;
        this.seed = seed;
        this.definition = definition;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
        this.minX = minX;
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;
        this.minZ = minZ;
        this.maxZ = maxZ;
        this.richness = richness;
        this.effectiveDensity = effectiveDensity;
        this.lobes = Collections.unmodifiableList(lobes);
        this.rareNodes = Collections.unmodifiableList(rareNodes);
    }

    public static GeneratedVeinInstance empty(VeinRegionCoord region, long seed) {
        return new GeneratedVeinInstance(
                region, seed, null,
                region.centerBlockX(), 0, region.centerBlockZ(),
                0, -1, 0, -1, 0, -1,
                0.0, 0.0, List.of(), List.of());
    }

    public static GeneratedVeinInstance generate(
            VeinRegionCoord region,
            long seed,
            VeinDefinition def,
            double scaleMultiplier,
            double densityMultiplier) {
        long s = VeinHashMath.mix64(seed ^ 0x517cc1b727220a95L);
        VeinShapeType shape = def.shapeType();

        // Anchor center inside central 20x20 of the 48x48 region so lobes freely span multiple chunks
        // inside the 3x3 region without hard outer-boundary truncation.
        int offsetX = VeinHashMath.toRangeInt(s = VeinHashMath.mix64(s), -9, 9);
        int offsetZ = VeinHashMath.toRangeInt(s = VeinHashMath.mix64(s), -9, 9);
        int cx = region.centerBlockX() + offsetX;
        int cz = region.centerBlockZ() + offsetZ;

        int safeMinY = def.minY() + Math.min(6, Math.max(2, (def.maxY() - def.minY()) / 4));
        int safeMaxY = def.maxY() - Math.min(6, Math.max(2, (def.maxY() - def.minY()) / 4));
        int cy = VeinHashMath.toRangeInt(s = VeinHashMath.mix64(s), safeMinY, Math.max(safeMinY, safeMaxY));

        double richness = 0.78 + VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 0.54; // 0.78 .. 1.32
        double effectiveDensity = Math.min(0.88, Math.max(0.08, def.baseDensity() * densityMultiplier * richness));

        List<VeinLobe> lobes = new ArrayList<>(shape.lobeCount);
        int bbMinX = Integer.MAX_VALUE, bbMaxX = Integer.MIN_VALUE;
        int bbMinY = Integer.MAX_VALUE, bbMaxY = Integer.MIN_VALUE;
        int bbMinZ = Integer.MAX_VALUE, bbMaxZ = Integer.MIN_VALUE;

        int regMinX = region.minBlockX() + 1;
        int regMaxX = region.maxBlockX() - 1;
        int regMinZ = region.minBlockZ() + 1;
        int regMaxZ = region.maxBlockZ() - 1;

        for (int i = 0; i < shape.lobeCount; i++) {
            double hRad = (shape.minHorizontalRadius
                    + VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * (shape.maxHorizontalRadius - shape.minHorizontalRadius))
                    * scaleMultiplier;
            double hRadZ = hRad * (0.60 + VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 0.55);
            double vRad = (shape.minVerticalRadius
                    + VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * (shape.maxVerticalRadius - shape.minVerticalRadius))
                    * scaleMultiplier;

            double lcx = cx + (i == 0 ? 0.0 : (VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 2.0 - 1.0) * 11.0);
            double lcz = cz + (i == 0 ? 0.0 : (VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 2.0 - 1.0) * 11.0);
            double lcy = cy + (i == 0 ? 0.0 : (VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 2.0 - 1.0) * Math.max(3.0, vRad * 0.7));

            // Keep lobe centers well inside the 48x48 region
            lcx = Math.max(regMinX + 4, Math.min(regMaxX - 4, lcx));
            lcz = Math.max(regMinZ + 4, Math.min(regMaxZ - 4, lcz));
            lcy = Math.max(def.minY() + 2, Math.min(def.maxY() - 2, lcy));

            double yaw = VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * Math.PI;
            double lobeDensity = i == 0 ? 1.05 : (0.72 + VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 0.35);

            lobes.add(new VeinLobe(lcx, lcy, lcz, hRad, vRad, hRadZ, Math.cos(yaw), Math.sin(yaw), lobeDensity));

            double maxH = Math.max(hRad, hRadZ) * (1.0 + shape.noiseAmplitude);
            double maxV = vRad * (1.0 + shape.noiseAmplitude);
            bbMinX = Math.min(bbMinX, (int) Math.floor(lcx - maxH));
            bbMaxX = Math.max(bbMaxX, (int) Math.ceil(lcx + maxH));
            bbMinY = Math.min(bbMinY, (int) Math.floor(lcy - maxV));
            bbMaxY = Math.max(bbMaxY, (int) Math.ceil(lcy + maxV));
            bbMinZ = Math.min(bbMinZ, (int) Math.floor(lcz - maxH));
            bbMaxZ = Math.max(bbMaxZ, (int) Math.ceil(lcz + maxH));
        }

        // Clamp bounding box strictly inside the 3x3 region & vein height limits
        bbMinX = Math.max(region.minBlockX(), bbMinX);
        bbMaxX = Math.min(region.maxBlockX(), bbMaxX);
        bbMinZ = Math.max(region.minBlockZ(), bbMinZ);
        bbMaxZ = Math.min(region.maxBlockZ(), bbMaxZ);
        bbMinY = Math.max(def.minY(), bbMinY);
        bbMaxY = Math.min(def.maxY(), bbMaxY);

        // 2-3 localized high-grade rare enrichment pockets anchored inside lobes
        int nodeCount = 2 + (int) (VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 2.0);
        List<EnrichmentNode> rareNodes = new ArrayList<>(nodeCount);
        for (int n = 0; n < nodeCount; n++) {
            VeinLobe host = lobes.get(n % lobes.size());
            double nx = host.cx + (VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 2.0 - 1.0) * host.rx * 0.45;
            double ny = host.cy + (VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 2.0 - 1.0) * host.ry * 0.45;
            double nz = host.cz + (VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 2.0 - 1.0) * host.rz * 0.45;
            double nr = 2.6 + VeinHashMath.toUnitDouble(s = VeinHashMath.mix64(s)) * 1.8;
            rareNodes.add(new EnrichmentNode(nx, ny, nz, nr * nr));
        }

        return new GeneratedVeinInstance(
                region, seed, def,
                cx, cy, cz,
                bbMinX, bbMaxX, bbMinY, bbMaxY, bbMinZ, bbMaxZ,
                richness, effectiveDensity, lobes, rareNodes);
    }

    public boolean isEmpty() {
        return definition == null;
    }

    public VeinRegionCoord region() { return region; }
    public long seed() { return seed; }
    @Nullable
    public VeinDefinition definition() { return definition; }
    public int centerX() { return centerX; }
    public int centerY() { return centerY; }
    public int centerZ() { return centerZ; }
    public int minX() { return minX; }
    public int maxX() { return maxX; }
    public int minY() { return minY; }
    public int maxY() { return maxY; }
    public int minZ() { return minZ; }
    public int maxZ() { return maxZ; }
    public double richness() { return richness; }
    public List<VeinLobe> lobes() { return lobes; }

    public boolean intersectsChunk(int chunkX, int chunkZ) {
        if (isEmpty()) return false;
        int cMinX = chunkX << 4;
        int cMaxX = cMinX + 15;
        int cMinZ = chunkZ << 4;
        int cMaxZ = cMinZ + 15;
        return maxX >= cMinX && minX <= cMaxX && maxZ >= cMinZ && minZ <= cMaxZ;
    }

    /**
     * Pure deterministic mineral sampler for world coordinate (x, y, z).
     * Never depends on chunk generation order or mutable RNG state.
     */
    @Nullable
    public OreSample sampleBlock(int x, int y, int z) {
        if (definition == null) return null;
        if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) {
            return null;
        }

        // Smooth edge taper within 3 blocks of the 48x48 region perimeter prevents abrupt border seams
        int edgeDist = Math.min(
                Math.min(x - region.minBlockX(), region.maxBlockX() - x),
                Math.min(z - region.minBlockZ(), region.maxBlockZ() - z));
        if (edgeDist < 0) return null;
        double borderTaper = edgeDist >= 3 ? 1.0 : (edgeDist + 0.5) / 3.5;

        // Evaluate overlapping lobes
        double bestDistSq = Double.MAX_VALUE;
        double bestDensityFactor = 0.0;
        for (VeinLobe lobe : lobes) {
            double dSq = lobe.normalizedDistSq(x + 0.5, y + 0.5, z + 0.5);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                bestDensityFactor = lobe.densityFactor;
            }
        }
        if (bestDistSq > 1.65) {
            return null;
        }

        // Organic 3D noise boundary perturbation
        double noise = VeinHashMath.smoothNoise3D(seed ^ 0x3c6ef372fe94f82bL, x * 0.14, y * 0.18, z * 0.14);
        double effectiveDistSq = bestDistSq + noise * definition.shapeType().noiseAmplitude;
        if (effectiveDistSq > 1.0) {
            return null;
        }

        // Smooth core-to-rim density falloff
        double radialStrength = Math.max(0.0, 1.0 - Math.sqrt(Math.max(0.0, effectiveDistSq)));
        double placeChance = effectiveDensity * bestDensityFactor * borderTaper * (0.35 + 0.85 * radialStrength);

        long h1 = VeinHashMath.blockSeed(seed, x, y, z);
        if (VeinHashMath.toUnitDouble(h1) > placeChance) {
            return null;
        }

        // Check localized rare-enrichment pockets first
        boolean inRareNode = false;
        for (EnrichmentNode node : rareNodes) {
            if (node.contains(x + 0.5, y + 0.5, z + 0.5)) {
                inRareNode = true;
                break;
            }
        }

        long h2 = VeinHashMath.mix64(h1 ^ 0xa54ff53a5f1d36f1L);
        double tierRoll = VeinHashMath.toUnitDouble(h2);

        // Vertical relative position in vein [0=bottom, 1=top] for subtle geological stratification
        double yFrac = (maxY > minY) ? (double) (y - minY) / (double) (maxY - minY) : 0.5;
        long h3 = VeinHashMath.mix64(h2 ^ 0x9b05688c2b3e6c1fL);

        if (inRareNode) {
            if (!definition.ultraRareOres().isEmpty() && tierRoll < 0.08) {
                return new OreSample(pickWeighted(definition.ultraRareOres(), h3), OreTier.ULTRA_RARE);
            }
            if (!definition.rareOres().isEmpty() && tierRoll < 0.42) {
                return new OreSample(pickWeighted(definition.rareOres(), h3), OreTier.RARE);
            }
        }

        // Core vs Rim & vertical stratification
        double primaryShare = radialStrength > 0.35 ? 0.62 : 0.34;
        double secondaryShare = (yFrac > 0.60 ? 0.34 : 0.24);
        double byproductShare = radialStrength <= 0.35 ? 0.28 : 0.11;
        double rareShare = 0.025;
        double ultraRareShare = 0.005;

        if (!definition.ultraRareOres().isEmpty() && tierRoll < ultraRareShare) {
            return new OreSample(pickWeighted(definition.ultraRareOres(), h3), OreTier.ULTRA_RARE);
        }
        tierRoll -= ultraRareShare;
        if (!definition.rareOres().isEmpty() && tierRoll < rareShare) {
            return new OreSample(pickWeighted(definition.rareOres(), h3), OreTier.RARE);
        }
        tierRoll -= rareShare;
        if (!definition.byproductOres().isEmpty() && tierRoll < byproductShare) {
            return new OreSample(pickWeighted(definition.byproductOres(), h3), OreTier.BYPRODUCT);
        }
        tierRoll -= byproductShare;
        if (!definition.secondaryOres().isEmpty() && tierRoll < secondaryShare) {
            return new OreSample(pickWeighted(definition.secondaryOres(), h3), OreTier.SECONDARY);
        }
        if (!definition.primaryOres().isEmpty()) {
            return new OreSample(pickWeighted(definition.primaryOres(), h3), OreTier.PRIMARY);
        }
        if (!definition.secondaryOres().isEmpty()) {
            return new OreSample(pickWeighted(definition.secondaryOres(), h3), OreTier.SECONDARY);
        }
        return null;
    }

    private static VeinOreEntry pickWeighted(List<VeinOreEntry> list, long hash) {
        if (list.size() == 1) return list.getFirst();
        int total = 0;
        for (VeinOreEntry e : list) total += e.weight();
        int roll = VeinHashMath.toRangeInt(hash, 0, total - 1);
        for (VeinOreEntry e : list) {
            roll -= e.weight();
            if (roll < 0) return e;
        }
        return list.getLast();
    }
}
