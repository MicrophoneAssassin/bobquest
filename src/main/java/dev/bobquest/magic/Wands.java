package dev.bobquest.magic;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import dev.bobquest.skill.Skill;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The wands there are, one for each element that has one. */
public final class Wands {
    /** Every wand, by id. */
    public static final Map<String, DeferredItem<WandItem>> ALL = new LinkedHashMap<>();

    private Wands() {
    }

    /** Called once by the item registry. */
    public static void register(DeferredRegister.Items items) {
        add(items, "fire_wand", SchoolRegistry.FIRE, AttributeRegistry.FIRE_SPELL_POWER, Skill.SORCERY);
        add(items, "ice_wand", SchoolRegistry.ICE, AttributeRegistry.ICE_SPELL_POWER, Skill.SORCERY);
        add(items, "healing_wand", SchoolRegistry.HOLY, AttributeRegistry.HOLY_SPELL_POWER, Skill.MENDING);
    }

    private static void add(DeferredRegister.Items items, String id, Supplier<SchoolType> school, Holder<Attribute> power, Skill skill) {
        ALL.put(id, items.register(id, () -> new WandItem(school, power, skill, new Item.Properties())));
    }

    public static boolean isWand(ItemStack stack) {
        return stack.getItem() instanceof WandItem;
    }
}
