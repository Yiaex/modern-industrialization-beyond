package com.mib.modern_industrialization_beyond.material;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Tier milestone industrial materials spanning Steam Bronze through ST (Spacetime),
 * each equipped with concise default + Shift engineering tooltips.
 */
public final class MIBMaterials {
    public static class TierMaterialItem extends Item {
        private final String stageCode;
        private final String detailKey;

        public TierMaterialItem(String stageCode, String detailKey, Properties properties) {
            super(properties);
            this.stageCode = stageCode;
            this.detailKey = detailKey;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
            super.appendHoverText(stack, ctx, tips, flag);
            tips.add(Component.translatable("tooltip." + MIB.ID + ".material.stage", stageCode)
                    .withStyle(ChatFormatting.AQUA));
            if (flag.hasShiftDown()) {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".material." + detailKey)
                        .withStyle(ChatFormatting.GRAY));
            } else {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    private static final List<DeferredItem<Item>> ALL = new ArrayList<>();

    // Steam Bronze / Steel transition
    public static final DeferredItem<Item> BRONZE_INDUSTRIAL_FRAME = register("bronze_industrial_frame", "Steam-Bronze");
    public static final DeferredItem<Item> REFRACTORY_GASKET = register("refractory_gasket", "Steam-Bronze");

    // MV Large-Machine Exclusive Intermediates
    public static final DeferredItem<Item> ULTRAFINE_INDUSTRIAL_SLURRY_DUST = register("ultrafine_industrial_slurry_dust", "MV");
    public static final DeferredItem<Item> HIGH_DENSITY_ALLOY_BILLET = register("high_density_alloy_billet", "MV");
    public static final DeferredItem<Item> PRECISION_SERVO_ASSEMBLY = register("precision_servo_assembly", "MV");

    // IV: Precision Industrial Age (Semiconductor / Lithography)
    public static final DeferredItem<Item> HIGH_PURITY_SILICON_INGOT = register("high_purity_silicon_ingot", "IV");
    public static final DeferredItem<Item> MONOCRYSTALLINE_SILICON_WAFER = register("monocrystalline_silicon_wafer", "IV");
    public static final DeferredItem<Item> PHOTOLITHOGRAPHY_MICROPROCESSOR = register("photolithography_microprocessor", "IV");

    // LuV: Nano Industrial Age (Carbon Nano / CVD)
    public static final DeferredItem<Item> GRAPHENE_SHEET = register("graphene_sheet", "LuV");
    public static final DeferredItem<Item> CARBON_NANOTUBE_FIBER = register("carbon_nanotube_fiber", "LuV");
    public static final DeferredItem<Item> NANO_SUPERCONDUCTOR_WIRE = register("nano_superconductor_wire", "LuV");

    // ZPM: Fusion Industrial Age (Plasma / Neutron Containment)
    public static final DeferredItem<Item> NEUTRON_RESISTANT_ALLOY_PLATE = register("neutron_resistant_alloy_plate", "ZPM");
    public static final DeferredItem<Item> FUSION_CONTROL_CORE = register("fusion_control_core", "ZPM");

    // QT: Quantum Industrial Age (Quantum Compute / Dense UU)
    public static final DeferredItem<Item> QUANTUM_COMPUTE_CORE = register("quantum_compute_core", "QT");
    public static final DeferredItem<Item> DENSE_UU_CRYSTAL = register("dense_uu_crystal", "QT");

    // ST: Spacetime Industrial Age (Antimatter / Exotic Matter / Dimensional)
    public static final DeferredItem<Item> ANTIMATTER_CONTAINMENT_CELL = register("antimatter_containment_cell", "ST");
    public static final DeferredItem<Item> EXOTIC_MATTER_CORE = register("exotic_matter_core", "ST");
    public static final DeferredItem<Item> SPACETIME_STABILIZED_ALLOY_PLATE = register("spacetime_stabilized_alloy_plate", "ST");

    public static final DeferredItem<Item> IV_OVERCLOCK_UPGRADE = register("iv_overclock_upgrade", "IV");
    public static final DeferredItem<Item> LUV_OVERCLOCK_UPGRADE = register("luv_overclock_upgrade", "LuV");
    public static final DeferredItem<Item> ZPM_OVERCLOCK_UPGRADE = register("zpm_overclock_upgrade", "ZPM");

    private MIBMaterials() {}

    private static DeferredItem<Item> register(String name, String stageCode) {
        DeferredItem<Item> item = MIBRegistries.ITEMS.register(
                name, () -> new TierMaterialItem(stageCode, name, new Item.Properties()));
        ALL.add(item);
        return item;
    }

    public static List<DeferredItem<Item>> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static void init() {
        // Trigger static registration
    }
}
