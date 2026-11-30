package com.mib.modern_industrialization_beyond.engineering;

import aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.engineering.source.AE2TerminalBridgeRegistry;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.network.S2CHologramSyncPacket;
import com.mib.modern_industrialization_beyond.network.S2COpenEngineeringScreenPacket;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureDiagnostic;
import com.mib.modern_industrialization_beyond.structure.StructureScanner;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Industrial Engineering Terminal — portable 9-mode multiblock engineering tool
 * supporting MIB v2/v1 machines AND all adapted vanilla MI & third-party MI addon multiblocks.
 */
public class IndustrialEngineeringTerminalItem extends Item {
    public IndustrialEngineeringTerminalItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static TerminalConfigData getConfig(ItemStack stack) {
        TerminalConfigData data = stack.get(MIBDataComponents.TERMINAL_CONFIG.get());
        return data != null ? data.sanitize() : TerminalConfigData.DEFAULT.sanitize();
    }

    public static void setConfig(ItemStack stack, TerminalConfigData config) {
        stack.set(MIBDataComponents.TERMINAL_CONFIG.get(), config.sanitize());
    }

    /**
     * Evaluates the TRUE live AE2 wireless network state for this terminal (never trusts stale NBT alone!).
     */
    public static AE2LinkStatus resolveLiveAe2Status(ServerPlayer player, ItemStack stack) {
        if (!AE2TerminalBridgeRegistry.isAe2BridgeInstalled()) {
            return AE2LinkStatus.NOT_INSTALLED;
        }
        if (!stack.has(MIBDataComponents.LINKED_AE2_POS.get())) {
            return AE2LinkStatus.UNLINKED;
        }
        var bridge = AE2TerminalBridgeRegistry.get();
        if (bridge != null && bridge.isAvailable(player, stack)) {
            return AE2LinkStatus.ONLINE;
        }
        return AE2LinkStatus.OFFLINE_OR_OUT_OF_RANGE;
    }

