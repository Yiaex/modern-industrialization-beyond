package com.mib.modern_industrialization_beyond.progression;

/**
 * Implemented by MIB tiered multiblock controllers and modular machines so
 * recipe process conditions and tier gates can query their effective tech tier.
 */
public interface TieredMachineHolder {
    TechTier getMachineTier();
}
