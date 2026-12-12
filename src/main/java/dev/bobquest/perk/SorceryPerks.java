package dev.bobquest.perk;

import dev.bobquest.Bobquest;
import dev.bobquest.magic.Spells;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Effects of the Sorcery perk tree. Summoned creatures' hits are left out: those are Mending's. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class SorceryPerks {
    static final float KINDLED = 1.05f;
    static final float OPENING_SALVO = 1.25f;
    static final double WILD_SURGE_CHANCE = 0.10;
    static final float WILD_SURGE = 1.5f;
    static final float BURST_DAMAGE = 4.0f;
    static final double BURST_RANGE = 3.0;
    static final double DEEP_RESERVES = 30.0;
    static final float MANA_SIPHON = 15.0f;
    static final double SWIFT_WORDS = 0.15;
    static final double STEADY_FLOW = 0.15;

    static final ResourceLocation DEEP_RESERVES_ID = Bobquest.id("deep_reserves");
    static final ResourceLocation SWIFT_WORDS_ID = Bobquest.id("swift_words");
    static final ResourceLocation STEADY_FLOW_ID = Bobquest.id("steady_flow");

    /** True while a burst deals its damage, which no perk changes and which starts no more bursts. */
    private static boolean bursting;

    private SorceryPerks() {
    }

    // ---- Casting ----

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PerkSupport.keepModifier(player, AttributeRegistry.MAX_MANA, DEEP_RESERVES_ID, DEEP_RESERVES,
                    AttributeModifier.Operation.ADD_VALUE, SkillService.hasPerk(player, PerkList.SORCERY_DEEP_RESERVES));
            PerkSupport.keepModifier(player, AttributeRegistry.CAST_TIME_REDUCTION, SWIFT_WORDS_ID, SWIFT_WORDS,
                    AttributeModifier.Operation.ADD_VALUE, SkillService.hasPerk(player, PerkList.SORCERY_SWIFT_WORDS));
            PerkSupport.keepModifier(player, AttributeRegistry.COOLDOWN_REDUCTION, STEADY_FLOW_ID, STEADY_FLOW,
                    AttributeModifier.Operation.ADD_VALUE, SkillService.hasPerk(player, PerkList.SORCERY_STEADY_FLOW));
        }
    }

    /** Grand Sorcerer: one level higher. The mana cost was settled before this event. */
    @SubscribeEvent
    static void onCast(SpellOnCastEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && SkillService.hasPerk(player, PerkList.SORCERY_GRAND_SORCERER)) {
            event.setSpellLevel(event.getSpellLevel() + 1);
        }
    }

    // ---- Damage ----

    /** Not Iron's own damage event, which a few spells (Earthquake) skip. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        ServerPlayer caster = Spells.caster(event.getSource());
        if (caster != null && !bursting && caster != event.getEntity()) {
            event.setAmount(event.getAmount() * multiplier(caster, event.getEntity()));
        }
    }

    static float multiplier(ServerPlayer caster, LivingEntity target) {
        float multiplier = 1.0f;
        if (SkillService.hasPerk(caster, PerkList.SORCERY_KINDLED)) {
            multiplier *= KINDLED;
        }
        if (SkillService.hasPerk(caster, PerkList.SORCERY_OPENING_SALVO) && target.getHealth() >= target.getMaxHealth()) {
            multiplier *= OPENING_SALVO;
        }
        if (SkillService.hasPerk(caster, PerkList.SORCERY_WILD_SURGE) && PerkSupport.roll(caster.getRandom(), WILD_SURGE_CHANCE)) {
            multiplier *= WILD_SURGE;
        }
        return multiplier;
    }

    // ---- Kills ----

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        ServerPlayer caster = Spells.caster(event.getSource());
        if (caster == null || !SkillEvents.givesCombatXp(dead)) {
            return;
        }
        if (SkillService.hasPerk(caster, PerkList.SORCERY_MANA_SIPHON)) {
            MagicData magic = MagicData.getPlayerMagicData(caster);
            magic.addMana(MANA_SIPHON);
            PacketDistributor.sendToPlayer(caster, new SyncManaPacket(magic));
        }
        if (!bursting && SkillService.hasPerk(caster, PerkList.SORCERY_VOLATILE)) {
            // Wait until the spell is done with everyone it hits, or the burst would get in its way.
            PerkSupport.later(() -> burst(caster, dead, event.getSource()));
        }
    }

    /** Volatile: hurts enemies near the dead mob, as part of the spell that killed it. */
    private static void burst(ServerPlayer caster, LivingEntity dead, DamageSource spell) {
        if (caster.isRemoved() || !(dead.level() instanceof ServerLevel level)) {
            return;
        }
        level.sendParticles(ParticleTypes.EXPLOSION, dead.getX(), dead.getY(0.5), dead.getZ(), 1, 0, 0, 0, 0);
        level.playSound(null, dead.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0f, 0.8f);
        bursting = true;
        try {
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(BURST_RANGE),
                    e -> e != dead && e instanceof Enemy && e.isAlive() && !Spells.isPlayersSummon(e)
                            && e.distanceToSqr(dead) <= BURST_RANGE * BURST_RANGE)) {
                // Mobs the same spell just hit are briefly immune; the burst neither heeds nor lengthens that.
                int immune = other.invulnerableTime;
                other.invulnerableTime = 0;
                other.hurt(spell, BURST_DAMAGE);
                other.invulnerableTime = immune;
            }
        } finally {
            bursting = false;
        }
    }
}
