package dev.bobquest.magic;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import dev.bobquest.Bobquest;
import dev.bobquest.gear.FoundGear;
import dev.bobquest.gear.GearBonus;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.skill.Skill;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The wands there are, and what a wand changes about the spell it casts: its power, mana cost, cooldown and wear. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Wands {
    static final double THRIFT = 0.75;
    static final double QUICKENING = 0.75;
    private static final ResourceLocation POWER_ID = Bobquest.id("wand_power");

    /** Every wand, by id. */
    public static final Map<String, DeferredItem<WandItem>> ALL = new LinkedHashMap<>();

    private Wands() {
    }

    /** Called once by the item registry. */
    public static void register(DeferredRegister.Items items) {
        add(items, "fire_wand", SpellRegistry.FIREBOLT_SPELL::get, Skill.SORCERY);
        add(items, "ice_wand", SpellRegistry.ICICLE_SPELL::get, Skill.SORCERY);
        add(items, "healing_wand", SpellRegistry.HEAL_SPELL::get, Skill.MENDING);
    }

    private static void add(DeferredRegister.Items items, String id, Supplier<AbstractSpell> spell, Skill skill) {
        ALL.put(id, items.register(id, () -> new WandItem(spell, skill, new Item.Properties())));
    }

    public static boolean isWand(ItemStack stack) {
        return stack.getItem() instanceof WandItem;
    }

    // ---- Bonuses ----

    static int manaCost(ItemStack wand, int cost) {
        return FoundGear.bonusOf(wand) == GearBonus.THRIFT ? (int) Math.ceil(cost * THRIFT) : cost;
    }

    static int cooldown(ItemStack wand, int ticks) {
        return FoundGear.bonusOf(wand) == GearBonus.QUICKENING ? (int) Math.ceil(ticks * QUICKENING) : ticks;
    }

    // ---- Casting ----

    /** The wand this player is casting the spell with right now, or null. Spells from a book or staff give another item. */
    private static ItemStack castingWand(ServerPlayer player, String spellId, CastSource source) {
        MagicData magic = MagicData.getPlayerMagicData(player);
        ItemStack stack = magic.getPlayerCastingItem();
        return source == CastSource.SPELLBOOK && magic.isCasting() && stack.getItem() instanceof WandItem wand
                && wand.spell().getSpellId().equals(spellId) ? stack : null;
    }

    /** Just before the spell takes effect. */
    @SubscribeEvent
    static void onCast(SpellOnCastEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack wand = castingWand(player, event.getSpellId(), event.getCastSource());
        if (wand == null) {
            return;
        }
        event.setManaCost(manaCost(wand, event.getManaCost()));
        // Only for this one cast: as an attribute of the wand it would change the spells of a book too.
        AttributeInstance power = player.getAttribute(AttributeRegistry.SPELL_POWER);
        if (power != null) {
            power.addOrUpdateTransientModifier(new AttributeModifier(POWER_ID, WandItem.power(wand) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            PerkSupport.later(() -> power.removeModifier(POWER_ID));
        }
        boolean offhand = SpellSelectionManager.OFFHAND.equals(MagicData.getPlayerMagicData(player).getCastingEquipmentSlot());
        wand.hurtAndBreak(1, player, offhand ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND);
    }

    @SubscribeEvent
    static void onCooldown(SpellCooldownAddedEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemStack wand = castingWand(player, event.getSpell().getSpellId(), event.getCastSource());
            if (wand != null) {
                event.setEffectiveCooldown(cooldown(wand, event.getEffectiveCooldown()));
            }
        }
    }

    /** Shows the spell's cooldown on the wand, like an ender pearl's, also when the spell was cast from a book. */
    @SubscribeEvent
    static void onCooldownAdded(SpellCooldownAddedEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (DeferredItem<WandItem> wand : ALL.values()) {
                if (wand.get().spell() == event.getSpell()) {
                    player.getCooldowns().addCooldown(wand.get(), event.getEffectiveCooldown());
                }
            }
        }
    }
}
