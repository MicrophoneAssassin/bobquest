package dev.bobquest.perk;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Effects of the Defense perk tree. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class DefensePerks {
    static final double TOUGHENED_ARMOR = 1.0;
    static final float SHIELD_BASH_STRENGTH = 1.0f;
    static final float THICK_SKIN = 0.9f;
    static final float REFLECT_SPEED = 1.6f;
    static final double REFLECT_RANGE = 48.0;
    static final float SECOND_WIND_BELOW = 0.3f;
    static final int SECOND_WIND_TICKS = 100;
    static final int SECOND_WIND_COOLDOWN = 60 * 20;
    static final double UNSHAKABLE = 0.5;
    static final int LAST_STAND_COOLDOWN = 5 * 60 * 20;
    static final float LAST_STAND_HEALTH = 2.0f;

    static final ResourceLocation TOUGHENED_ID = Bobquest.id("toughened");
    static final ResourceLocation UNSHAKABLE_ID = Bobquest.id("unshakable");
    /** Game times when each once-in-a-while perk is ready again. Saved with the player. */
    static final String SECOND_WIND_READY = Bobquest.MODID + ":second_wind_ready";
    static final String LAST_STAND_READY = Bobquest.MODID + ":last_stand_ready";

    private DefensePerks() {
    }

    static boolean fullArmor(LivingEntity entity) {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (entity.getItemBySlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Damage from /kill and the void ignores defense perks. */
    static boolean unstoppable(DamageSource source) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    static boolean ready(ServerPlayer player, String key) {
        return player.getPersistentData().getLong(key) <= player.level().getGameTime();
    }

    static void cooldown(ServerPlayer player, String key, int ticks) {
        player.getPersistentData().putLong(key, player.level().getGameTime() + ticks);
    }

    // ---- Always-on bonuses ----

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PerkSupport.keepModifier(player, Attributes.ARMOR, TOUGHENED_ID, TOUGHENED_ARMOR,
                    AttributeModifier.Operation.ADD_VALUE, SkillService.hasPerk(player, PerkList.DEFENSE_TOUGHENED));
            PerkSupport.keepModifier(player, Attributes.KNOCKBACK_RESISTANCE, UNSHAKABLE_ID, UNSHAKABLE,
                    AttributeModifier.Operation.ADD_VALUE, SkillService.hasPerk(player, PerkList.DEFENSE_UNSHAKABLE));
        }
    }

    // ---- Incoming damage ----

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || unstoppable(event.getSource())) {
            return;
        }
        if (player.isBlocking() && event.getSource().is(DamageTypeTags.IS_EXPLOSION)
                && SkillService.hasPerk(player, PerkList.DEFENSE_BULWARK)) {
            event.setCanceled(true);
            return;
        }
        if (fullArmor(player) && SkillService.hasPerk(player, PerkList.DEFENSE_THICK_SKIN)) {
            event.setAmount(event.getAmount() * THICK_SKIN);
        }
    }

    @SubscribeEvent
    static void onShieldBlock(LivingShieldBlockEvent event) {
        if (!event.getBlocked() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Entity direct = event.getDamageSource().getDirectEntity();
        if (direct instanceof AbstractArrow arrow && SkillService.hasPerk(player, PerkList.DEFENSE_REFLECT)) {
            Entity shooter = arrow.getOwner();
            ItemStack ammo = arrow.getPickupItemStackOrigin().copyWithCount(1);
            PerkSupport.later(() -> reflect(player, shooter, ammo));
        } else if (direct instanceof LivingEntity attacker && direct == event.getDamageSource().getEntity()
                && SkillService.hasPerk(player, PerkList.DEFENSE_SHIELD_BASH)) {
            PerkSupport.later(() -> attacker.knockback(SHIELD_BASH_STRENGTH,
                    player.getX() - attacker.getX(), player.getZ() - attacker.getZ()));
        }
    }

    /** Reflect: fire an arrow back at whoever shot the blocked one. */
    static void reflect(ServerPlayer player, Entity shooter, ItemStack ammo) {
        if (player.isRemoved() || !(shooter instanceof LivingEntity target) || !target.isAlive()
                || target == player || target.distanceTo(player) > REFLECT_RANGE) {
            return;
        }
        Arrow arrow = new Arrow(player.level(), player, ammo.isEmpty() ? new ItemStack(Items.ARROW) : ammo, null);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        ArcheryPerks.markExtra(arrow);
        Vec3 aim = target.getEyePosition().subtract(arrow.position());
        double flat = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
        arrow.shoot(aim.x, aim.y + flat * 0.2, aim.z, REFLECT_SPEED, 1.0f);
        player.level().addFreshEntity(arrow);
    }

    // ---- After damage ----

    /** Second Wind: dropping low gives a burst of regeneration, once a minute. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive()
                && player.getHealth() < player.getMaxHealth() * SECOND_WIND_BELOW
                && SkillService.hasPerk(player, PerkList.DEFENSE_SECOND_WIND) && ready(player, SECOND_WIND_READY)) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, SECOND_WIND_TICKS, 1));
            cooldown(player, SECOND_WIND_READY, SECOND_WIND_COOLDOWN);
        }
    }

    /** Armor Care: armor loses half as much durability. Odd amounts round up or down at random. */
    @SubscribeEvent
    static void onArmorHurt(ArmorHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !SkillService.hasPerk(player, PerkList.DEFENSE_ARMOR_CARE)) {
            return;
        }
        event.getArmorMap().forEach((slot, entry) -> {
            int wear = (int) entry.newDamage;
            entry.newDamage = wear / 2 + (wear % 2 == 1 && player.getRandom().nextBoolean() ? 1 : 0);
        });
    }

    /** Last Stand: once every 5 minutes, a killing blow leaves you at 1 heart. Runs before death is handled. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || unstoppable(event.getSource())
                || !SkillService.hasPerk(player, PerkList.DEFENSE_LAST_STAND) || !ready(player, LAST_STAND_READY)) {
            return;
        }
        event.setCanceled(true);
        player.setHealth(LAST_STAND_HEALTH);
        cooldown(player, LAST_STAND_READY, LAST_STAND_COOLDOWN);
        player.level().playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6f, 1.4f);
        player.displayClientMessage(Component.translatable("bobquest.last_stand").withStyle(ChatFormatting.GOLD), true);
    }
}
