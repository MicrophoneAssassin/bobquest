package dev.bobquest.gear;

import dev.bobquest.Bobquest;
import dev.bobquest.magic.Spells;
import dev.bobquest.perk.SmithingPerks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Gear bonuses that aren't attributes, and keeping an improved item's own attributes right. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class GearEvents {
    static final int EMBERS_TICKS = 60;
    static final int FROST_TICKS = 40;
    static final float LEECH_HEAL = 2.0f;

    private GearEvents() {
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        GearBonus bonus = weaponBonus(event.getSource(), target);
        if (bonus == GearBonus.EMBERS) {
            target.igniteForTicks(EMBERS_TICKS);
        } else if (bonus == GearBonus.FROST) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FROST_TICKS, 1), event.getSource().getEntity());
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (weaponBonus(event.getSource(), event.getEntity()) == GearBonus.LEECHING
                && event.getSource().getEntity() instanceof ServerPlayer player) {
            player.heal(LEECH_HEAL);
        }
    }

    private static GearBonus weaponBonus(DamageSource source, LivingEntity target) {
        ItemStack weapon = weapon(source, target);
        return weapon == null ? null : FoundGear.bonusOf(weapon);
    }

    /** The weapon a player hit someone else with: the held one, or the bow an arrow came from. Null if it was no player, or a spell. */
    static ItemStack weapon(DamageSource source, LivingEntity target) {
        if (!(source.getEntity() instanceof ServerPlayer player) || player == target || source.is(DamageTypes.THORNS)
                || Spells.isSpell(source)) {
            return null;
        }
        return source.getWeaponItem();
    }

    /**
     * An improved item stores its attributes, so a netherite upgrade would keep the diamond ones, and armor improved
     * in 0.1.0 or earlier lost its own armor points. Putting the item's own attributes back fixes both, on old items too.
     */
    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (SmithingPerks.qualityOf(stack) != null) {
            SmithingPerks.ownModifiers(stack).modifiers().forEach(
                    entry -> event.replaceModifier(entry.attribute(), entry.modifier(), entry.slot()));
        }
    }
}
