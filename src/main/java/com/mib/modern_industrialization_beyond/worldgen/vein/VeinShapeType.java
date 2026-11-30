package com.mib.modern_industrialization_beyond.worldgen.vein;

/**
 * Geological morphology profiles controlling lobe count, aspect ratio, tilt, and stratification.
 */
public enum VeinShapeType {
    /** Wide, gently dipping horizontal ore seams (coal, lignite, salt, bauxite). */
    STRATIFIED_BED(4, 15, 21, 3, 5, 0.22),
    /** Organic overlapping ellipsoidal pockets (copper-tin, iron, nickel, redstone). */
    MULTI_LOBE_CLUSTER(5, 11, 17, 5, 8, 0.28),
    /** Steep vertical-to-diagonal deep intrusion pipes (spodumene, coltan, tungsten, uranium). */
    DEEP_PIPE(4, 9, 14, 7, 12, 0.30),
    /** Twisting metamorphic rare-earth & graphite veins with concentrated high-grade shoots. */
    METAMORPHIC_SEAM(5, 12, 18, 4, 8, 0.34),
    /** Fractured End-stone crystalline rift clusters (dimensional exotic veins). */
    DIMENSIONAL_RIFT(4, 10, 16, 6, 10, 0.35);

    public final int lobeCount;
    public final int minHorizontalRadius;
    public final int maxHorizontalRadius;
    public final int minVerticalRadius;
    public final int maxVerticalRadius;
    public final double noiseAmplitude;

    VeinShapeType(int lobeCount, int minHR, int maxHR, int minVR, int maxVR, double noiseAmplitude) {
        this.lobeCount = lobeCount;
        this.minHorizontalRadius = minHR;
        this.maxHorizontalRadius = maxHR;
        this.minVerticalRadius = minVR;
        this.maxVerticalRadius = maxVR;
        this.noiseAmplitude = noiseAmplitude;
    }
}
