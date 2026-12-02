package com.mib.modern_industrialization_beyond.smallmachine;

/**
 * 5 late-game single-block upgrade modules designed exclusively for MIB's small mineral processing machines.
 *
 * Design invariant: Upgrades enhance speed, energy efficiency, recipe voltage tolerance (up to HV/mid-EV),
 * autonomous I/O push, and probabilistic byproduct/closed-loop recovery, keeping single-block machines
 * genuinely useful in late-game industrial parks (remote vein outposts, auxiliary reagent lines, tailings
 * & wastewater recycling) while NEVER granting multi-threading or multiblock massive parallelism.
 */
public enum SmallMachineUpgradeType {
    EFFICIENCY_MOTOR(
            "small_efficiency_motor_upgrade",
            "HV",
            2.00f,  // 2.0x processing speed
            100,    // normal EU cost
            1.00f,  // base EU cap
            2,      // 2x energy buffer
            0.00f,  // no byproduct bonus
            false),
    ENERGY_MODULE(
            "small_energy_module_upgrade",
            "HV",
            1.00f,  // normal speed
            70,     // -30% EU consumption
            2.00f,  // 2.0x recipe EU/t ceiling
            4,      // 4x energy buffer (256k EU)
            0.00f,
            false),
    AUTOMATION_INTERFACE(
            "small_automation_interface_upgrade",
            "HV",
            1.25f,  // +25% speed
            100,
            1.00f,
            2,
            0.00f,
            true),  // auto-push outputs to adjacent inventories & tanks
    PRECISION_CONTROL(
            "small_precision_control_upgrade",
            "EV",
            1.25f,  // +25% speed
            95,     // -5% EU
            1.50f,  // 1.5x recipe EU/t ceiling
            2,
            0.15f,  // +15% flat bonus to probabilistic byproduct/rare drops
            false),
    ADVANCED_FILTER(
            "small_advanced_filter_upgrade",
            "IV",
            1.20f,  // +20% speed
            80,     // -20% EU
            2.00f,  // 2.0x recipe EU/t ceiling
            4,
            0.25f,  // +25% flat bonus to probabilistic byproduct & closed-loop recovery
            false);

    private final String id;
    private final String stageCode;
    private final float speedMultiplier;
    private final int energyCostPercent;
    private final float euCapMultiplier;
    private final int bufferMultiplier;
    private final float byproductChanceBonus;
    private final boolean autoEjectOutputs;

    SmallMachineUpgradeType(
            String id,
            String stageCode,
            float speedMultiplier,
            int energyCostPercent,
            float euCapMultiplier,
            int bufferMultiplier,
            float byproductChanceBonus,
            boolean autoEjectOutputs) {
        this.id = id;
        this.stageCode = stageCode;
        this.speedMultiplier = speedMultiplier;
        this.energyCostPercent = energyCostPercent;
        this.euCapMultiplier = euCapMultiplier;
        this.bufferMultiplier = bufferMultiplier;
        this.byproductChanceBonus = byproductChanceBonus;
        this.autoEjectOutputs = autoEjectOutputs;
    }

    public String id() { return id; }
    public String stageCode() { return stageCode; }
    public float speedMultiplier() { return speedMultiplier; }
    public int energyCostPercent() { return energyCostPercent; }
    public float energyCostMultiplier() { return energyCostPercent / 100.0f; }
    public float euCapMultiplier() { return euCapMultiplier; }
    public int bufferMultiplier() { return bufferMultiplier; }
    public float byproductChanceBonus() { return byproductChanceBonus; }
    public boolean autoEjectOutputs() { return autoEjectOutputs; }
}
