package dev.bobquest.magic;

import dev.bobquest.Bobquest;
import dev.bobquest.gear.FoundGear;
import dev.bobquest.gear.GearBonus;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.item.weapons.StaffItem;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

/**
 * What wands and Iron's staffs have in common. Magic goes from the spellbook (never wears out) to a wand (stronger, for
 * one element) to a staff (strongest, for every spell). A wand or staff in the main hand counts for the spells it
 * helps however they are cast, by right-clicking or with the cast key, and wears by one for each.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Focuses {
    /** What every staff adds to the power of all spells. Those of an element keep their 15% more for it. */
    public static final double STAFF_POWER = 0.4;
    /** How many casts the two plain staffs last, and the ones with an element. */
    public static final int STAFF_USES = 500;
    public static final int ELEMENT_STAFF_USES = 1000;
    static final double THRIFT = 0.75;
    static final double QUICKENING = 0.75;

    private Focuses() {
    }

    public static boolean isStaff(ItemStack stack) {
        return stack.getItem() instanceof StaffItem;
    }

    /** Whether this is a wand or a staff. */
    public static boolean isFocus(ItemStack stack) {
        return Wands.isWand(stack) || isStaff(stack);
    }

    /** The spell power that a better quality raises: a wand's own element, or every spell's for a staff. */
    public static Holder<Attribute> power(ItemStack stack) {
        return stack.getItem() instanceof WandItem wand ? wand.power() : AttributeRegistry.SPELL_POWER;
    }

    /** Iron's staffs never wear out and are hardly stronger than a book. Called on the mod event bus. */
    public static void changeStaffs(ModifyDefaultComponentsEvent event) {
        event.getAllItems().filter(StaffItem.class::isInstance).toList().forEach(staff -> {
            ItemAttributeModifiers own = staff.components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            event.modify(staff, changes -> changes
                    .set(DataComponents.MAX_STACK_SIZE, 1)
                    .set(DataComponents.MAX_DAMAGE, staffUses(staff))
                    .set(DataComponents.DAMAGE, 0)
                    .set(DataComponents.ATTRIBUTE_MODIFIERS, stronger(own)));
        });
    }

    private static int staffUses(Item staff) {
        return staff == ItemRegistry.GRAYBEARD_STAFF.get() || staff == ItemRegistry.ARTIFICER_STAFF.get() ? STAFF_USES : ELEMENT_STAFF_USES;
    }

    /** The same attributes with the spell power changed to {@link #STAFF_POWER}. */
    private static ItemAttributeModifiers stronger(ItemAttributeModifiers own) {
        return new ItemAttributeModifiers(own.modifiers().stream().map(Focuses::stronger).toList(), own.showInTooltip());
    }

    private static ItemAttributeModifiers.Entry stronger(ItemAttributeModifiers.Entry entry) {
        if (entry.attribute().value() != AttributeRegistry.SPELL_POWER.value()) {
            return entry;
        }
        AttributeModifier power = new AttributeModifier(entry.modifier().id(), STAFF_POWER, entry.modifier().operation());
        return new ItemAttributeModifiers.Entry(entry.attribute(), power, entry.slot());
    }

    // ---- Casting ----

    /** The wand or staff in the player's main hand if it helps spells of this school, else an empty stack. */
    static ItemStack heldFor(Player player, SchoolType school) {
        ItemStack held = player.getMainHandItem();
        boolean helps = held.getItem() instanceof WandItem wand ? wand.school() == school : isStaff(held);
        return helps ? held : ItemStack.EMPTY;
    }

    /** Just before a spell takes effect, and every half second for continuous ones. */
    @SubscribeEvent
    static void onCast(SpellOnCastEvent event) {
        if (FoundGear.bonusOf(heldFor(event.getEntity(), event.getSchoolType())) == GearBonus.THRIFT) {
            event.setManaCost((int) Math.ceil(event.getManaCost() * THRIFT));
        }
    }

    /** Once for every spell that was cast: after the last blast of one with several, and when a continuous one stops. */
    @SubscribeEvent
    static void onCooldown(SpellCooldownAddedEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack held = heldFor(player, event.getSpell().getSchoolType());
        if (held.isEmpty()) {
            return;
        }
        if (FoundGear.bonusOf(held) == GearBonus.QUICKENING) {
            event.setEffectiveCooldown((int) Math.ceil(event.getEffectiveCooldown() * QUICKENING));
        }
        held.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }
}
