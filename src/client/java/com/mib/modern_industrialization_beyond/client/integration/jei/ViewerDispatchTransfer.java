package com.mib.modern_industrialization_beyond.client.integration.jei;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.mib.modern_industrialization_beyond.MIB;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.network.PacketDistributor;
import org.objectweb.asm.Type;

/** Uses Viewer's tested 0.2.9 transport. MIB doesn't register a second receipt or change an AE2 CPU. */
final class ViewerDispatchTransfer<M extends PatternEncodingTermMenu>
        implements IRecipeTransferHandler<M, MIBMultiblockJeiRecipe> {
    private static final String PACKAGE = "io.github.yiaex.multiblockviewer.adapters.ae2.";

    private record Bridge(Method receipt, Constructor<? extends CustomPacketPayload> packet,
                          CustomPacketPayload.Type<?> channel, int maxInputs) {
        static Bridge discover() throws ReflectiveOperationException {
            var loader = ViewerDispatchTransfer.class.getClassLoader();
            var receipt = Class.forName(PACKAGE + "DispatchReceipt", false, loader);
            var packet = Class.forName(PACKAGE + "WriteDispatchPattern", true, loader).asSubclass(CustomPacketPayload.class);
            return new Bridge(receipt.getMethod("create", ResourceLocation.class, String.class, Component.class),
                    packet.getConstructor(int.class, List.class, ItemStack.class),
                    (CustomPacketPayload.Type<?>) packet.getField("TYPE").get(null), packet.getField("MAX_INPUTS").getInt(null));
        }
    }

    private final Class<M> type;
    private final IRecipeTransferHandlerHelper helper;
    private final Bridge bridge;

    private ViewerDispatchTransfer(Class<M> type, IRecipeTransferHandlerHelper helper, Bridge bridge) {
        this.type = type;
        this.helper = helper;
        this.bridge = bridge;
    }

    static void register(IRecipeTransferRegistration registration) {
        try {
            var bridge = Bridge.discover();
            for (var menu : encodingMenus()) {
                registration.addRecipeTransferHandler(new ViewerDispatchTransfer<>(menu, registration.getTransferHelper(), bridge),
                        MIBMultiblockJeiCategory.RECIPE_TYPE);
            }
        } catch (ReflectiveOperationException | LinkageError | ClassCastException error) {
            MIB.LOGGER.warn("Cannot enable the optional Multiblock Viewer material dispatch bridge", error);
        }
    }

    @Override public Class<M> getContainerClass() { return type; }
    @Override public Optional<MenuType<M>> getMenuType() { return Optional.empty(); }
    @Override public RecipeType<MIBMultiblockJeiRecipe> getRecipeType() { return MIBMultiblockJeiCategory.RECIPE_TYPE; }

    @Override
    public IRecipeTransferError transferRecipe(M menu, MIBMultiblockJeiRecipe recipe, IRecipeSlotsView slots, Player player,
                                               boolean maxTransfer, boolean doTransfer) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(bridge.channel())) return unavailable();
        var materials = recipe.materials();
        var inputs = new ArrayList<GenericStack>();
        materials.items().forEach((item, count) -> inputs.add(new GenericStack(AEItemKey.of(item), count)));
        materials.sources().forEach((fluid, count) -> inputs.add(
                new GenericStack(AEFluidKey.of(fluid), (long) count * FluidType.BUCKET_VOLUME)));
        int capacity = Math.min(bridge.maxInputs(), menu.getProcessingInputSlots().length);
        if (inputs.isEmpty() || inputs.size() > capacity || inputs.stream().anyMatch(input -> input.amount() > Integer.MAX_VALUE)) {
            return helper.createUserErrorWithTooltip(Component.translatable("mbv.ae2.too_many_inputs", capacity));
        }
        if (!doTransfer) return null;

        var id = recipe.definition().machineId();
        var variant = recipe.currentVariant();
        String tier = recipe.previewTier().code();
        String choice = variant.variantId();
        Component detail = Component.literal(tier);
        if (!recipe.definition().isVanillaAdapted()) {
            choice += "/" + tier;
            var frame = recipe.previewFrame();
            if (frame != null) {
                choice += "/" + frame.name();
                detail = Component.translatable("jei." + MIB.ID + ".multiblock.dispatch_frame", detail, frame.displayName());
            }
        }
        Component name = Component.translatable("block." + id.getNamespace() + "." + id.getPath());
        Component label = recipe.definition().isVanillaAdapted() && !recipe.hasMultipleVariants()
                ? name : Component.translatable("jei." + MIB.ID + ".multiblock.dispatch_name",
                        name, Component.translatable(variant.displayNameKey()), detail);
        try {
            var receipt = (ItemStack) bridge.receipt().invoke(null, id, choice, label);
            var payload = bridge.packet().newInstance(menu.containerId, List.copyOf(inputs), receipt);
            PacketDistributor.sendToServer(payload);
            return null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MIB.LOGGER.warn("Failed to send MIB structure materials to the AE2 encoding terminal", error);
            return unavailable();
        }
    }

    private IRecipeTransferError unavailable() {
        return helper.createUserErrorWithTooltip(Component.translatable("jei." + MIB.ID + ".multiblock.dispatch_server"));
    }

    // JEI resolves exact menu classes. Use loader scan metadata before linking optional add-on classes.
    // Adapted from Yiaex/multiblock-viewer v0.2.9 (MIT).
    private static List<Class<? extends PatternEncodingTermMenu>> encodingMenus() {
        var children = new HashMap<Type, List<Type>>();
        for (var scan : ModList.get().getAllScanData()) {
            for (var entry : scan.getClasses()) {
                children.computeIfAbsent(entry.parent(), unused -> new ArrayList<>()).add(entry.clazz());
            }
        }
        var base = Type.getType(PatternEncodingTermMenu.class);
        var menus = new ArrayList<Class<? extends PatternEncodingTermMenu>>();
        menus.add(PatternEncodingTermMenu.class);
        var pending = new LinkedHashSet<>(children.getOrDefault(base, List.of()));
        var visited = new LinkedHashSet<Type>();
        visited.add(base);
        while (!pending.isEmpty()) {
            var type = pending.removeFirst();
            if (!visited.add(type)) continue;
            pending.addAll(children.getOrDefault(type, List.of()));
            try {
                var candidate = Class.forName(type.getClassName(), false, ViewerDispatchTransfer.class.getClassLoader());
                if (PatternEncodingTermMenu.class.isAssignableFrom(candidate) && !Modifier.isAbstract(candidate.getModifiers())) {
                    menus.add(candidate.asSubclass(PatternEncodingTermMenu.class));
                }
            } catch (ClassNotFoundException | LinkageError error) {
                MIB.LOGGER.debug("Could not inspect AE2 encoding menu {}", type.getClassName(), error);
            }
        }
        return List.copyOf(menus);
    }
}
