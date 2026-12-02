package com.mib.modern_industrialization_beyond.smallmachine;

import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.MIEnergyStorage;
import aztech.modern_industrialization.inventory.ConfigurableFluidStack;
import aztech.modern_industrialization.inventory.ConfigurableItemStack;
import aztech.modern_industrialization.inventory.SlotPositions;
import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.components.MachineInventoryComponent;
import aztech.modern_industrialization.machines.gui.MachineGuiParameters;
import aztech.modern_industrialization.machines.guicomponents.EnergyBar;
import aztech.modern_industrialization.machines.guicomponents.ProgressBar;
import aztech.modern_industrialization.machines.guicomponents.RecipeEfficiencyBar;
import aztech.modern_industrialization.machines.init.MachineTier;
import aztech.modern_industrialization.machines.models.MachineModelClientData;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.condition.MachineProcessCondition;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.visual.MIBVisualFrames;
import com.mib.modern_industrialization_beyond.visual.VisualClientBridge;
import com.mib.modern_industrialization_beyond.visual.VisualFrameComponent;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import com.mib.modern_industrialization_beyond.recipe.condition.CleanroomLevelProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.CoilTemperatureProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.CoolingLevelProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.DimensionalAnchorProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.MachinePropertyProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.MinTierProcessCondition;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/**
 * 100% Native Modern Industrialization Single-Block Electric Mineral Processing Machine
 * extending MI's {@link ElectricCraftingMachineBlockEntity}.
 *
 * Restores and reuses MI's complete native single-block machine ecosystem:
 * - Native {@code MachineScreen} steel UI, EnergyBar, ProgressBar, RecipeEfficiencyBar,
 *   SlotPanel (Redstone, Hull/Casing, MI Upgrades, Overdrive), AutoExtract, ReiSlotLocking,
 *   native Shift-click, bucket fluid I/O, wrench rotation/output face, and CrafterComponent!
 * - Extends with MIB's native {@link SmallMineralTelemetryGuiComponent} &
 *   {@link SmallMachineSpecializationComponent} for machine-specific telemetry and the 5
 *   late-game single-block upgrade modules. The native crafter has one hardware lane and can spend
 *   overclock headroom on more copies of the same recipe. It enforces recipe tier boundaries via {@link #banRecipe(MachineRecipe)}.
 */
public class SmallElectricMineralMachineBlockEntity extends ElectricCraftingMachineBlockEntity {
    public static final int GUI_BG_HEIGHT = 190;
    public static final int FLUID_TANK_CAPACITY = 16_000;
    public static final EnergyBar.Params ENERGY_BAR = new EnergyBar.Params(12, 35);
    public static final ProgressBar.Params PROGRESS_BAR = new ProgressBar.Params(76, 36, "arrow");
    public static final RecipeEfficiencyBar.Params EFFICIENCY_BAR = new RecipeEfficiencyBar.Params(42, 68);

    private final SmallMachineType machineType;
    private final SmallMachineSpecializationComponent specialization;
    private final VisualFrameComponent visualFrame;
    private final MIEnergyStorage energyInsertable;
    private int completedCycles = 0;

    public SmallElectricMineralMachineBlockEntity(BEP bep, SmallMachineType machineType) {
        super(
                bep,
                machineType.recipeType(),
                buildInventoryComponent(machineType),
                new MachineGuiParameters.Builder(machineType.blockId(), true)
                        .backgroundHeight(GUI_BG_HEIGHT)
                        .build(),
                ENERGY_BAR,
                PROGRESS_BAR,
                EFFICIENCY_BAR,
                MachineTier.LV,
                machineType.baseMaxRecipeEu() * 200L);
        this.machineType = machineType;
        this.specialization = new SmallMachineSpecializationComponent(this::onSpecializationChanged);
        this.visualFrame = new VisualFrameComponent(null, () -> VisualClientBridge.notifyNeighborVisualChange(level, worldPosition));
        this.energyInsertable = getEnergyComponent().buildInsertable(
                tier -> tier.eu >= CableTier.LV.eu && tier.eu <= getMaxAcceptedCableTier().eu);
        registerComponents(specialization, visualFrame);
        registerGuiComponent(new SmallMineralTelemetryGuiComponent(
                this,
                specialization,
                new SmallMineralTelemetryGuiComponent.Params(machineType.ordinal(), 8, 83, 160),
                this::extractTelemetry));
    }