    public static void sendTerminalStatus(ServerPlayer sp, ItemStack stack) {
        TerminalConfigData cfg = getConfig(stack);
        setConfig(stack, cfg);
        ConstructionTaskManager mgr = ConstructionTaskManager.get(sp.serverLevel());
        var task = mgr.getActiveTask(sp.getUUID());
        AE2LinkStatus ae2Status = resolveLiveAe2Status(sp, stack);
        GlobalPos linkedPos = stack.get(MIBDataComponents.LINKED_AE2_POS.get());
        String ae2PosStr = linkedPos != null
                ? (linkedPos.dimension().location().getPath() + " " + linkedPos.pos().toShortString())
                : "";

        boolean hasBp = false;
        String bpSummary = "";
        ItemStack offhand = sp.getOffhandItem();
        if (offhand.getItem() instanceof IndustrialBlueprintItem) {
            BlueprintData bp = IndustrialBlueprintItem.getBlueprint(offhand);
            if (bp != null) {
                hasBp = true;
                bpSummary = bp.machineId().getPath() + " | " + bp.casingTier().code() + " | " + bp.hatchOverrides().size() + " hatches";
            }
        }

        PacketDistributor.sendToPlayer(sp, new S2COpenEngineeringScreenPacket(
                cfg,
                task != null,
                task != null && task.paused,
                task != null ? task.machineId.toString() : "",
                task != null ? task.completedOps : 0,
                task != null ? task.operations.size() : 0,
                task != null && task.pauseReason != null ? task.pauseReason : "",
                mgr.getPendingReturnItemCount(sp.getUUID()),
                ae2Status.ordinal(),
                ae2PosStr,
                hasBp,
                bpSummary));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        TerminalConfigData cfg = getConfig(stack);

        if (player.isShiftKeyDown()) {
            // Shift + Right-click in air: quick-cycle normal operational modes (never lands on Maintenance MIGRATE!)
            TerminalMode next = cfg.mode().nextNormalMode();
            if (!level.isClientSide) {
                setConfig(stack, cfg.withMode(next));
                player.displayClientMessage(
                        Component.translatable("message." + MIB.ID + ".terminal.mode_switched", next.displayName()),
                        true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        // Normal Right-click in air: open Engineering Terminal GUI workstation with live server status
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            sendTerminalStatus(sp, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;

        ItemStack stack = context.getItemInHand();
        TerminalConfigData cfg = getConfig(stack);
        BlockPos clicked = context.getClickedPos();
        ServerLevel serverLevel = sp.serverLevel();

        ResourceLocation clickedId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(clicked).getBlock());
        UnifiedMultiblockDefinition clickedDef = UnifiedStructureRegistry.get(clickedId);

        BlockPos anchorPos;
        Direction facing;
        ResourceLocation machineId;
        String variantId;
        TechTier tier;

        if (clickedDef != null) {
            // Clicked directly on a MIB or vanilla MI multiblock controller!
            anchorPos = clicked;
            machineId = clickedId;
            BlockEntity be = level.getBlockEntity(clicked);
            facing = (be instanceof MultiblockMachineBlockEntity mb)
                    ? mb.getOrientation().facingDirection
                    : cfg.resolveFacing(player.getDirection().getOpposite());
            variantId = clickedDef.defaultVariant().variantId();
            tier = cfg.targetTier().isAtLeast(clickedDef.minTier()) ? cfg.targetTier() : clickedDef.minTier();
            if (be instanceof BeyondMultiblockBlockEntity beyond && beyond.getStructureCapabilities().valid()) {
                if (cfg.mode() != TerminalMode.UPGRADE && cfg.mode() != TerminalMode.MIGRATE) {
                    tier = beyond.getStructureCapabilities().machineTier();
                }
                if (beyond.getMatchedVariantId() != null && cfg.mode() != TerminalMode.MIGRATE) {
                    variantId = beyond.getMatchedVariantId();
                }
            }
            // Auto-sync terminal selection to clicked machine
            cfg = cfg.withSelection(machineId, variantId, tier);
            setConfig(stack, cfg);
        } else {
            // Clicked ground/surface -> resolve blueprint & structure bounds first so bottom layer rests cleanly on surface!
            anchorPos = null;
            facing = cfg.resolveFacing(player.getDirection().getOpposite());
            machineId = cfg.selectedMachineId();
            variantId = cfg.selectedVariantId();
            tier = cfg.targetTier();
        }

        // Check offhand Industrial Blueprint override
        BlueprintData blueprint = null;
        ItemStack offhand = player.getOffhandItem();
        if (offhand.getItem() instanceof IndustrialBlueprintItem) {
            if (cfg.mode() == TerminalMode.BLUEPRINT && clickedDef != null) {
                BlueprintData captured = IndustrialBlueprintItem.captureFromWorld(level, anchorPos);
                if (captured != null) {
                    IndustrialBlueprintItem.setBlueprint(offhand, captured);
                    sp.displayClientMessage(Component.translatable("message." + MIB.ID + ".blueprint.saved",
                            Component.translatable("block." + captured.machineId().getNamespace() + "." + captured.machineId().getPath()),
                            captured.variantId()), true);
                    return InteractionResult.SUCCESS;
                }
            } else {
                blueprint = IndustrialBlueprintItem.getBlueprint(offhand);
                if (blueprint != null && clickedDef == null) {
                    machineId = blueprint.machineId();
                    variantId = blueprint.variantId();
                    tier = blueprint.casingTier();
                }
            }
        }

        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(machineId);
        if (def == null) {
            sp.displayClientMessage(Component.translatable("message." + MIB.ID + ".terminal.unknown_machine"), true);
            return InteractionResult.SUCCESS;
        }
        StructureVariant variant = (cfg.mode() == TerminalMode.MIGRATE)
                ? def.getVariant(variantId)
                : def.getPublicVariant(variantId);
        if (variant == null) variant = def.defaultVariant();

        // Compute authoritative controller anchor using the structure's independent StructureAnchorProfile
        if (anchorPos == null) {
            anchorPos = variant.anchorProfile().resolveControllerPosForFaceClick(
                    clicked, context.getClickedFace(), facing);
        }

        switch (cfg.mode()) {
            case PREVIEW -> {
                PacketDistributor.sendToPlayer(sp, new S2CHologramSyncPacket(
                        true, machineId, variant.variantId(), anchorPos, facing, tier));
                sp.displayClientMessage(Component.translatable("message." + MIB.ID + ".terminal.hologram_projected",
                        Component.translatable("block." + machineId.getNamespace() + "." + machineId.getPath()),
                        anchorPos.toShortString()), true);
            }
            case SCAN -> {
                StructureDiagnostic.ScanResult scan = StructureScanner.scan(
                        serverLevel, anchorPos, facing, def, variant, tier);
                PacketDistributor.sendToPlayer(sp, new S2CHologramSyncPacket(
                        true, machineId, variant.variantId(), anchorPos, facing, tier));
                if (scan.valid()) {
                    sp.displayClientMessage(Component.translatable("message." + MIB.ID + ".terminal.scan_valid",
                            scan.correctCount(), scan.totalRequired()), true);
                } else {
                    String firstReason = scan.problems().isEmpty() ? "incomplete" : scan.problems().getFirst().reasonKey();
                    sp.displayClientMessage(Component.translatable("message." + MIB.ID + ".terminal.scan_problems",
                            scan.missingCount(), scan.wrongCount(), firstReason), true);
                }
            }
            case BUILD, COMPLETE, REPAIR, DISMANTLE, UPGRADE, MIGRATE -> {
                ConstructionTaskManager mgr = ConstructionTaskManager.get(serverLevel);
                Component msg = mgr.submitTask(
                        serverLevel, sp, stack, cfg, cfg.mode(), machineId, variant.variantId(),
                        anchorPos, facing, tier, blueprint);
                sp.displayClientMessage(msg, true);
            }
            case BLUEPRINT -> {
                sp.displayClientMessage(Component.translatable("message." + MIB.ID + ".terminal.blueprint_hint"), true);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        TerminalConfigData cfg = getConfig(stack);
        tips.add(Component.translatable("tooltip." + MIB.ID + ".terminal.mode", cfg.mode().displayName())
                .withStyle(ChatFormatting.GOLD));
        tips.add(Component.translatable("tooltip." + MIB.ID + ".terminal.selected",
                Component.translatable("block." + cfg.selectedMachineId().getNamespace() + "." + cfg.selectedMachineId().getPath()),
                cfg.targetTier().code())
                .withStyle(ChatFormatting.AQUA));

        GlobalPos ae2Pos = stack.get(MIBDataComponents.LINKED_AE2_POS.get());
        if (!AE2TerminalBridgeRegistry.isAe2BridgeInstalled()) {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".terminal.ae2_absent")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else if (ae2Pos != null) {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".terminal.ae2_linked", ae2Pos.pos().toShortString())
                    .withStyle(ChatFormatting.GREEN));
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".terminal.ae2_unlinked")
                    .withStyle(ChatFormatting.YELLOW));
        }

        if (flag.hasShiftDown()) {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".terminal.controls_1").withStyle(ChatFormatting.GRAY));
            tips.add(Component.translatable("tooltip." + MIB.ID + ".terminal.controls_2").withStyle(ChatFormatting.GRAY));
            tips.add(Component.translatable("tooltip." + MIB.ID + ".terminal.sources",
                    cfg.useInventory() ? "ON" : "OFF",
                    cfg.useBackpacks() ? "ON" : "OFF",
                    cfg.useAe2() ? "ON" : "OFF",
                    cfg.maxBlocksPerTick()).withStyle(ChatFormatting.DARK_AQUA));
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
