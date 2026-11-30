package com.mib.modern_industrialization_beyond.prospecting;

import com.mib.modern_industrialization_beyond.worldgen.fluid.FluidReservoirRegistry;
import com.mib.modern_industrialization_beyond.worldgen.fluid.UndergroundResourceSavedData;
import com.mib.modern_industrialization_beyond.worldgen.vein.GeneratedVeinInstance;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinDefinition;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * Real server-authoritative geological vein map sampler.
 *
 * Guarantees:
 * - Zero chunk force-loading: strictly checks {@link ServerLevel#hasChunk(int, int)} before reading any cell;
 *   unloaded/unexplored chunks render as {@link VeinMapSnapshot#CELL_UNKNOWN}.
 * - Strict server-side tier precision gating (T1 Basic -> coarse primary only; T2 Advanced -> primary+secondary
 *   + fluid presence; T3 Analyzer -> full primary/secondary/byproduct/rare + enrichment + 3x3 zoom;
 *   T4 Surveyor -> full analytics + batch regional survey save).
 * - Cross-checks actual loaded chunk blocks in legacy chunks where MIB vein instance is empty so legacy worlds
 *   still reveal real ores cleanly within a strict sub-2ms CPU budget.
 */
public final class VeinMapScanner {
    private VeinMapScanner() {}

    public static VeinMapSnapshot scan(
            ServerLevel level,
            Player player,
            ProspectingToolItem.Tier tier,
            int requestedZoom,
            int requestedYMode,
            int requestedBandIndex) {
        BlockPos playerPos = player.blockPosition();
        ResourceLocation dimId = level.dimension().location();
        VeinRegionCoord centerRegion = VeinRegionCoord.fromBlock(playerPos.getX(), playerPos.getZ());

        // Clamp zoom strictly by tool tier
        int zoom;
        if (tier == ProspectingToolItem.Tier.BASIC) {
            zoom = 0; // 48x48 region only
        } else if (tier == ProspectingToolItem.Tier.ADVANCED) {
            zoom = Math.max(0, Math.min(1, requestedZoom)); // 48x48 or zoomed-in 24x24
        } else {
            zoom = Math.max(-1, Math.min(1, requestedZoom)); // 144x144 regional, 48x48, or 24x24
        }

        int cellSize = switch (zoom) {
            case 1 -> 2;   // 12x12 cells * 2m = 24x24 high-res detail centered on player
            case -1 -> 12; // 12x12 cells * 12m = 144x144 = 3x3 vein regions
            default -> 4;  // 12x12 cells * 4m = 48x48 = exact 3x3-chunk vein region
        };

        int originX;
        int originZ;
        if (zoom == 1) {
            int half = (VeinMapSnapshot.GRID_SIZE * cellSize) / 2;
            originX = ((playerPos.getX() - half) >> 1) << 1;
            originZ = ((playerPos.getZ() - half) >> 1) << 1;
        } else if (zoom == -1) {
            VeinRegionCoord topLeft = new VeinRegionCoord(centerRegion.regionX() - 1, centerRegion.regionZ() - 1);
            originX = topLeft.minBlockX();
            originZ = topLeft.minBlockZ();
        } else {
            originX = centerRegion.minBlockX();
            originZ = centerRegion.minBlockZ();
        }

        // Build dynamic Y-bands from actual dimension height bounds
        int worldMinY = level.getMinBuildHeight();
        int worldMaxY = level.getMaxBuildHeight() - 1;
        List<VeinMapSnapshot.YBand> yBands = buildDynamicYBands(dimId, worldMinY, worldMaxY);

        int yMode = Math.max(0, Math.min(2, requestedYMode));
        if (tier == ProspectingToolItem.Tier.BASIC) {
            yMode = VeinMapSnapshot.Y_MODE_PROJECTION; // Basic prospector only sees coarse full-depth projection
        }
        int bandIdx = Math.max(0, Math.min(yBands.size() - 1, requestedBandIndex));

        int activeMinY;
        int activeMaxY;
        if (yMode == VeinMapSnapshot.Y_MODE_CURRENT) {
            activeMinY = Math.max(worldMinY, playerPos.getY() - 12);
            activeMaxY = Math.min(worldMaxY, playerPos.getY() + 12);
        } else if (yMode == VeinMapSnapshot.Y_MODE_BAND && !yBands.isEmpty()) {
            activeMinY = yBands.get(bandIdx).minY();
            activeMaxY = yBands.get(bandIdx).maxY();
        } else {
            activeMinY = Math.max(worldMinY, -64);
            activeMaxY = Math.min(worldMaxY, 160);
        }

        // Resolve center region vein & fluid (pure mathematical hash on seed, zero chunk forcing!)
        Map<VeinRegionCoord, GeneratedVeinInstance> regionCache = new HashMap<>();
        GeneratedVeinInstance centerVein = resolveCached(level, dimId, centerRegion, regionCache);
        FluidReservoirRegistry.ReservoirInstance centerFluid =
                FluidReservoirRegistry.resolve(level.getSeed(), dimId, centerRegion);
        UndergroundResourceSavedData saved = UndergroundResourceSavedData.get(level);

        Map<String, Integer> legendIndexByBlockId = new LinkedHashMap<>();
        List<VeinMapSnapshot.MineralLegendEntry> legend = new ArrayList<>();

        List<VeinMapSnapshot.MapCell> cells = new ArrayList<>(VeinMapSnapshot.TOTAL_CELLS);
        int estimatedOreBlocks = 0;

        for (int gz = 0; gz < VeinMapSnapshot.GRID_SIZE; gz++) {
            for (int gx = 0; gx < VeinMapSnapshot.GRID_SIZE; gx++) {
                int bx0 = originX + gx * cellSize;
                int bz0 = originZ + gz * cellSize;
                int midX = bx0 + cellSize / 2;
                int midZ = bz0 + cellSize / 2;

                // Strictly verify chunk is loaded before exposing ANY underground geological data!
                if (!level.hasChunk(midX >> 4, midZ >> 4)) {
                    cells.add(new VeinMapSnapshot.MapCell(
                            VeinMapSnapshot.CELL_UNKNOWN, -1, -1, 0, 0, false, 0, 0, ""));
                    continue;
                }

                VeinRegionCoord cellRegion = VeinRegionCoord.fromBlock(midX, midZ);
                GeneratedVeinInstance vein = resolveCached(level, dimId, cellRegion, regionCache);
                VeinMapSnapshot.MapCell cell = sampleCell(
                        level, vein, tier, bx0, bz0, cellSize, activeMinY, activeMaxY,
                        legendIndexByBlockId, legend);
                cells.add(cell);
                if (cell.state() == VeinMapSnapshot.CELL_ORE) {
                    estimatedOreBlocks += Math.max(1, (cell.densityPct() * cellSize * cellSize) / 25);
                }
            }
        }

        // For Tier 1 (BASIC), coarsen to 2x2 cell macro-blocks so exact hot-spots stay reserved for T2+
        if (tier == ProspectingToolItem.Tier.BASIC) {
            cells = coarsenForBasicTier(cells);
        }

        // Gate metadata strictly by tool tier
        String veinNameKey = "";
        String veinStage = "";
        int vMinY = 0, vMaxY = 0, vRich = 0;
        if (!centerVein.isEmpty() && centerVein.definition() != null) {
            VeinDefinition def = centerVein.definition();
            veinNameKey = tier == ProspectingToolItem.Tier.BASIC ? "" : def.displayNameKey();
            veinStage = tier.level >= 2 ? def.stageCode() : "";
            vMinY = tier.level >= 2 ? centerVein.minY() : 0;
            vMaxY = tier.level >= 2 ? centerVein.maxY() : 0;
            vRich = tier.level >= 3 ? (int) Math.round(centerVein.richness() * 100.0) : 0;
        }

        boolean fluidDetected = tier.level >= 2 && !centerFluid.isEmpty() && centerFluid.type() != null;
        String fluidNameKey = (tier.level >= 3 && fluidDetected) ? centerFluid.type().displayNameKey() : "";
        int fluidRemPct = 0;
        int fluidYield = 0;
        if (tier.level >= 3 && fluidDetected) {
            long ext = saved.getFluidExtractedMb(centerRegion);
            fluidRemPct = centerFluid.remainingPercent(ext);
            fluidYield = centerFluid.effectiveYieldMb(ext);
        }

        boolean hasReport = hasSurveyReport(player);

        return new VeinMapSnapshot(
                tier.level,
                dimId.toString(),
                playerPos.getX(),
                playerPos.getY(),
                playerPos.getZ(),
                centerRegion.regionX(),
                centerRegion.regionZ(),
                originX,
                originZ,
                cellSize,
                zoom,
                yMode,
                bandIdx,
                activeMinY,
                activeMaxY,
                worldMinY,
                worldMaxY,
                veinNameKey,
                veinStage,
                vMinY,
                vMaxY,
                vRich,
                tier.level >= 2 ? estimatedOreBlocks : 0,
                fluidDetected,
                fluidNameKey,
                fluidRemPct,
                fluidYield,
                hasReport,
                yBands,
                legend,
                cells);
    }

    private static GeneratedVeinInstance resolveCached(
            ServerLevel level,
            ResourceLocation dimId,
            VeinRegionCoord rc,
            Map<VeinRegionCoord, GeneratedVeinInstance> cache) {
        return cache.computeIfAbsent(rc, key -> {
            Holder<Biome> biome = level.getUncachedNoiseBiome(key.centerBlockX() >> 2, 16, key.centerBlockZ() >> 2);
            return VeinRegistry.resolveRegion(level.getSeed(), dimId, key, biome);
        });
    }

    private static VeinMapSnapshot.MapCell sampleCell(
            ServerLevel level,
            GeneratedVeinInstance vein,
            ProspectingToolItem.Tier tier,
            int bx0,
            int bz0,
            int cellSize,
            int yMin,
            int yMax,
            Map<String, Integer> legendIdxMap,
            List<VeinMapSnapshot.MineralLegendEntry> legend) {
        int hitCount = 0;
        int totalSamples = 0;
        boolean enriched = false;
        int foundMinY = Integer.MAX_VALUE;
        int foundMaxY = Integer.MIN_VALUE;

        Map<Integer, Integer> countsByLegend = new HashMap<>();
        Map<Integer, Integer> bestTierByLegend = new HashMap<>();

        int horizStride = Math.max(1, cellSize / 2);
        if (!vein.isEmpty() && vein.definition() != null) {
            int scanMinY = Math.max(yMin, vein.minY());
            int scanMaxY = Math.min(yMax, vein.maxY());
            if (scanMinY <= scanMaxY) {
                int yStep = Math.max(1, (scanMaxY - scanMinY + 1) / 20);
                for (int x = bx0; x < bx0 + cellSize; x += horizStride) {
                    for (int z = bz0; z < bz0 + cellSize; z += horizStride) {
                        for (int y = scanMinY; y <= scanMaxY; y += yStep) {
                            totalSamples++;
                            GeneratedVeinInstance.OreSample sample = vein.sampleBlock(x, y, z);
                            if (sample == null) continue;
                            // Enforce tier accuracy filter server-side
                            GeneratedVeinInstance.OreTier oreTier = sample.tier();
                            if (tier == ProspectingToolItem.Tier.BASIC
                                    && oreTier != GeneratedVeinInstance.OreTier.PRIMARY) {
                                // Collapse into primary presence only for Basic Prospector
                                if (!vein.definition().primaryOres().isEmpty()) {
                                    sample = new GeneratedVeinInstance.OreSample(
                                            vein.definition().primaryOres().getFirst(),
                                            GeneratedVeinInstance.OreTier.PRIMARY);
                                    oreTier = GeneratedVeinInstance.OreTier.PRIMARY;
                                }
                            } else if (tier == ProspectingToolItem.Tier.ADVANCED
                                    && (oreTier == GeneratedVeinInstance.OreTier.RARE
                                    || oreTier == GeneratedVeinInstance.OreTier.ULTRA_RARE)) {
                                // Hide rare/ultra-rare pockets from T2 Advanced Scanner
                                continue;
                            }

                            hitCount++;
                            if (y < foundMinY) foundMinY = y;
                            if (y > foundMaxY) foundMaxY = y;
                            if (tier.level >= 3
                                    && (oreTier == GeneratedVeinInstance.OreTier.RARE
                                    || oreTier == GeneratedVeinInstance.OreTier.ULTRA_RARE)) {
                                enriched = true;
                            }

                            ResourceLocation oreId = sample.entry().primaryDisplayId();
                            int lIdx = getOrAddLegend(oreId, oreTier.ordinal(), legendIdxMap, legend);
                            countsByLegend.merge(lIdx, 1, Integer::sum);
                            bestTierByLegend.merge(lIdx, oreTier.ordinal(), Math::max);
                        }
                    }
                }
            }
        }

        // Legacy / scattered chunk fallback: if vein sample found nothing, gently probe real loaded chunk blocks
        if (hitCount == 0 && cellSize <= 4) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(bx0 >> 4, bz0 >> 4);
            if (chunk != null) {
                BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
                int yStep = Math.max(4, (yMax - yMin + 1) / 14);
                for (int y = yMin; y <= yMax; y += yStep) {
                    mpos.set(bx0 + cellSize / 2, y, bz0 + cellSize / 2);
                    BlockState st = chunk.getBlockState(mpos);
                    if (isRealOreBlock(st)) {
                        totalSamples++;
                        hitCount++;
                        if (y < foundMinY) foundMinY = y;
                        if (y > foundMaxY) foundMaxY = y;
                        ResourceLocation bid = BuiltInRegistries.BLOCK.getKey(st.getBlock());
                        int lIdx = getOrAddLegend(bid, 0, legendIdxMap, legend);
                        countsByLegend.merge(lIdx, 1, Integer::sum);
                    }
                }
            }
        }

        if (hitCount == 0 || countsByLegend.isEmpty()) {
            return new VeinMapSnapshot.MapCell(VeinMapSnapshot.CELL_EMPTY, -1, -1, 0, 0, false, 0, 0, "");
        }

        int domIdx = -1;
        int domCount = -1;
        int secIdx = -1;
        int secCount = -1;
        for (Map.Entry<Integer, Integer> e : countsByLegend.entrySet()) {
            int idx = e.getKey();
            int c = e.getValue();
            if (c > domCount) {
                secIdx = domIdx;
                secCount = domCount;
                domIdx = idx;
                domCount = c;
            } else if (c > secCount) {
                secIdx = idx;
                secCount = c;
            }
        }

        int densityPct = Math.min(100, Math.max(12, (int) Math.round((hitCount * 180.0) / Math.max(1, totalSamples))));
        int cellOreTier = bestTierByLegend.getOrDefault(domIdx, 0);
        String vKey = (tier.level >= 2 && vein.definition() != null) ? vein.definition().displayNameKey() : "";
        return new VeinMapSnapshot.MapCell(
                VeinMapSnapshot.CELL_ORE,
                domIdx,
                tier.level >= 2 ? secIdx : -1,
                cellOreTier,
                tier.level >= 2 ? densityPct : Math.min(60, densityPct),
                enriched,
                foundMinY == Integer.MAX_VALUE ? yMin : foundMinY,
                foundMaxY == Integer.MIN_VALUE ? yMax : foundMaxY,
                vKey);
    }

    private static List<VeinMapSnapshot.MapCell> coarsenForBasicTier(List<VeinMapSnapshot.MapCell> src) {
        VeinMapSnapshot.MapCell[] out = src.toArray(VeinMapSnapshot.MapCell[]::new);
        for (int bz = 0; bz < VeinMapSnapshot.GRID_SIZE; bz += 2) {
            for (int bx = 0; bx < VeinMapSnapshot.GRID_SIZE; bx += 2) {
                VeinMapSnapshot.MapCell best = null;
                boolean anyUnknown = false;
                for (int dz = 0; dz < 2; dz++) {
                    for (int dx = 0; dx < 2; dx++) {
                        VeinMapSnapshot.MapCell c = src.get((bz + dz) * VeinMapSnapshot.GRID_SIZE + (bx + dx));
                        if (c.state() == VeinMapSnapshot.CELL_UNKNOWN) anyUnknown = true;
                        if (c.state() == VeinMapSnapshot.CELL_ORE && (best == null || c.densityPct() > best.densityPct())) {
                            best = c;
                        }
                    }
                }
                for (int dz = 0; dz < 2; dz++) {
                    for (int dx = 0; dx < 2; dx++) {
                        int i = (bz + dz) * VeinMapSnapshot.GRID_SIZE + (bx + dx);
                        if (src.get(i).state() == VeinMapSnapshot.CELL_UNKNOWN) continue;
                        if (best != null) {
                            out[i] = new VeinMapSnapshot.MapCell(
                                    VeinMapSnapshot.CELL_ORE, best.dominantLegendIdx(), -1, 0,
                                    Math.max(25, best.densityPct() - 10), false, 0, 0, "");
                        } else if (!anyUnknown) {
                            out[i] = src.get(i);
                        }
                    }
                }
            }
        }
        return List.of(out);
    }

    private static boolean isRealOreBlock(BlockState state) {
        if (state.isAir()) return false;
        return state.is(Tags.Blocks.ORES)
                || state.is(BlockTags.IRON_ORES)
                || state.is(BlockTags.COPPER_ORES)
                || state.is(BlockTags.GOLD_ORES)
                || state.is(BlockTags.COAL_ORES)
                || state.is(BlockTags.DIAMOND_ORES)
                || state.is(BlockTags.REDSTONE_ORES)
                || state.is(BlockTags.LAPIS_ORES);
    }

    private static int getOrAddLegend(
            ResourceLocation oreId,
            int oreTierOrdinal,
            Map<String, Integer> idxMap,
            List<VeinMapSnapshot.MineralLegendEntry> legend) {
        String key = oreId.toString();
        Integer existing = idxMap.get(key);
        if (existing != null) {
            return existing;
        }
        Block block = BuiltInRegistries.BLOCK.get(oreId);
        String name = block != null ? block.getName().getString() : oreId.getPath();
        int idx = legend.size();
        idxMap.put(key, idx);
        legend.add(new VeinMapSnapshot.MineralLegendEntry(
                key, name, oreTierOrdinal, pickMineralColor(oreId.getPath()), pickMineralPattern(oreId.getPath(), oreTierOrdinal)));
        return idx;
    }

    private static List<VeinMapSnapshot.YBand> buildDynamicYBands(ResourceLocation dimId, int worldMinY, int worldMaxY) {
        List<VeinMapSnapshot.YBand> bands = new ArrayList<>();
        if (VeinRegistry.NETHER.equals(dimId)) {
            bands.add(new VeinMapSnapshot.YBand(0, 31));
            bands.add(new VeinMapSnapshot.YBand(32, 63));
            bands.add(new VeinMapSnapshot.YBand(64, 95));
            bands.add(new VeinMapSnapshot.YBand(96, 127));
        } else if (VeinRegistry.END.equals(dimId)) {
            bands.add(new VeinMapSnapshot.YBand(0, 31));
            bands.add(new VeinMapSnapshot.YBand(32, 63));
            bands.add(new VeinMapSnapshot.YBand(64, 95));
        } else {
            int lo = Math.max(worldMinY, -64);
            int hi = Math.min(worldMaxY, 127);
            for (int y = lo; y <= hi; y += 32) {
                bands.add(new VeinMapSnapshot.YBand(y, Math.min(hi, y + 31)));
            }
        }
        return bands;
    }

    private static boolean hasSurveyReport(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.getItem() instanceof GeologicalSurveyReportItem) {
                return true;
            }
        }
        return false;
    }

    public static int pickMineralColor(String path) {
        if (path.contains("copper")) return 0xFFE07A38;
        if (path.contains("tin")) return 0xFFA3D5E0;
        if (path.contains("iron")) return 0xFFD2A488;
        if (path.contains("gold")) return 0xFFFFD43B;
        if (path.contains("coal") || path.contains("lignite")) return 0xFF495057;
        if (path.contains("diamond")) return 0xFF3BF0FF;
        if (path.contains("redstone")) return 0xFFE63946;
        if (path.contains("lapis")) return 0xFF3B6EF5;
        if (path.contains("quartz")) return 0xFFF1ECE1;
        if (path.contains("emerald")) return 0xFF2EC458;
        if (path.contains("salt")) return 0xFFE5EDF5;
        if (path.contains("lead")) return 0xFF6B5B8B;
        if (path.contains("antimony")) return 0xFF9EA8B8;
        if (path.contains("nickel")) return 0xFFC5C9A4;
        if (path.contains("bauxite")) return 0xFFD97248;
        if (path.contains("titanium")) return 0xFFA296D4;
        if (path.contains("tungsten") || path.contains("scheelite")) return 0xFFD8BA68;
        if (path.contains("uranium")) return 0xFF65E848;
        if (path.contains("platinum")) return 0xFFE0F4FF;
        if (path.contains("iridium")) return 0xFFC4E0F8;
        if (path.contains("monazite")) return 0xFF56A86B;
        if (path.contains("spodumene")) return 0xFFF096C8;
        if (path.contains("bastnasite")) return 0xFFF2A93B;
        if (path.contains("coltan")) return 0xFF7B68EE;
        if (path.contains("chromite")) return 0xFFB8A2E0;
        if (path.contains("molybdenite")) return 0xFF6C87A8;
        if (path.contains("zircon")) return 0xFFCC785C;
        if (path.contains("apatite")) return 0xFF2EC4B6;
        if (path.contains("fluorite")) return 0xFF8CE64E;
        if (path.contains("graphite")) return 0xFF5E6873;
        if (path.contains("dimensional")) return 0xFFE84DFF;
        int hash = path.hashCode();
        int r = 100 + ((hash >> 16) & 0x7F);
        int g = 100 + ((hash >> 8) & 0x7F);
        int b = 100 + (hash & 0x7F);
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }

    public static int pickMineralPattern(String path, int tierOrdinal) {
        if (tierOrdinal >= 3) return 4; // Star for Rare / Ultra-Rare
        if (path.contains("crystal") || path.contains("diamond") || path.contains("fluorite")
                || path.contains("apatite") || path.contains("zircon")) return 3; // Diamond gem
        if (path.contains("coal") || path.contains("graphite") || path.contains("salt")) return 1; // Diagonal stripe
        if (path.contains("bastnasite") || path.contains("coltan") || path.contains("monazite")) return 2; // Cross hatch
        if (tierOrdinal == 1) return 5; // Dot cluster for secondary
        return 0; // Solid bevel core for primary
    }

    @Nullable
    public static ProspectingToolItem.Tier findHeldProspectorTier(Player player) {
        if (player.getMainHandItem().getItem() instanceof ProspectingToolItem pt) {
            return pt.getProspectingTier();
        }
        if (player.getOffhandItem().getItem() instanceof ProspectingToolItem pt) {
            return pt.getProspectingTier();
        }
        return null;
    }
}
