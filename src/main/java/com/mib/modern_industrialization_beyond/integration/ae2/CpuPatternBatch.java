package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.crafting.pattern.AEProcessingPattern;
import java.util.function.Predicate;

/** Repeats the exact inputs already selected by this CPU for an ordinary processing pattern. */
public final class CpuPatternBatch {
    private CpuPatternBatch() {}

    /** Returns the number accepted, or zero to continue with the CPU's original single push. */
    public static int tryDispatch(MEPatternHatchBlockEntity hatch, IPatternDetails pattern, KeyCounter[] first,
            long remaining, ListCraftingInventory inventory, KeyCounter outputs, KeyCounter containers,
            IEnergySource energy, double power, Predicate<KeyCounter[]> dispatch) {
        if (remaining <= 1 || pattern.getClass() != AEProcessingPattern.class || !containers.isEmpty()
                || !Double.isFinite(power) || power <= 0) return 0;
        long limit = Math.min(remaining, hatch.bulkPatternLimit(pattern));
        if (limit < 2) return 0;

        var perCopy = new KeyCounter();
        for (var slot : first) {
            for (var input : slot) {
                long cost = input.getLongValue();
                if (cost <= 0 || perCopy.get(input.getKey()) > Long.MAX_VALUE - cost) return 0;
                perCopy.add(input.getKey(), cost);
            }
        }
        if (perCopy.isEmpty()) return 0;
        for (var input : perCopy) {
            long cost = input.getLongValue();
            limit = Math.min(limit, Long.MAX_VALUE / cost);
            // The CPU has already removed the first copy. All additional copies must be in its job inventory.
            long available = inventory.extract(input.getKey(), cost * (limit - 1), Actionable.SIMULATE);
            limit = 1 + available / cost;
        }
        for (var output : outputs) {
            if (output.getLongValue() <= 0) return 0;
            limit = Math.min(limit, Long.MAX_VALUE / output.getLongValue());
        }
        if (limit < 2) return 0;
        double availablePower = energy.extractAEPower(power * limit, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        int copies = (int) Math.min(limit, Math.floor(availablePower / power));
        if (copies < 2) return 0;

        var inputs = new KeyCounter[first.length];
        for (int i = 0; i < first.length; i++) {
            inputs[i] = new KeyCounter();
            for (var entry : first[i]) inputs[i].add(entry.getKey(), entry.getLongValue() * copies);
        }
        var withdrawn = new KeyCounter();
        boolean accepted = false;
        try {
            for (var input : perCopy) {
                long needed = input.getLongValue() * (copies - 1);
                long actual = inventory.extract(input.getKey(), needed, Actionable.MODULATE);
                withdrawn.add(input.getKey(), actual);
                if (actual != needed) return 0;
            }
            accepted = hatch.dispatchCpuBatch(inputs, copies, () -> dispatch.test(inputs));
            if (!accepted) return 0;
        } finally {
            if (!accepted) {
                for (var input : withdrawn) inventory.insert(input.getKey(), input.getLongValue(), Actionable.MODULATE);
            }
        }
        // The caller leaves the combined return quantities and power debit to the CPU's normal success path.
        for (var output : outputs) outputs.set(output.getKey(), output.getLongValue() * copies);
        return copies;
    }
}
