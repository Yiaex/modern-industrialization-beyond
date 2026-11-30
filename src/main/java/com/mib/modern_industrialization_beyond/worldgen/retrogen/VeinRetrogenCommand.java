package com.mib.modern_industrialization_beyond.worldgen.retrogen;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.config.MIBWorldgenConfig;
import com.mib.modern_industrialization_beyond.worldgen.feature.IndustrialVeinFeature;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Safe, opt-in legacy-save retrogen command ({@code /mib_retrogen <regionRadius>}).
 * Disabled by default in {@link MIBWorldgenConfig#enableRetrogenCommand}.
 * Strictly replaces only natural host rock (stone/deepslate/netherrack/end_stone),
 * never touches buildings or existing ores, and deduplicates processed chunks via SavedData.
 */
public final class VeinRetrogenCommand {
    private VeinRetrogenCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mib_retrogen")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("regionRadius", IntegerArgumentType.integer(0, 3))
                        .executes(ctx -> execute(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "regionRadius")))));
    }

    private static int execute(CommandSourceStack source, int regionRadius) {
        if (!MIBWorldgenConfig.INSTANCE.isRetrogenEnabled()) {
            source.sendFailure(Component.translatable("command." + MIB.ID + ".retrogen.disabled"));
            return 0;
        }
        ServerLevel level = source.getLevel();
        Vec3 pos = source.getPosition();
        VeinRegionCoord center = VeinRegionCoord.fromBlock((int) Math.floor(pos.x), (int) Math.floor(pos.z));
        VeinRetrogenSavedData data = VeinRetrogenSavedData.get(level);

        int chunksProcessed = 0;
        int chunksSkipped = 0;
        int blocksPlaced = 0;

        for (int drx = -regionRadius; drx <= regionRadius; drx++) {
            for (int drz = -regionRadius; drz <= regionRadius; drz++) {
                VeinRegionCoord region = new VeinRegionCoord(center.regionX() + drx, center.regionZ() + drz);
                for (int cx = region.minChunkX(); cx <= region.maxChunkX(); cx++) {
                    for (int cz = region.minChunkZ(); cz <= region.maxChunkZ(); cz++) {
                        if (!level.hasChunk(cx, cz)) {
                            chunksSkipped++;
                            continue;
                        }
                        if (data.isProcessed(cx, cz)) {
                            chunksSkipped++;
                            continue;
                        }
                        int placed = IndustrialVeinFeature.placeInChunk(level, cx, cz);
                        data.markProcessed(cx, cz);
                        chunksProcessed++;
                        blocksPlaced += placed;
                    }
                }
            }
        }

        int finalProcessed = chunksProcessed;
        int finalSkipped = chunksSkipped;
        int finalPlaced = blocksPlaced;
        source.sendSuccess(() -> Component.translatable(
                "command." + MIB.ID + ".retrogen.done",
                finalProcessed, finalSkipped, finalPlaced).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }
}
