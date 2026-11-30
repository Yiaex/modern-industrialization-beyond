package com.mib.modern_industrialization_beyond.engineering;

import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Industrial Blueprint item: stores ONLY pure structural geometry/tier/hatch layout metadata.
 * Strictly NEVER stores process memory, items, fluids, energy, or AE2 patterns.
 */
public class IndustrialBlueprintItem extends Item {
    public IndustrialBlueprintItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Nullable
    public static BlueprintData getBlueprint(ItemStack stack) {
        return stack.get(MIBDataComponents.BLUEPRINT_DATA.get());
    }

    public static void setBlueprint(ItemStack stack, BlueprintData data) {
        stack.set(MIBDataComponents.BLUEPRINT_DATA.get(), data);
    }

    public static void clearBlueprint(ItemStack stack) {
        stack.remove(MIBDataComponents.BLUEPRINT_DATA.get());
    }

    /**
     * Captures ONLY structural metadata from a world multiblock controller.
     * Never accesses or copies process memory, inventories, fluids, or AE2 patterns.
     */
    @Nullable
    public static BlueprintData captureFromWorld(Level level, BlockPos controllerPos) {
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(controllerPos).getBlock());
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(blockId);
        if (def == null) {
            return null;
        }
        Direction facing = Direction.NORTH;
        TechTier casingTier = def.minTier();
        TechTier coreTier = def.minTier();
        StructureVariant variant = def.defaultVariant();

        BlockEntity be = level.getBlockEntity(controllerPos);
        if (be instanceof MultiblockMachineBlockEntity mb) {
            facing = mb.getOrientation().facingDirection;
        }
        if (be instanceof BeyondMultiblockBlockEntity beyond) {
            if (beyond.getStructureCapabilities().valid()) {
                casingTier = beyond.getStructureCapabilities().machineTier();
                coreTier = beyond.getStructureCapabilities().parallelCoreTier();
            }
            if (beyond.getMatchedVariantId() != null) {
                StructureVariant matched = def.getPublicVariant(beyond.getMatchedVariantId());
                if (matched != null) {
                    variant = matched;
                }
            }
        }

        // Capture hatch positions (block IDs ONLY — zero NBT/inventory/pattern data!)
        Map<String, String> hatches = new LinkedHashMap<>();
        for (StructureCell cell : variant.cells().values()) {
            if (!cell.allowsHatch()) continue;
            BlockPos worldPos = StructureVariant.toWorldPos(controllerPos, facing, cell.relativePos());
            if (!level.isLoaded(worldPos)) continue;
            if (level.getBlockEntity(worldPos) instanceof HatchBlockEntity) {
                ResourceLocation hatchId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(worldPos).getBlock());
                String key = cell.relativePos().getX() + "," + cell.relativePos().getY() + "," + cell.relativePos().getZ();
                hatches.put(key, hatchId.toString());
            }
        }

        return new BlueprintData(
                blockId,
                variant.structureVersion(),
                variant.variantId(),
                casingTier,
                coreTier,
                facing.getName(),
                hatches);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;

        if (!level.isClientSide) {
            BlueprintData data = captureFromWorld(level, context.getClickedPos());
            if (data != null) {
                setBlueprint(context.getItemInHand(), data);
                player.displayClientMessage(
                        Component.translatable("message." + MIB.ID + ".blueprint.saved",
                                Component.translatable("block." + data.machineId().getNamespace() + "." + data.machineId().getPath()),
                                data.variantId()),
                        true);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        BlueprintData data = getBlueprint(stack);
        if (data == null) {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".blueprint.empty").withStyle(ChatFormatting.GRAY));
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".blueprint.machine",
                    Component.translatable("block." + data.machineId().getNamespace() + "." + data.machineId().getPath()))
                    .withStyle(ChatFormatting.AQUA));
            tips.add(Component.translatable("tooltip." + MIB.ID + ".blueprint.meta",
                    data.variantId(), data.casingTier().code(), data.hatchOverrides().size())
                    .withStyle(ChatFormatting.GREEN));
            if (flag.hasShiftDown()) {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".blueprint.pure_structure_note")
                        .withStyle(ChatFormatting.DARK_GRAY));
            } else {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }
}
