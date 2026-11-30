package com.mib.modern_industrialization_beyond.memory;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * One-way industrial process memory transfer chip.
 * - Right-clicking a Beyond multiblock controller with an EMPTY chip extracts all process memory
 *   and clears the source controller (preventing duplication).
 * - Right-clicking a Beyond multiblock controller with a POPULATED chip merges the memory into
 *   the target controller and clears the chip.
 */
public class ProcessMemoryChipItem extends Item {
    public ProcessMemoryChipItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static boolean hasMemory(ItemStack stack) {
        MemorySnapshotData data = stack.get(MIBDataComponents.MEMORY_SNAPSHOT.get());
        return data != null && !data.isEmpty();
    }

    public static MemorySnapshotData getSnapshot(ItemStack stack) {
        MemorySnapshotData data = stack.get(MIBDataComponents.MEMORY_SNAPSHOT.get());
        return data != null ? data : MemorySnapshotData.EMPTY;
    }

    public static void setSnapshot(ItemStack stack, MemorySnapshotData snapshot) {
        if (snapshot == null || snapshot.isEmpty()) {
            stack.remove(MIBDataComponents.MEMORY_SNAPSHOT.get());
        } else {
            stack.set(MIBDataComponents.MEMORY_SNAPSHOT.get(), snapshot);
        }
    }

    public static void clearSnapshot(ItemStack stack) {
        stack.remove(MIBDataComponents.MEMORY_SNAPSHOT.get());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return hasMemory(stack) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        MemorySnapshotData data = getSnapshot(stack);
        if (data.isEmpty()) {
            tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".memory_chip.empty")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".memory_chip.stored", data.size())
                    .withStyle(ChatFormatting.AQUA));
        }
        tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".memory_chip.usage")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
