package com.mib.modern_industrialization_beyond.smallmachine;

import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.MachineComponent;
import aztech.modern_industrialization.machines.components.DropableComponent;
import java.util.function.BiConsumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Native MI {@link MachineComponent.ServerOnly} + {@link DropableComponent} storing MIB's
 * single-block specialization upgrade module (Drive, Power, Automation, Precision, or Filter).
 * Integrates seamlessly with MI's NBT lifecycle, drop-on-break, and right-click insertion.
 */
public final class SmallMachineSpecializationComponent implements MachineComponent.ServerOnly, DropableComponent {
    private static final String TAG_UPGRADE = "mibSmallUpgrade";
    private static final String TAG_AUTO_ENABLED_ITEMS = "mibAutoEnabledItems";
    private static final String TAG_AUTO_ENABLED_FLUIDS = "mibAutoEnabledFluids";

    @Nullable
    private final BiConsumer<@Nullable SmallMachineUpgradeType, @Nullable SmallMachineUpgradeType> onUpgradeChanged;
    private ItemStack moduleStack = ItemStack.EMPTY;
    private boolean autoEnabledItems = false;
    private boolean autoEnabledFluids = false;

    public SmallMachineSpecializationComponent() {
        this(null);
    }

    public SmallMachineSpecializationComponent(
            @Nullable BiConsumer<@Nullable SmallMachineUpgradeType, @Nullable SmallMachineUpgradeType> onUpgradeChanged) {
        this.onUpgradeChanged = onUpgradeChanged;
    }

    public ItemStack getStack() {
        return moduleStack;
    }

    public boolean isAutoEnabledItems() {
        return autoEnabledItems;
    }

    public void setAutoEnabledItems(boolean autoEnabledItems) {
        this.autoEnabledItems = autoEnabledItems;
    }

    public boolean isAutoEnabledFluids() {
        return autoEnabledFluids;
    }

    public void setAutoEnabledFluids(boolean autoEnabledFluids) {
        this.autoEnabledFluids = autoEnabledFluids;
    }

    public void setStackServer(MachineBlockEntity be, ItemStack stack) {
        ItemStack normalized = (stack.isEmpty() || !(stack.getItem() instanceof SmallMachineUpgradeItem))
                ? ItemStack.EMPTY
                : stack.copyWithCount(1);
        if (ItemStack.isSameItemSameComponents(this.moduleStack, normalized)
                && this.moduleStack.getCount() == normalized.getCount()) {
            return;
        }
        SmallMachineUpgradeType previous = getInstalledUpgrade();
        this.moduleStack = normalized;
        SmallMachineUpgradeType next = getInstalledUpgrade();
        if (previous != next && onUpgradeChanged != null) {
            onUpgradeChanged.accept(previous, next);
        }
        be.setChanged();
        if (be.getLevel() != null && !be.getLevel().isClientSide) {
            be.sync();
        }
    }

    @Nullable
    public SmallMachineUpgradeType getInstalledUpgrade() {
        if (moduleStack.getItem() instanceof SmallMachineUpgradeItem up) {
            return up.getUpgradeType();
        }
        return null;
    }

    public ItemInteractionResult onUse(MachineBlockEntity be, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty() && held.getItem() instanceof SmallMachineUpgradeItem && moduleStack.isEmpty()) {
            if (!be.getLevel().isClientSide) {
                setStackServer(be, held.copyWithCount(1));
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }
            return ItemInteractionResult.sidedSuccess(be.getLevel().isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public ItemStack getDrop() {
        return moduleStack.copy();
    }

    @Override
    public void writeNbt(CompoundTag tag, HolderLookup.Provider registries) {
        if (!moduleStack.isEmpty()) {
            tag.put(TAG_UPGRADE, moduleStack.saveOptional(registries));
            SmallMachineUpgradeType up = getInstalledUpgrade();
            if (up != null && up.autoEjectOutputs()) {
                tag.putBoolean(TAG_AUTO_ENABLED_ITEMS, autoEnabledItems);
                tag.putBoolean(TAG_AUTO_ENABLED_FLUIDS, autoEnabledFluids);
            }
        }
    }

    @Override
    public void readNbt(CompoundTag tag, HolderLookup.Provider registries, boolean isUpgradingMachine) {
        if (tag.contains(TAG_UPGRADE)) {
            moduleStack = ItemStack.parseOptional(registries, tag.getCompound(TAG_UPGRADE));
        } else {
            moduleStack = ItemStack.EMPTY;
        }
        SmallMachineUpgradeType up = getInstalledUpgrade();
        if (up != null && up.autoEjectOutputs()) {
            // Backward-compatible default for pre-0.2.5 saves where AUTOMATION_INTERFACE had forced auto-extract on
            autoEnabledItems = !tag.contains(TAG_AUTO_ENABLED_ITEMS) || tag.getBoolean(TAG_AUTO_ENABLED_ITEMS);
            autoEnabledFluids = !tag.contains(TAG_AUTO_ENABLED_FLUIDS) || tag.getBoolean(TAG_AUTO_ENABLED_FLUIDS);
        } else {
            autoEnabledItems = false;
            autoEnabledFluids = false;
        }
    }
}