    private static MachineInventoryComponent buildInventoryComponent(SmallMachineType type) {
        List<ConfigurableItemStack> itemInputs = new ArrayList<>();
        List<ConfigurableItemStack> itemOutputs = new ArrayList<>();
        List<ConfigurableFluidStack> fluidInputs = new ArrayList<>();
        List<ConfigurableFluidStack> fluidOutputs = new ArrayList<>();

        SlotPositions.Builder itemPos = new SlotPositions.Builder();
        SlotPositions.Builder fluidPos = new SlotPositions.Builder();

        // Item inputs (row y=26, x=34, 52)
        for (int i = 0; i < type.itemInCount(); i++) {
            itemInputs.add(ConfigurableItemStack.standardInputSlot());
            itemPos.addSlot(34 + i * 18, type.fluidInCount() > 0 ? 26 : 36);
        }
        // Item outputs (2x2 for 4-output sifter; single row y=26 for 3-output + fluid machines)
        for (int i = 0; i < type.itemOutCount(); i++) {
            itemOutputs.add(ConfigurableItemStack.standardOutputSlot());
            if (type.fluidOutCount() == 0 && type.itemOutCount() == 4) {
                itemPos.addSlot(104 + (i % 2) * 18, 26 + (i / 2) * 18);
            } else {
                itemPos.addSlot(104 + i * 18, type.fluidOutCount() > 0 ? 26 : 36);
            }
        }
        // Fluid inputs (row y=46, x=34, 52)
        for (int i = 0; i < type.fluidInCount(); i++) {
            fluidInputs.add(ConfigurableFluidStack.standardInputSlot(FLUID_TANK_CAPACITY));
            fluidPos.addSlot(34 + i * 18, 46);
        }
        // Fluid outputs (row y=46, x=104, 122)
        for (int i = 0; i < type.fluidOutCount(); i++) {
            fluidOutputs.add(ConfigurableFluidStack.standardOutputSlot(FLUID_TANK_CAPACITY));
            fluidPos.addSlot(104 + i * 18, 46);
        }

        return new MachineInventoryComponent(
                itemInputs, itemOutputs, fluidInputs, fluidOutputs,
                itemPos.build(), fluidPos.build());
    }

    public SmallMachineType getMachineType() { return machineType; }
    public SmallMachineSpecializationComponent getSpecialization() { return specialization; }
    public VisualFrameComponent getVisualFrame() { return visualFrame; }
    public MIEnergyStorage getEnergyInsertable() { return energyInsertable; }
    public int getCompletedCycles() { return completedCycles; }
    public int getLogicalThreadCount() { return 1; }
    public int getMaxParallel() { return 1; }

    @Nullable
    public VisualFrameProfile getCustomVisualFrame() {
        return visualFrame.getFrameProfile();
    }

    @Nullable
    public VisualFrameProfile getEffectiveVisualFrameProfile() {
        VisualFrameProfile custom = visualFrame.getFrameProfile();
        if (custom != null) {
            return custom;
        }
        return MIBVisualFrames.profileOfCasing(super.getMachineModelData().casing);
    }

    public float getCraftingProgress() {
        return crafter.getProgress();
    }

    @Override
    public MachineModelClientData getMachineModelData() {
        MachineModelClientData base = super.getMachineModelData();
        if (!visualFrame.hasCustomFrame()) {
            return base;
        }
        MachineModelClientData copy = new MachineModelClientData(
                visualFrame.resolveCasing(base.casing), base.frontDirection);
        copy.isActive = base.isActive;
        copy.outputDirection = base.outputDirection;
        copy.itemAutoExtract = base.itemAutoExtract;
        copy.fluidAutoExtract = base.fluidAutoExtract;
        return copy;
    }

    @Nullable
    public SmallMachineUpgradeType getInstalledSpecialization() {
        return specialization.getInstalledUpgrade();
    }

    public CableTier getMaxAcceptedCableTier() {
        CableTier nativeTier = getCableTier();
        CableTier stageFloor = switch (machineType.maxBaseTier()) {
            case LV -> CableTier.LV;
            case MV -> CableTier.MV;
            default -> CableTier.HV;
        };
        return nativeTier.eu >= stageFloor.eu ? nativeTier : stageFloor;
    }

    public TechTier getEffectiveMaxTier() {
        SmallMachineUpgradeType spec = getInstalledSpecialization();
        if (spec != null && spec.euCapMultiplier() >= 1.5f
                && machineType.maxBaseTier().ordinal() < TechTier.HV.ordinal()) {
            return TechTier.HV;
        }
        return machineType.maxBaseTier();
    }

    @Override
    public long getBaseRecipeEu() {
        long base = super.getBaseRecipeEu();
        SmallMachineUpgradeType spec = getInstalledSpecialization();
        if (spec != null && spec.speedMultiplier() > 1.0f) {
            return Math.max(base, Math.round(base * spec.speedMultiplier()));
        }
        return base;
    }

