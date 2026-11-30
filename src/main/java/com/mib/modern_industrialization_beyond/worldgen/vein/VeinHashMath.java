package com.mib.modern_industrialization_beyond.worldgen.vein;

/**
 * Pure, stateless, thread-safe 64-bit SplitMix64 hashing & smooth 3D value noise utilities
 * guaranteeing 100% deterministic, chunk-order-independent vein and fluid reservoir generation.
 */
public final class VeinHashMath {
    private static final long FNV_OFFSET = 0xcbf29ce484222325L;
    private static final long FNV_PRIME = 0x100000001b3L;

    private VeinHashMath() {}

    public static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    public static long stableStringHash64(String s) {
        long h = FNV_OFFSET;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= FNV_PRIME;
        }
        return mix64(h);
    }

    public static long regionSeed(long worldSeed, String dimensionKey, int regionX, int regionZ, long salt) {
        long h = worldSeed ^ stableStringHash64(dimensionKey) ^ salt;
        h = mix64(h + regionX * 0x9e3779b97f4a7c15L);
        h = mix64(h + regionZ * 0xbf58476d1ce4e5b9L);
        return mix64(h);
    }

    public static long blockSeed(long veinSeed, int x, int y, int z) {
        long h = veinSeed ^ (x * 0x9e3779b97f4a7c15L);
        h = mix64(h ^ (y * 0xbf58476d1ce4e5b9L));
        h = mix64(h ^ (z * 0x94d049bb133111ebL));
        return h;
    }

    /** Uniform double in [0.0, 1.0). */
    public static double toUnitDouble(long hash) {
        return ((hash >>> 11) * 0x1.0p-53d);
    }

    /** Uniform int in [minInclusive, maxInclusive]. */
    public static int toRangeInt(long hash, int minInclusive, int maxInclusive) {
        if (maxInclusive <= minInclusive) return minInclusive;
        long span = (long) maxInclusive - (long) minInclusive + 1L;
        return minInclusive + (int) Math.floorMod(hash, span);
    }

    /** Smooth trilinear 3D value noise in [-1.0, 1.0] for organic irregular ore bodies. */
    public static double smoothNoise3D(long seed, double x, double y, double z) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        int z0 = (int) Math.floor(z);
        double fx = fade(x - x0);
        double fy = fade(y - y0);
        double fz = fade(z - z0);

        double c000 = corner(seed, x0, y0, z0);
        double c100 = corner(seed, x0 + 1, y0, z0);
        double c010 = corner(seed, x0, y0 + 1, z0);
        double c110 = corner(seed, x0 + 1, y0 + 1, z0);
        double c001 = corner(seed, x0, y0, z0 + 1);
        double c101 = corner(seed, x0 + 1, y0, z0 + 1);
        double c011 = corner(seed, x0, y0 + 1, z0 + 1);
        double c111 = corner(seed, x0 + 1, y0 + 1, z0 + 1);

        double x00 = lerp(fx, c000, c100);
        double x10 = lerp(fx, c010, c110);
        double x01 = lerp(fx, c001, c101);
        double x11 = lerp(fx, c011, c111);
        double y0v = lerp(fy, x00, x10);
        double y1v = lerp(fy, x01, x11);
        return lerp(fz, y0v, y1v) * 2.0 - 1.0;
    }

    private static double corner(long seed, int x, int y, int z) {
        return toUnitDouble(blockSeed(seed, x, y, z));
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }
}
