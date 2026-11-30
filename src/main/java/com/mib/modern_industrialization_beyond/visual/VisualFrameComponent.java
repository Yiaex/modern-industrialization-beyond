package com.mib.modern_industrialization_beyond.visual;

import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.MachineComponent;
import aztech.modern_industrialization.machines.components.DropableComponent;
import aztech.modern_industrialization.machines.models.MachineCasing;
import com.mib.modern_industrialization_beyond.MIB;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Native MI {@link MachineComponent} + {@link DropableComponent} storing a machine's optional
 * replaceable {@link VisualFrameProfile} purely for visual appearance (casing + CTM group).
 *
 * Strictly preserves ALL machine functional state (inventory, fluids, energy, recipe progress,
 * upgrades, voltage tier, orientation, auto-extract) when swapped in-place, persists across
 * saves/reloads, syncs to clients with remesh, and drops the installed frame item when broken.
 */
public final class VisualFrameComponent implements MachineComponent, DropableComponent {
    private static final String TAG_VISUAL_FRAME = "mibVisualFrame";

    @Nullable
    private VisualFrameProfile frameProfile = null;
    @Nullable
    private final Runnable onChangedCallback;
    @Nullable
    private final Runnable onClientRemeshCallback;

    public VisualFrameComponent() {
        this(null, null);
    }

    public VisualFrameComponent(@Nullable Runnable onChangedCallback) {
        this(onChangedCallback, null);
    }

    public VisualFrameComponent(@Nullable Runnable onChangedCallback, @Nullable Runnable onClientRemeshCallback) {
        this.onChangedCallback = onChangedCallback;
        this.onClientRemeshCallback = onClientRemeshCallback;
    }

    @Nullable
    public VisualFrameProfile getFrameProfile() {
        return frameProfile;
    }

    public boolean hasCustomFrame() {
        return frameProfile != null;
    }

    public MachineCasing resolveCasing(MachineCasing fallback) {
        return frameProfile != null ? MIBVisualFrames.casingOf(frameProfile) : fallback;
    }

    /**
     * Updates the visual frame directly on the server without destroying the BlockEntity.
     * Marks dirty, invokes change callback (e.g., to re-link multiblock hatches), and triggers
     * client sync with remesh.
     */
    public boolean setFrameServer(MachineBlockEntity be, @Nullable VisualFrameProfile newProfile) {
        if (this.frameProfile == newProfile) {
            return false;
        }
        this.frameProfile = newProfile;
        if (onChangedCallback != null) {
            onChangedCallback.run();
        }
        be.setChanged();
        if (be.getLevel() != null && !be.getLevel().isClientSide) {
            be.sync(true);
        }
        return true;
    }

    /**
     * Player interaction entry for applying or clearing a visual frame on a machine:
     * - Normal right-click with a {@link VisualFrameBlockItem}: applies that visual frame (swaps & refunds previous in survival).
     * - Sneak right-click with any {@link VisualFrameBlockItem}: resets custom visual frame back to default casing (refunds previous).
     * Never intercepts {@code modern_industrialization:wrench} or non-frame items.
     */
    public ItemInteractionResult onUse(MachineBlockEntity be, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        VisualFrameProfile heldProfile = MIBVisualFrames.profileOfItem(held);
        if (heldProfile == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        Level level = be.getLevel();
        if (level == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (player.isShiftKeyDown()) {
            if (this.frameProfile == null) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (!level.isClientSide) {
                VisualFrameProfile prev = this.frameProfile;
                setFrameServer(be, null);
                refundFrame(level, be.getBlockPos(), player, prev);
                player.displayClientMessage(
                        Component.translatable("message." + MIB.ID + ".visual_frame.reset").withStyle(ChatFormatting.YELLOW),
                        true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (this.frameProfile == heldProfile) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide) {
            VisualFrameProfile prev = this.frameProfile;
            setFrameServer(be, heldProfile);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
                if (prev != null) {
                    refundFrame(level, be.getBlockPos(), player, prev);
                }
            }
            player.displayClientMessage(
                    Component.translatable("message." + MIB.ID + ".visual_frame.applied", heldProfile.displayName())
                            .withStyle(ChatFormatting.GREEN),
                    true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void refundFrame(Level level, BlockPos pos, Player player, VisualFrameProfile prev) {
        if (player.getAbilities().instabuild) {
            return;
        }
        ItemStack refund = new ItemStack(MIBVisualFrames.itemOf(prev).get());
        if (!player.getInventory().add(refund)) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, refund);
        }
    }

    @Override
    public ItemStack getDrop() {
        return frameProfile != null ? new ItemStack(MIBVisualFrames.itemOf(frameProfile).get()) : ItemStack.EMPTY;
    }

    @Override
    public void writeNbt(CompoundTag tag, HolderLookup.Provider registries) {
        if (frameProfile != null) {
            tag.putString(TAG_VISUAL_FRAME, frameProfile.id());
        }
    }

    @Override
    public void readNbt(CompoundTag tag, HolderLookup.Provider registries, boolean isUpgradingMachine) {
        frameProfile = tag.contains(TAG_VISUAL_FRAME)
                ? VisualFrameProfile.byId(tag.getString(TAG_VISUAL_FRAME))
                : null;
    }

    @Override
    public void writeClientNbt(CompoundTag tag, HolderLookup.Provider registries) {
        if (frameProfile != null) {
            tag.putString(TAG_VISUAL_FRAME, frameProfile.id());
        }
    }

    @Override
    public void readClientNbt(CompoundTag tag, HolderLookup.Provider registries) {
        VisualFrameProfile prev = this.frameProfile;
        frameProfile = tag.contains(TAG_VISUAL_FRAME)
                ? VisualFrameProfile.byId(tag.getString(TAG_VISUAL_FRAME))
                : null;
        if (onClientRemeshCallback != null && (frameProfile != prev || tag.getBoolean("remesh"))) {
            onClientRemeshCallback.run();
        }
    }
}
