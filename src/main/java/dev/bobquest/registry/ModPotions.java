package dev.bobquest.registry;

import java.util.ArrayList;
import java.util.List;

import dev.bobquest.Bobquest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModPotions {
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, Bobquest.MODID);

    /**
     * The base of every ingredient potion. It has no effects of its own: the effects are stored
     * on the stack, and its name comes from the stack's custom name. Having a potion at all lets
     * vanilla count it as brewed, which fires the brewed-potion event.
     */
    public static final DeferredHolder<Potion, Potion> BREW = POTIONS.register("brew", () -> new Potion("bobquest_brew"));

    private ModPotions() {
    }

    public static void register(IEventBus modBus) {
        POTIONS.register(modBus);
        modBus.addListener(ModPotions::hideFromCreative);
    }

    /** The bare base potion has no effects, so it stays out of the creative tabs. */
    private static void hideFromCreative(BuildCreativeModeTabContentsEvent event) {
        List<ItemStack> bare = new ArrayList<>();
        for (ItemStack stack : event.getParentEntries()) {
            if (isBare(stack)) {
                bare.add(stack);
            }
        }
        for (ItemStack stack : event.getSearchEntries()) {
            if (isBare(stack)) {
                bare.add(stack);
            }
        }
        for (ItemStack stack : bare) {
            event.remove(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    private static boolean isBare(ItemStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.potion().isPresent() && contents.potion().get().is(BREW.getKey());
    }
}
