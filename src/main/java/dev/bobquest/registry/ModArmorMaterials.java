package dev.bobquest.registry;

import java.util.List;
import java.util.function.Supplier;

import dev.bobquest.Bobquest;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Diamond armor that looks like a vanilla kind, tinted in the item's own color (see {@link dev.bobquest.gear.UniqueArmorItem}). */
public final class ModArmorMaterials {
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Bobquest.MODID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> TINTED_LEATHER = register("tinted_leather", () -> List.of(
            layer("leather", "", true), layer("leather", "_overlay", false)));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> TINTED_CHAIN = register("tinted_chain", () -> List.of(layer("chainmail", "", true)));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> TINTED_IRON = register("tinted_iron", () -> List.of(layer("iron", "", true)));

    private ModArmorMaterials() {
    }

    private static ArmorMaterial.Layer layer(String texture, String suffix, boolean tinted) {
        return new ArmorMaterial.Layer(ResourceLocation.withDefaultNamespace(texture), suffix, tinted);
    }

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> register(String name, Supplier<List<ArmorMaterial.Layer>> layers) {
        return MATERIALS.register(name, () -> {
            ArmorMaterial diamond = ArmorMaterials.DIAMOND.value();
            return new ArmorMaterial(diamond.defense(), diamond.enchantmentValue(), diamond.equipSound(), diamond.repairIngredient(),
                    layers.get(), diamond.toughness(), diamond.knockbackResistance());
        });
    }

    public static void register(IEventBus modBus) {
        MATERIALS.register(modBus);
    }
}
