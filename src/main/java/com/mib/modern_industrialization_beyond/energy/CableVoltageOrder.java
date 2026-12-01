package com.mib.modern_industrialization_beyond.energy;

/** Validates effective voltages before any new MIB cable tiers are registered with MI. */
final class CableVoltageOrder {
    private CableVoltageOrder() {}

    static void validate(long ev, long iv, long luv, long zpm, long qt, long st) {
        if (!(ev < iv && iv < luv && luv < zpm && zpm < qt && qt < st)) {
            throw new IllegalArgumentException(
                    "MIB cable voltages must satisfy EV < IV < LuV < ZPM < QT < ST. Effective voltages (EU/t): EV="
                            + ev + ", IV=" + iv + ", LuV=" + luv + ", ZPM=" + zpm + ", QT=" + qt + ", ST=" + st
                            + ". Check [cable_tiers] in the MIB startup config and tiers registered by other mods.");
        }
    }
}
