package dev.bobquest.magic;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.SkillEvents;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.effect.OakskinEffect;
import io.redspace.ironsspellbooks.entity.spells.shield.ShieldEntity;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Who cast the protection that stops a blow, for Mending XP: Fortify, Oakskin and the shield wall. Iron's doesn't keep
 * track. Fortify and Oakskin are only followed on players, and forgotten when the server restarts.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Shields {
    private static final String WALL_CASTER = Bobquest.MODID + ":caster";

    /** Player to whoever cast the effect they have. */
    private static final Map<UUID, UUID> FORTIFY = new HashMap<>();
    private static final Map<UUID, UUID> OAKSKIN = new HashMap<>();

    /** The latest cast this tick. A spell adds its effects right after the event for it. */
    private static ServerPlayer caster;
    private static String spell;

    private Shields() {
    }

    // ---- Fortify and Oakskin ----

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onCast(SpellOnCastEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            caster = player;
            spell = event.getSpellId();
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        caster = null;
        spell = null;
    }

    @SubscribeEvent
    static void onEffectAdded(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getEffectInstance().is(MobEffectRegistry.FORTIFY)) {
            remember(FORTIFY, player, SpellRegistry.FORTIFY_SPELL.get().getSpellId());
        } else if (event.getEffectInstance().is(MobEffectRegistry.OAKSKIN)) {
            remember(OAKSKIN, player, SpellRegistry.OAKSKIN_SPELL.get().getSpellId());
        }
    }

    /** An effect that no spell gave, such as an elixir's, is nobody's. */
    private static void remember(Map<UUID, UUID> casters, ServerPlayer target, String spellId) {
        if (caster != null && spellId.equals(spell)) {
            casters.put(target.getUUID(), caster.getUUID());
        } else {
            casters.remove(target.getUUID());
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer target)) {
            return;
        }
        if (target.hasEffect(MobEffectRegistry.FORTIFY)) {
            credit(target, FORTIFY, event, event.getReduction(DamageContainer.Reduction.ABSORPTION));
        }
        MobEffectInstance oakskin = target.getEffect(MobEffectRegistry.OAKSKIN);
        if (oakskin != null) {
            credit(target, OAKSKIN, event, (event.getOriginalDamage() - event.getBlockedDamage())
                    * OakskinEffect.getReductionAmount(oakskin.getAmplifier(), target));
        }
    }

    private static void credit(ServerPlayer target, Map<UUID, UUID> casters, LivingDamageEvent.Post event, float stopped) {
        UUID id = casters.get(target.getUUID());
        ServerPlayer by = id == null ? null : target.server.getPlayerList().getPlayer(id);
        if (by != null) {
            SkillEvents.shielded(by, event.getSource(), Math.min(stopped, target.getMaxHealth()));
        }
    }

    // ---- The shield wall ----

    public static void setWallCaster(Entity wall, LivingEntity caster) {
        if (caster instanceof ServerPlayer player) {
            wall.getPersistentData().putUUID(WALL_CASTER, player.getUUID());
        }
    }

    /** Called before the wall takes the damage. It stops no more than it has health left. */
    public static void onWallHit(ShieldEntity wall, DamageSource source, float amount) {
        CompoundTag data = wall.getPersistentData();
        if (wall.level() instanceof ServerLevel level && data.hasUUID(WALL_CASTER) && !wall.isInvulnerableTo(source)) {
            ServerPlayer by = level.getServer().getPlayerList().getPlayer(data.getUUID(WALL_CASTER));
            if (by != null) {
                SkillEvents.shielded(by, source, Math.min(amount, wall.getHealth()));
            }
        }
    }
}
