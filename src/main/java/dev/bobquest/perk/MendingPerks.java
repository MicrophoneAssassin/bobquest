package dev.bobquest.perk;

import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.magic.Spells;
import dev.bobquest.party.PartyService;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import io.redspace.ironsspellbooks.api.events.SetSummonOwnerEvent;
import io.redspace.ironsspellbooks.api.events.SpellHealEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Effects of the Mending perk tree: healing spells, protective spells and summoned creatures. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class MendingPerks {
    static final float GENTLE_HANDS = 1.10f;
    static final float TRIAGE = 1.30f;
    static final float TRIAGE_BELOW = 0.5f;
    static final int LASTING_CARE_TICKS = 5 * 20;
    static final int OVERFLOW_TICKS = 30 * 20;
    static final int STRONG_BARRIERS = 2;
    static final double LOYAL_HEALTH = 0.25;
    static final double LOYAL_DAMAGE = 0.25;
    static final float LIFE_BOND = 0.15f;
    static final double SHARED_RELIEF_RANGE = 8.0;
    static final float SHARED_RELIEF = 0.5f;
    static final double LIFEKEEPER_RANGE = 16.0;
    static final float LIFEKEEPER_HEALTH = 6.0f;
    static final int LIFEKEEPER_COOLDOWN = 5 * 60 * 20;

    static final ResourceLocation LOYAL_HEALTH_ID = Bobquest.id("loyal_companions_health");
    static final ResourceLocation LOYAL_DAMAGE_ID = Bobquest.id("loyal_companions_damage");
    /** On the healer: the game time when Lifekeeper is ready again. */
    static final String LIFEKEEPER_READY = Bobquest.MODID + ":lifekeeper_ready";

    private MendingPerks() {
    }

    // ---- Healing ----

    /**
     * Fires just before a spell heals, and can't change by how much. So what the perks add is healed here, and the
     * spell does the rest itself.
     */
    @SubscribeEvent
    static void onHeal(SpellHealEvent event) {
        LivingEntity target = event.getTargetEntity();
        if (!(event.getEntity() instanceof ServerPlayer healer) || event.getHealAmount() <= 0 || !target.isAlive()) {
            return;
        }
        float total = event.getHealAmount() * healMultiplier(healer, target);
        mend(healer, target, total, total - event.getHealAmount());
        if (target == healer && SkillService.hasPerk(healer, PerkList.MENDING_SHARED_RELIEF)) {
            for (ServerPlayer member : PartyService.near(healer, SHARED_RELIEF_RANGE)) {
                mend(healer, member, total * SHARED_RELIEF, total * SHARED_RELIEF);
                member.serverLevel().sendParticles(ParticleTypes.HEART, member.getX(), member.getY(1.0), member.getZ(), 3, 0.3, 0.2, 0.3, 0);
            }
        }
    }

    static float healMultiplier(ServerPlayer healer, LivingEntity target) {
        float multiplier = 1.0f;
        if (SkillService.hasPerk(healer, PerkList.MENDING_GENTLE_HANDS)) {
            multiplier *= GENTLE_HANDS;
        }
        if (SkillService.hasPerk(healer, PerkList.MENDING_TRIAGE) && target.getHealth() < target.getMaxHealth() * TRIAGE_BELOW) {
            multiplier *= TRIAGE;
        }
        return multiplier;
    }

    /** Someone is healed for {@code total}, of which {@code now} is up to us. Gives the XP for all of it. */
    private static void mend(ServerPlayer healer, LivingEntity target, float total, float now) {
        float missing = target.getMaxHealth() - target.getHealth();
        if (now > 0) {
            target.heal(now);
        }
        if (target instanceof ServerPlayer) {
            SkillEvents.healed(healer, Math.min(total, missing));
        }
        // Healing circles heal twice a second. Renewing Regeneration that often would make it heal each time.
        if (SkillService.hasPerk(healer, PerkList.MENDING_LASTING_CARE) && !target.hasEffect(MobEffects.REGENERATION)) {
            target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, LASTING_CARE_TICKS));
        }
        if (total > missing && SkillService.hasPerk(healer, PerkList.MENDING_OVERFLOW)) {
            target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, OVERFLOW_TICKS));
        }
    }

    // ---- Protective spells ----

    /** Strong Barriers: two levels higher. The mana cost was settled before this event. */
    @SubscribeEvent
    static void onCast(SpellOnCastEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && barriers().contains(event.getSpellId())
                && SkillService.hasPerk(player, PerkList.MENDING_STRONG_BARRIERS)) {
            event.setSpellLevel(event.getSpellLevel() + STRONG_BARRIERS);
        }
    }

    private static Set<String> barriers() {
        return Set.of(SpellRegistry.SHIELD_SPELL.get().getSpellId(), SpellRegistry.FORTIFY_SPELL.get().getSpellId(),
                SpellRegistry.OAKSKIN_SPELL.get().getSpellId());
    }

    // ---- Summoned creatures ----

    /** Loyal Companions, damage: an attribute of the summoner that scales what their creatures deal. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PerkSupport.keepModifier(player, AttributeRegistry.SUMMON_DAMAGE, LOYAL_DAMAGE_ID, LOYAL_DAMAGE,
                    AttributeModifier.Operation.ADD_VALUE, SkillService.hasPerk(player, PerkList.MENDING_LOYAL_COMPANIONS));
        }
    }

    /** Loyal Companions, health: saved on the creature, since Iron's puts creatures away while their summoner is offline. */
    @SubscribeEvent
    static void onSummon(SetSummonOwnerEvent event) {
        if (!(event.getOwner() instanceof ServerPlayer player) || !(event.getSummon() instanceof LivingEntity summon)
                || !SkillService.hasPerk(player, PerkList.MENDING_LOYAL_COMPANIONS)) {
            return;
        }
        AttributeInstance health = summon.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && !health.hasModifier(LOYAL_HEALTH_ID)) {
            float before = summon.getMaxHealth();
            health.addPermanentModifier(new AttributeModifier(LOYAL_HEALTH_ID, LOYAL_HEALTH, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            summon.setHealth(summon.getHealth() + summon.getMaxHealth() - before);
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0 && !(event.getEntity() instanceof ArmorStand)
                && Spells.summonerBehind(event.getSource()) instanceof ServerPlayer player && player.isAlive()
                && SkillService.hasPerk(player, PerkList.MENDING_LIFE_BOND)) {
            player.heal(Math.min(event.getNewDamage(), event.getEntity().getMaxHealth()) * LIFE_BOND);
        }
    }

    // ---- Lifekeeper ----

    /** Once every 5 minutes, saves a party member near the healer. After Last Stand, which is the member's own. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer dying) || DefensePerks.unstoppable(event.getSource())) {
            return;
        }
        for (ServerPlayer healer : PartyService.near(dying, LIFEKEEPER_RANGE)) {
            if (SkillService.hasPerk(healer, PerkList.MENDING_LIFEKEEPER) && DefensePerks.ready(healer, LIFEKEEPER_READY)) {
                event.setCanceled(true);
                dying.setHealth(LIFEKEEPER_HEALTH);
                DefensePerks.cooldown(healer, LIFEKEEPER_READY, LIFEKEEPER_COOLDOWN);
                dying.level().playSound(null, dying.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6f, 1.4f);
                dying.displayClientMessage(Component.translatable("bobquest.lifekeeper.saved", healer.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
                healer.displayClientMessage(Component.translatable("bobquest.lifekeeper.saver", dying.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
                return;
            }
        }
    }
}
