package com.mib.modern_industrialization_beyond.prospecting;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Server-authoritative 12x12 visual geological vein map snapshot sent to the client Prospector GUI.
 * Strictly respects prospector precision tiers and marks unloaded/unexplored chunks as STATE_UNKNOWN
 * without ever force-loading chunks.
 */
public record VeinMapSnapshot(
        int toolTierLevel,
        String dimensionId,
        int playerX,
        int playerY,
        int playerZ,
        int regionX,
        int regionZ,
        int originBlockX,
        int originBlockZ,
        int cellSizeBlocks,
        int zoomLevel,
        int yMode,
        int selectedBandIndex,
        int activeMinY,
        int activeMaxY,
        int worldMinY,
        int worldMaxY,
        String veinNameKey,
        String veinStageCode,
        int veinMinY,
        int veinMaxY,
        int veinRichnessPct,
        int veinBlockEstimate,
        boolean fluidDetected,
        String fluidNameKey,
        int fluidRemainingPct,
        int fluidYieldMb,
        boolean hasSurveyReport,
        List<YBand> yBands,
        List<MineralLegendEntry> legend,
        List<MapCell> cells) {

    public static final int GRID_SIZE = 12;
    public static final int TOTAL_CELLS = GRID_SIZE * GRID_SIZE;

    public static final int Y_MODE_PROJECTION = 0;
    public static final int Y_MODE_CURRENT = 1;
    public static final int Y_MODE_BAND = 2;

    public static final byte CELL_EMPTY = 0;
    public static final byte CELL_ORE = 1;
    public static final byte CELL_UNKNOWN = 2;

    public record YBand(int minY, int maxY) {
        public static final StreamCodec<RegistryFriendlyByteBuf, YBand> STREAM_CODEC = StreamCodec.of(
                (buf, b) -> {
                    buf.writeVarInt(b.minY);
                    buf.writeVarInt(b.maxY);
                },
                buf -> new YBand(buf.readVarInt(), buf.readVarInt()));
    }

    public record MineralLegendEntry(
            String blockId,
            String displayName,
            int oreTierOrdinal,
            int argbColor,
            int patternSymbol) {

        public static final StreamCodec<RegistryFriendlyByteBuf, MineralLegendEntry> STREAM_CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeUtf(m.blockId, 128);
                    buf.writeUtf(m.displayName, 128);
                    buf.writeVarInt(m.oreTierOrdinal);
                    buf.writeInt(m.argbColor);
                    buf.writeVarInt(m.patternSymbol);
                },
                buf -> new MineralLegendEntry(
                        buf.readUtf(128),
                        buf.readUtf(128),
                        buf.readVarInt(),
                        buf.readInt(),
                        buf.readVarInt()));
    }

    public record MapCell(
            byte state,
            int dominantLegendIdx,
            int secondaryLegendIdx,
            int oreTierOrdinal,
            int densityPct,
            boolean enriched,
            int cellMinY,
            int cellMaxY,
            String veinNameKey) {

        public static final StreamCodec<RegistryFriendlyByteBuf, MapCell> STREAM_CODEC = StreamCodec.of(
                (buf, c) -> {
                    buf.writeByte(c.state);
                    buf.writeVarInt(c.dominantLegendIdx);
                    buf.writeVarInt(c.secondaryLegendIdx);
                    buf.writeVarInt(c.oreTierOrdinal);
                    buf.writeVarInt(c.densityPct);
                    buf.writeBoolean(c.enriched);
                    buf.writeVarInt(c.cellMinY);
                    buf.writeVarInt(c.cellMaxY);
                    buf.writeUtf(c.veinNameKey, 128);
                },
                buf -> new MapCell(
                        buf.readByte(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readBoolean(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readUtf(128)));
    }

    public VeinMapSnapshot {
        yBands = yBands == null ? List.of() : List.copyOf(yBands);
        legend = legend == null ? List.of() : List.copyOf(legend);
        cells = cells == null ? List.of() : List.copyOf(cells);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, VeinMapSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.toolTierLevel);
                buf.writeUtf(s.dimensionId, 128);
                buf.writeVarInt(s.playerX);
                buf.writeVarInt(s.playerY);
                buf.writeVarInt(s.playerZ);
                buf.writeVarInt(s.regionX);
                buf.writeVarInt(s.regionZ);
                buf.writeVarInt(s.originBlockX);
                buf.writeVarInt(s.originBlockZ);
                buf.writeVarInt(s.cellSizeBlocks);
                buf.writeVarInt(s.zoomLevel);
                buf.writeVarInt(s.yMode);
                buf.writeVarInt(s.selectedBandIndex);
                buf.writeVarInt(s.activeMinY);
                buf.writeVarInt(s.activeMaxY);
                buf.writeVarInt(s.worldMinY);
                buf.writeVarInt(s.worldMaxY);
                buf.writeUtf(s.veinNameKey, 128);
                buf.writeUtf(s.veinStageCode, 32);
                buf.writeVarInt(s.veinMinY);
                buf.writeVarInt(s.veinMaxY);
                buf.writeVarInt(s.veinRichnessPct);
                buf.writeVarInt(s.veinBlockEstimate);
                buf.writeBoolean(s.fluidDetected);
                buf.writeUtf(s.fluidNameKey, 128);
                buf.writeVarInt(s.fluidRemainingPct);
                buf.writeVarInt(s.fluidYieldMb);
                buf.writeBoolean(s.hasSurveyReport);

                buf.writeVarInt(s.yBands.size());
                for (YBand b : s.yBands) YBand.STREAM_CODEC.encode(buf, b);

                buf.writeVarInt(s.legend.size());
                for (MineralLegendEntry m : s.legend) MineralLegendEntry.STREAM_CODEC.encode(buf, m);

                buf.writeVarInt(s.cells.size());
                for (MapCell c : s.cells) MapCell.STREAM_CODEC.encode(buf, c);
            },
            buf -> {
                int tier = buf.readVarInt();
                String dim = buf.readUtf(128);
                int px = buf.readVarInt();
                int py = buf.readVarInt();
                int pz = buf.readVarInt();
                int rx = buf.readVarInt();
                int rz = buf.readVarInt();
                int ox = buf.readVarInt();
                int oz = buf.readVarInt();
                int cellSize = buf.readVarInt();
                int zoom = buf.readVarInt();
                int yMode = buf.readVarInt();
                int bandIdx = buf.readVarInt();
                int aMinY = buf.readVarInt();
                int aMaxY = buf.readVarInt();
                int wMinY = buf.readVarInt();
                int wMaxY = buf.readVarInt();
                String veinKey = buf.readUtf(128);
                String stage = buf.readUtf(32);
                int vMinY = buf.readVarInt();
                int vMaxY = buf.readVarInt();
                int rich = buf.readVarInt();
                int est = buf.readVarInt();
                boolean fluidDet = buf.readBoolean();
                String fluidKey = buf.readUtf(128);
                int fluidRem = buf.readVarInt();
                int fluidYield = buf.readVarInt();
                boolean hasReport = buf.readBoolean();

                int bandCount = Math.min(32, Math.max(0, buf.readVarInt()));
                List<YBand> bands = new ArrayList<>(bandCount);
                for (int i = 0; i < bandCount; i++) bands.add(YBand.STREAM_CODEC.decode(buf));

                int legCount = Math.min(64, Math.max(0, buf.readVarInt()));
                List<MineralLegendEntry> legend = new ArrayList<>(legCount);
                for (int i = 0; i < legCount; i++) legend.add(MineralLegendEntry.STREAM_CODEC.decode(buf));

                int cellCount = Math.min(TOTAL_CELLS, Math.max(0, buf.readVarInt()));
                List<MapCell> cells = new ArrayList<>(cellCount);
                for (int i = 0; i < cellCount; i++) cells.add(MapCell.STREAM_CODEC.decode(buf));

                return new VeinMapSnapshot(
                        tier, dim, px, py, pz, rx, rz, ox, oz, cellSize, zoom, yMode, bandIdx,
                        aMinY, aMaxY, wMinY, wMaxY, veinKey, stage, vMinY, vMaxY, rich, est,
                        fluidDet, fluidKey, fluidRem, fluidYield, hasReport, bands, legend, cells);
            });
}
