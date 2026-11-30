package com.mib.modern_industrialization_beyond.mining;

import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.MIEnergyStorage;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.worldgen.fluid.UndergroundResourceSavedData;
import com.mib.modern_industrialization_beyond.worldgen.vein.GeneratedVeinInstance;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinDefinition;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinHashMath;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinOreEntry;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Industrial Deep Vein Miner (HV+).
 * Extracts real raw ores strictly matching the enclosing 3x3-chunk {@link GeneratedVeinInstance},
 * consuming EU power, drilling fluid (Water or Lubricant for 2x speed), and Industrial Drill Heads,
 * while tracking finite regional ore reserves in {@link UndergroundResourceSavedData}.
 */
public class DeepVeinMinerBlockEntity extends BlockEntity {
    public static final long ENERGY_CAPACITY = 262_144L;
    public static final long EU_PER_CYCLE = 2_048L;
    public static final int FLUID_PER_CYCLE = 100;
    public static final int BASE_CYCLE_TICKS = 40;
    public static final int LUBRICATED_CYCLE_TICKS = 20;
    public static final int CYCLES_PER_DRILL_HEAD = 16;
    public static final long BASE_MAX_RESERVE_OPS = 6_000L;

    private static final ResourceLocation MI_LUBRICANT = ResourceLocation.parse("modern_industrialization:lubricant");

    private long storedEu = 0L;
    private int progressTicks = 0;
    private int drillCyclesRemaining = 0;
    private long cycleCounter = 0L;