    @Override
    public long getMaxRecipeEu() {
        // Combine machine stage cap + MI native UpgradeComponent bonus + MIB specialization cap multiplier
        long miUpgradeBonus = Math.max(0L, super.getMaxRecipeEu() - MachineTier.LV.getMaxEu());
        long combined = machineType.baseMaxRecipeEu() + miUpgradeBonus;
        SmallMachineUpgradeType spec = getInstalledSpecialization();
        if (spec != null && spec.euCapMultiplier() > 1.0f) {
            combined = Math.round(combined * (double) spec.euCapMultiplier());
        }
        return combined;
    }

    @Override
    public boolean banRecipe(MachineRecipe recipe) {
        if (recipe.eu > getMaxRecipeEu()) {
            return true;
        }
        for (MachineProcessCondition cond : recipe.conditions) {
            if (cond instanceof CoilTemperatureProcessCondition
                    || cond instanceof CoolingLevelProcessCondition
                    || cond instanceof CleanroomLevelProcessCondition
                    || cond instanceof DimensionalAnchorProcessCondition
                    || cond instanceof MachinePropertyProcessCondition) {
                return true;
            }
            if (cond instanceof MinTierProcessCondition mt
                    && !getEffectiveMaxTier().isAtLeast(mt.minTier())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public long consumeEu(long max, Simulation simulation) {
        SmallMachineUpgradeType spec = getInstalledSpecialization();
        if (spec == null || spec.energyCostPercent() == 100 || max <= 0) return super.consumeEu(max, simulation);
        int percent = spec.energyCostPercent();
        long cost = Math.max(1L, scaleEnergy(max, percent, 100));
        long paid = super.consumeEu(cost, simulation);
        return paid == cost ? max : Math.min(max, scaleEnergy(paid, 100, percent));
    }

    private static long scaleEnergy(long value, int numerator, int denominator) {
        // Round to the nearest EU without narrowing the power or overflowing the intermediate product.
        long whole = SafeLongMath.mulClamped(value / denominator, numerator);
        long fraction = (value % denominator * numerator + denominator / 2) / denominator;
        return SafeLongMath.addClamped(whole, fraction);
    }

    @Override
    public void onCraft() {
        super.onCraft();
        completedCycles++;
        // Bonus byproduct yield when Precision Control (+15%) or Advanced Filter (+25%) is installed
        SmallMachineUpgradeType spec = getInstalledSpecialization();
        if (spec != null && spec.byproductChanceBonus() > 0.0f) {
            List<ConfigurableItemStack> outs = getInventory().getItemStacks();
            int startOut = machineType.itemInCount();
            int endOut = Math.min(outs.size(), startOut + machineType.itemOutCount());
            // Grant probabilistic bonus item on secondary/byproduct output slot (slot index >= startOut + 1)
            for (int i = startOut + 1; i < endOut; i++) {
                ConfigurableItemStack slot = outs.get(i);
                ItemVariant res = slot.getResource();
                if (!res.isBlank() && slot.getAmount() > 0 && slot.getRemainingCapacityFor(res) >= 1) {
                    if (ThreadLocalRandom.current().nextFloat() < spec.byproductChanceBonus()) {
                        slot.increment(1);
                        break;
                    }
                }
            }
        }
        setChanged();
    }

    /**
     * Handles {@link SmallMachineUpgradeType#AUTOMATION_INTERFACE} install/removal transitions once,
     * before {@link SmallMachineSpecializationComponent#setStackServer} marks dirty and syncs to clients.
     * Never mutates {@code orientation} per-tick, so manual player Auto-Extract toggles via MI's native
     * {@code SetAutoExtractPacket} are always respected and preserved across ticks and saves.
     */
    private void onSpecializationChanged(
            @Nullable SmallMachineUpgradeType previous,
            @Nullable SmallMachineUpgradeType next) {
        boolean wasAuto = previous != null && previous.autoEjectOutputs();
        boolean isAuto = next != null && next.autoEjectOutputs();
        if (!wasAuto && isAuto) {
            boolean enabledItems = orientation.params.hasExtractItems && !orientation.extractItems;
            boolean enabledFluids = orientation.params.hasExtractFluids && !orientation.extractFluids;
            specialization.setAutoEnabledItems(enabledItems);
            specialization.setAutoEnabledFluids(enabledFluids);
            if (orientation.params.hasExtractItems) {
                orientation.extractItems = true;
            }
            if (orientation.params.hasExtractFluids) {
                orientation.extractFluids = true;
            }
        } else if (wasAuto && !isAuto) {
            if (specialization.isAutoEnabledItems() && orientation.params.hasExtractItems) {
                orientation.extractItems = false;
            }
            if (specialization.isAutoEnabledFluids() && orientation.params.hasExtractFluids) {
                orientation.extractFluids = false;
            }
            specialization.setAutoEnabledItems(false);
            specialization.setAutoEnabledFluids(false);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(Player player, InteractionHand hand, Direction face) {
        ItemInteractionResult frameRes = visualFrame.onUse(this, player, hand);
        if (frameRes.consumesAction()) {
            return frameRes;
        }
        ItemInteractionResult specRes = specialization.onUse(this, player, hand);
        if (specRes.consumesAction()) {
            return specRes;
        }
        return super.useItemOn(player, hand, face);
    }

    private SmallMineralTelemetryGuiComponent.Data extractTelemetry() {
        boolean active = isActiveComponent.isActive;
        long euTick = crafter.hasActiveRecipe() ? crafter.getCurrentRecipeEu() : 0;
        long maxEu = getMaxRecipeEu();
        SmallMachineUpgradeType spec = getInstalledSpecialization();
        int upOrd = spec != null ? spec.ordinal() : -1;
        int bypPct = spec != null ? Math.round(spec.byproductChanceBonus() * 100.0f) : 0;
        int savePct = spec != null ? 100 - spec.energyCostPercent() : 0;
        boolean autoOut = orientation.extractItems || orientation.extractFluids;

        int fluidInMb = sumFluidMb(0, machineType.fluidInCount());
        int fluidOutMb = sumFluidMb(machineType.fluidInCount(), machineType.fluidInCount() + machineType.fluidOutCount());
        int itemOutCount = sumItemCount(machineType.itemInCount(), machineType.itemInCount() + machineType.itemOutCount());

        int primaryMetric;
        int secondaryMetric;
        switch (machineType) {
            case FILTER_PRESS -> {
                primaryMetric = active ? (12 + (spec == SmallMachineUpgradeType.ADVANCED_FILTER ? 6 : 0)) : 1; // bar
                secondaryMetric = fluidOutMb; // recovered filtrate mB
            }
            case FLOTATION_CELL -> {
                primaryMetric = fluidInMb; // reagent/slurry mB
                secondaryMetric = fluidOutMb; // effluent/tailings mB
            }
            case MAGNETIC_SEPARATOR -> {
                primaryMetric = active ? (spec == SmallMachineUpgradeType.PRECISION_CONTROL ? 18 : 12) : 0; // Tesla flux
                secondaryMetric = itemOutCount; // enriched concentrate stack count
            }
            case ROASTER -> {
                primaryMetric = active ? (920 + 2 * (int) Math.min(190, euTick)) : 298; // Hearth temp K
                secondaryMetric = fluidOutMb; // recovered sulfuric acid / exhaust mB
            }
            case LEACHING_REACTOR -> {
                primaryMetric = active ? (8 + (int) Math.min(12, euTick / 12)) : 1; // Autoclave bar
                secondaryMetric = fluidInMb; // acid reagent mB
            }
            case VIBRATING_SIFTER -> {
                primaryMetric = active ? (spec == SmallMachineUpgradeType.EFFICIENCY_MOTOR ? 60 : 30) : 0; // Hz oscillation
                secondaryMetric = itemOutCount; // sized crystal outputs
            }
            case ORE_WASHER -> {
                primaryMetric = fluidInMb; // wash water mB
                secondaryMetric = fluidOutMb; // recyclable wastewater mB
            }
            default -> {
                primaryMetric = SafeLongMath.toIntClamped(euTick);
                secondaryMetric = completedCycles;
            }
        }

        return new SmallMineralTelemetryGuiComponent.Data(
                active, euTick, maxEu, completedCycles,
                primaryMetric, secondaryMetric, upOrd, bypPct, savePct, autoOut);
    }

    private int sumFluidMb(int from, int to) {
        List<ConfigurableFluidStack> stacks = getInventory().getFluidStacks();
        int sum = 0;
        for (int i = from; i < Math.min(to, stacks.size()); i++) {
            sum += (int) Math.min(Integer.MAX_VALUE, stacks.get(i).getAmount());
        }
        return sum;
    }

    private int sumItemCount(int from, int to) {
        List<ConfigurableItemStack> stacks = getInventory().getItemStacks();
        int sum = 0;
        for (int i = from; i < Math.min(to, stacks.size()); i++) {
            sum += (int) Math.min(Integer.MAX_VALUE, stacks.get(i).getAmount());
        }
        return sum;
    }
}
