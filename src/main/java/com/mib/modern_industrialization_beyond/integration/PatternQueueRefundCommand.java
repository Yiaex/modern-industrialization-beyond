package com.mib.modern_industrialization_beyond.integration;

import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mojang.brigadier.CommandDispatcher;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Explicit operator commands for legacy queues and identifiable stranded hatch refunds. */
public final class PatternQueueRefundCommand {
    private static final String KEY = "command.modern_industrialization_beyond.refund_legacy_queue.";
    private static final String RECOVER = "command.modern_industrialization_beyond.recover_pattern_refund.";

    private PatternQueueRefundCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mib_refund_legacy_queue")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("controller", BlockPosArgument.blockPos())
                        .executes(ctx -> refund(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "controller")))));
        dispatcher.register(Commands.literal("mib_recover_pattern_refund")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("origin", BlockPosArgument.blockPos())
                        .executes(ctx -> listStranded(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "origin")))
                        .then(Commands.argument("hatch_id", UuidArgument.uuid())
                                .then(Commands.argument("destination", BlockPosArgument.blockPos())
                                        .executes(ctx -> recover(ctx.getSource(),
                                                BlockPosArgument.getLoadedBlockPos(ctx, "origin"),
                                                UuidArgument.getUuid(ctx, "hatch_id"),
                                                BlockPosArgument.getLoadedBlockPos(ctx, "destination")))))));
    }

    private static int listStranded(CommandSourceStack source, BlockPos origin) {
        var ids = PatternRefundSavedData.get(source.getLevel()).strandedHatches(source.getLevel(), origin);
        if (ids.isEmpty()) {
            source.sendFailure(Component.translatable(RECOVER + "none"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(RECOVER + "list",
                ids.stream().map(UUID::toString).collect(Collectors.joining(", "))), false);
        return ids.size();
    }

    private static int recover(CommandSourceStack source, BlockPos origin, UUID id, BlockPos destination) {
        var level = source.getLevel();
        if (!PatternRefundSavedData.get(level).recoverStranded(level, new PatternReturnAddress(origin, id), destination)) {
            source.sendFailure(Component.translatable(RECOVER + "unavailable"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(RECOVER + "result"), true);
        return 1;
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
