package com.mib.modern_industrialization_beyond.machine;

import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.scheduler.SchedulingPolicy;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Per-machine player configuration (GUI Tab 4).
 * Every numeric limit is strictly clamped server-side to the current {@link StructureCapabilities}
 * so configuration packets can never bypass tier, parallel, thread, or power limits.
 */
public final class MachineUserConfig {
    private boolean enabled = true;
    /** 0 means use full structure max; > 0 clamps to [1, structureMaxParallel]. */
    private int maxParallelLimit = 0;
    /** 0 means use full structure max; > 0 clamps to [1, structureMaxThreads]. */
    private int maxThreadsLimit = 0;
    /** 0 means use full structure max; > 0 clamps to [1, structureMaxEuPerTick]. */
    private long powerCapEuPerTick = 0L;
    private boolean autoLubricant = true;
    private SchedulingPolicy schedulingPolicy = SchedulingPolicy.ROUND_ROBIN;
    @Nullable
    private ResourceLocation lockedRecipeId = null;

    private long revision = 0L;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled != enabled) {
            this.enabled = enabled;
            revision++;
        }
    }

    public int getMaxParallelLimit() {
        return maxParallelLimit;
    }

    public void setMaxParallelLimit(int limit) {
        int safe = Math.max(0, limit);
        if (this.maxParallelLimit != safe) {
            this.maxParallelLimit = safe;
            revision++;
        }
    }

    public int getMaxThreadsLimit() {
        return maxThreadsLimit;
    }

    public void setMaxThreadsLimit(int limit) {
        int safe = Math.max(0, limit);
        if (this.maxThreadsLimit != safe) {
            this.maxThreadsLimit = safe;
            revision++;
        }
    }

    public long getPowerCapEuPerTick() {
        return powerCapEuPerTick;
    }

    public void setPowerCapEuPerTick(long cap) {
        long safe = Math.max(0L, cap);
        if (this.powerCapEuPerTick != safe) {
            this.powerCapEuPerTick = safe;
            revision++;
        }
    }

    public boolean isAutoLubricant() {
        return autoLubricant;
    }

    public void setAutoLubricant(boolean autoLubricant) {
        if (this.autoLubricant != autoLubricant) {
            this.autoLubricant = autoLubricant;
            revision++;
        }
    }

    public SchedulingPolicy getSchedulingPolicy() {
        return schedulingPolicy;
    }

    public void setSchedulingPolicy(SchedulingPolicy schedulingPolicy) {
        if (schedulingPolicy != null && this.schedulingPolicy != schedulingPolicy) {
            this.schedulingPolicy = schedulingPolicy;
            revision++;
        }
    }

    @Nullable
    public ResourceLocation getLockedRecipeId() {
        return lockedRecipeId;
    }

    public void setLockedRecipeId(@Nullable ResourceLocation lockedRecipeId) {
        if (!java.util.Objects.equals(this.lockedRecipeId, lockedRecipeId)) {
            this.lockedRecipeId = lockedRecipeId;
            revision++;
        }
    }

    public long getRevision() {
        return revision;
    }

    public int effectiveParallelLimit(StructureCapabilities caps) {
        int structMax = Math.max(1, caps.effectiveMaxParallel());
        if (maxParallelLimit <= 0) {
            return structMax;
        }
        return Math.max(1, Math.min(structMax, maxParallelLimit));
    }

    public int effectiveThreadLimit(StructureCapabilities caps) {
        int structMax = Math.max(1, caps.effectiveMaxThreads());
        if (maxThreadsLimit <= 0) {
            return structMax;
        }
        return Math.max(1, Math.min(structMax, maxThreadsLimit));
    }

    public long effectivePowerCap(StructureCapabilities caps) {
        return applyPowerCap(Math.max(1L, caps.structureMaxEuPerTick()));
    }

    public long applyPowerCap(long availableEu) {
        return powerCapEuPerTick > 0L ? Math.min(availableEu, powerCapEuPerTick) : availableEu;
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("enabled", enabled);
        tag.putInt("maxParallelLimit", maxParallelLimit);
        tag.putInt("maxThreadsLimit", maxThreadsLimit);
        tag.putLong("powerCapEuPerTick", powerCapEuPerTick);
        tag.putBoolean("autoLubricant", autoLubricant);
        tag.putInt("schedulingPolicy", schedulingPolicy.ordinal());
        if (lockedRecipeId != null) {
            tag.putString("lockedRecipeId", lockedRecipeId.toString());
        }
        return tag;
    }

    public void loadNbt(CompoundTag tag) {
        if (tag == null) {
            return;
        }
        if (tag.contains("enabled")) {
            enabled = tag.getBoolean("enabled");
        }
        maxParallelLimit = Math.max(0, tag.getInt("maxParallelLimit"));
        maxThreadsLimit = Math.max(0, tag.getInt("maxThreadsLimit"));
        powerCapEuPerTick = Math.max(0L, tag.getLong("powerCapEuPerTick"));
        if (tag.contains("autoLubricant")) {
            autoLubricant = tag.getBoolean("autoLubricant");
        }
        schedulingPolicy = SchedulingPolicy.byOrdinal(tag.getInt("schedulingPolicy"));
        lockedRecipeId = tag.contains("lockedRecipeId") ? ResourceLocation.tryParse(tag.getString("lockedRecipeId")) : null;
        revision++;
    }
}
