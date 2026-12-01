package com.mib.modern_industrialization_beyond.integration;

import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Operator-only opt-in refund of pre-snapshot queues, never reassigning a missing hatch identity. */
public final class PatternQueueRefundCommand {
    private static final String KEY = "command.modern_industrialization_beyond.refund_legacy_queue.";
    private PatternQueueRefundCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mib_refund_legacy_queue")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("controller", BlockPosArgument.blockPos())
                        .executes(ctx -> refund(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "controller")))));
    }

    private static int refund(CommandSourceStack source, BlockPos controller) {
        if (!(source.getLevel().getBlockEntity(controller) instanceof BeyondMultiblockBlockEntity machine)) {
            source.sendFailure(Component.translatable(KEY + "not_controller"));
            return 0;
        }
        int count = machine.refundLegacyPatternQueues();
        source.sendSuccess(() -> Component.translatable(KEY + "result", count), false);
        return count;
    }
}