    // Slot 0 = drill head consumable input; Slots 1..18 = extracted raw ore output buffer
    private final ItemStackHandler items = new ItemStackHandler(19) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot != 0 || isDrillConsumable(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final IItemHandler externalItems = new IItemHandler() {
        @Override public int getSlots() { return items.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && isDrillConsumable(stack); }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || !isDrillConsumable(stack)) return stack;
            return items.insertItem(0, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot == 0) return ItemStack.EMPTY;
            return items.extractItem(slot, amount, simulate);
        }
    };

    private final FluidTank fluidTank = new FluidTank(16_000, fs -> isValidDrillingFluid(fs.getFluid())) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };

    private final MIEnergyStorage energyStorage = new MIEnergyStorage() {
        @Override
        public boolean canConnect(CableTier cableTier) {
            return cableTier.eu >= CableTier.HV.eu;
        }

        @Override
        public long receive(long maxReceive, boolean simulate) {
            long accepted = Math.min(maxReceive, ENERGY_CAPACITY - storedEu);
            if (!simulate && accepted > 0) {
                storedEu += accepted;
                setChanged();
            }
            return accepted;
        }

        @Override
        public long extract(long maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public long getAmount() {
            return storedEu;
        }

        @Override
        public long getCapacity() {
            return ENERGY_CAPACITY;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    public DeepVeinMinerBlockEntity(BlockPos pos, BlockState state) {
        super(MIBMiningAndProspecting.DEEP_VEIN_MINER_BE.get(), pos, state);
    }

    public static boolean isDrillConsumable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(MIBMiningAndProspecting.INDUSTRIAL_DRILL_HEAD.get())) return true;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id != null && id.getNamespace().equals("modern_industrialization") && id.getPath().endsWith("_drill");
    }

    public static boolean isValidDrillingFluid(Fluid fluid) {
        if (fluid == Fluids.WATER) return true;
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid);
        return MI_LUBRICANT.equals(id);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DeepVeinMinerBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        VeinRegionCoord region = VeinRegionCoord.fromBlock(pos.getX(), pos.getZ());
        ResourceLocation dimId = serverLevel.dimension().location();
        Holder<Biome> centerBiome = serverLevel.getUncachedNoiseBiome(
                region.centerBlockX() >> 2, 16, region.centerBlockZ() >> 2);
        GeneratedVeinInstance vein = VeinRegistry.resolveRegion(serverLevel.getSeed(), dimId, region, centerBiome);
        if (vein.isEmpty() || vein.definition() == null) {
            be.progressTicks = 0;
            return;
        }

        long maxOps = Math.max(1000L, Math.round(BASE_MAX_RESERVE_OPS * vein.richness()));
        UndergroundResourceSavedData saved = UndergroundResourceSavedData.get(serverLevel);
        if (saved.getVeinExtractedOps(region) >= maxOps) {
            be.progressTicks = 0;
            return;
        }

        if (be.storedEu < EU_PER_CYCLE || be.fluidTank.getFluidAmount() < FLUID_PER_CYCLE) {
            return;
        }

        if (be.drillCyclesRemaining <= 0) {
            ItemStack drill = be.items.getStackInSlot(0);
            if (!isDrillConsumable(drill)) {
                return;
            }
            be.items.extractItem(0, 1, false);
            be.drillCyclesRemaining = CYCLES_PER_DRILL_HEAD;
            be.setChanged();
        }

        boolean lubricated = MI_LUBRICANT.equals(BuiltInRegistries.FLUID.getKey(be.fluidTank.getFluid().getFluid()));
        int targetTicks = lubricated ? LUBRICATED_CYCLE_TICKS : BASE_CYCLE_TICKS;
        be.progressTicks++;
        if (be.progressTicks < targetTicks) {
            return;
        }

        // Roll ore strictly from this region's real vein definition
        ItemStack mined = be.rollVeinOutput(vein.definition(), vein.seed(), be.cycleCounter);
        if (mined.isEmpty() || !be.canInsertOutput(mined)) {
            return;
        }

        be.progressTicks = 0;
        be.storedEu -= EU_PER_CYCLE;
        be.fluidTank.drain(FLUID_PER_CYCLE, IFluidHandler.FluidAction.EXECUTE);
        be.drillCyclesRemaining--;
        be.cycleCounter++;
        be.insertOutput(mined);
        saved.addVeinExtractedOps(region, 1L);
        be.setChanged();
    }

    private ItemStack rollVeinOutput(VeinDefinition def, long veinSeed, long opIndex) {
        long h1 = VeinHashMath.mix64(veinSeed ^ (opIndex * 0x9e3779b97f4a7c15L) ^ worldPosition.asLong());
        double r = VeinHashMath.toUnitDouble(h1);
        long h2 = VeinHashMath.mix64(h1 ^ 0xbf58476d1ce4e5b9L);

        List<VeinOreEntry> pool;
        if (!def.ultraRareOres().isEmpty() && r < 0.01) {
            pool = def.ultraRareOres();
        } else if (!def.rareOres().isEmpty() && r < 0.06) {
            pool = def.rareOres();
        } else if (!def.byproductOres().isEmpty() && r < 0.22) {
            pool = def.byproductOres();
        } else if (!def.secondaryOres().isEmpty() && r < 0.50) {
            pool = def.secondaryOres();
        } else {
            pool = def.primaryOres();
        }
        if (pool.isEmpty()) return ItemStack.EMPTY;

        VeinOreEntry chosen = pool.get(VeinHashMath.toRangeInt(h2, 0, pool.size() - 1));
        return mapOreBlockToRawDrop(chosen.primaryDisplayId());
    }

    public static ItemStack mapOreBlockToRawDrop(ResourceLocation oreBlockId) {
        String ns = oreBlockId.getNamespace();
        String p = oreBlockId.getPath();
        if (p.startsWith("deepslate_")) p = p.substring("deepslate_".length());
        if (p.startsWith("nether_")) p = p.substring("nether_".length());
        if (p.endsWith("_ore")) p = p.substring(0, p.length() - 4);

        // Explicit crystal / vanilla drop mappings
        if (ns.equals("minecraft")) {
            return switch (p) {
                case "coal" -> new ItemStack(Items.COAL, 2);
                case "copper" -> new ItemStack(Items.RAW_COPPER, 2);
                case "iron" -> new ItemStack(Items.RAW_IRON, 1);
                case "gold" -> new ItemStack(Items.RAW_GOLD, 1);
                case "redstone" -> new ItemStack(Items.REDSTONE, 4);
                case "lapis" -> new ItemStack(Items.LAPIS_LAZULI, 4);
                case "diamond" -> new ItemStack(Items.DIAMOND, 1);
                case "quartz" -> new ItemStack(Items.QUARTZ, 2);
                default -> fallbackBlockItem(oreBlockId);
            };
        }
        if (ns.equals(MIB.ID)) {
            ResourceLocation dropId = switch (p) {
                case "apatite" -> MIB.id("apatite_crystal");
                case "fluorite" -> MIB.id("fluorite_crystal");
                case "dimensional_crystal" -> MIB.id("dimensional_crystal_shard");
                default -> MIB.id("raw_" + p);
            };
            if (BuiltInRegistries.ITEM.containsKey(dropId)) {
                return new ItemStack(BuiltInRegistries.ITEM.get(dropId), 1);
            }
        }
        if (ns.equals("modern_industrialization")) {
            ResourceLocation rawId = ResourceLocation.fromNamespaceAndPath(ns, "raw_" + p);
            if (BuiltInRegistries.ITEM.containsKey(rawId)) {
                return new ItemStack(BuiltInRegistries.ITEM.get(rawId), 1);
            }
            ResourceLocation dustId = ResourceLocation.fromNamespaceAndPath(ns, p + "_crushed_dust");
            if (BuiltInRegistries.ITEM.containsKey(dustId)) {
                return new ItemStack(BuiltInRegistries.ITEM.get(dustId), 1);
            }
            ResourceLocation plainId = ResourceLocation.fromNamespaceAndPath(ns, p);
            if (BuiltInRegistries.ITEM.containsKey(plainId)) {
                return new ItemStack(BuiltInRegistries.ITEM.get(plainId), 1);
            }
        }
        return fallbackBlockItem(oreBlockId);
    }

    private static ItemStack fallbackBlockItem(ResourceLocation blockId) {
        Item item = BuiltInRegistries.ITEM.get(blockId);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, 1);
    }

    private boolean canInsertOutput(ItemStack stack) {
        ItemStack rem = stack.copy();
        for (int i = 1; i < items.getSlots(); i++) {
            rem = items.insertItem(i, rem, true);
            if (rem.isEmpty()) return true;
        }
        return false;
    }

    private void insertOutput(ItemStack stack) {
        ItemStack rem = stack.copy();
        for (int i = 1; i < items.getSlots(); i++) {
            rem = items.insertItem(i, rem, false);
            if (rem.isEmpty()) return;
        }
    }

    public IItemHandler getItemHandler() { return externalItems; }
    public IFluidHandler getFluidHandler() { return fluidTank; }
    public MIEnergyStorage getEnergyStorage() { return energyStorage; }
    public long getStoredEu() { return storedEu; }
    public int getDrillCyclesRemaining() { return drillCyclesRemaining; }
    public int getDrillHeadCount() { return items.getStackInSlot(0).getCount(); }
    public FluidStack getStoredFluid() { return fluidTank.getFluid(); }

    public int getTotalOutputCount() {
        int sum = 0;
        for (int i = 1; i < items.getSlots(); i++) {
            sum += items.getStackInSlot(i).getCount();
        }
        return sum;
    }

    public ItemStack extractFirstOutput() {
        for (int i = 1; i < items.getSlots(); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!s.isEmpty()) {
                return items.extractItem(i, s.getCount(), false);
            }
        }
        return ItemStack.EMPTY;
    }

    public long getRemainingReservePercent(ServerLevel level) {
        VeinRegionCoord region = VeinRegionCoord.fromBlock(worldPosition.getX(), worldPosition.getZ());
        Holder<Biome> b = level.getUncachedNoiseBiome(region.centerBlockX() >> 2, 16, region.centerBlockZ() >> 2);
        GeneratedVeinInstance vein = VeinRegistry.resolveRegion(level.getSeed(), level.dimension().location(), region, b);
        if (vein.isEmpty()) return 0L;
        long maxOps = Math.max(1000L, Math.round(BASE_MAX_RESERVE_OPS * vein.richness()));
        long used = UndergroundResourceSavedData.get(level).getVeinExtractedOps(region);
        return Math.max(0L, Math.round(((maxOps - used) * 100.0) / maxOps));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("eu", storedEu);
        tag.putInt("progress", progressTicks);
        tag.putInt("drill_cycles", drillCyclesRemaining);
        tag.putLong("ops", cycleCounter);
        tag.put("items", items.serializeNBT(registries));
        tag.put("fluid", fluidTank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        storedEu = tag.getLong("eu");
        progressTicks = tag.getInt("progress");
        drillCyclesRemaining = tag.getInt("drill_cycles");
        cycleCounter = tag.getLong("ops");
        if (tag.contains("items")) items.deserializeNBT(registries, tag.getCompound("items"));
        if (tag.contains("fluid")) fluidTank.readFromNBT(registries, tag.getCompound("fluid"));
    }
}
