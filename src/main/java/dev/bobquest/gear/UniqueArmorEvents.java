package dev.bobquest.gear;

import dev.bobquest.Bobquest;
import dev.bobquest.perk.PerkSupport;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What each {@link Unique} that is worn does. Gossamer is in {@code PlayerMixin} and {@link UniqueArmorItem}. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class UniqueArmorEvents {
    /** How far undead notice Lychgate's wearer, of the usual distance. */
    static final double UNNOTICED = 0.25;
    static final double PULL_RANGE = 6.0;
    /** Blocks a tick. */
    static final double PULL_SPEED = 0.4;
    /** Absorption is counted in half hearts. */
    static final float WARD_PER_KILL = 2.0f;
    static final float MAX_WARD = 8.0f;
    static final int MISS_COOLDOWN = 10 * 20;
    static final double LANDING_RANGE = 4.0;
    static final float LANDING_MAX_DAMAGE = 20.0f;

    /** Game time when Near Miss is ready again. Saved with the player. */
    private static final String MISS_READY = Bobquest.MODID + ":near_miss_ready";

    private UniqueArmorEvents() {
    }

    // ---- Lychgate ----

    /** Only for noticing: undead that were hurt by the wearer, or are already after them, don't ask this. */
    @SubscribeEvent
    static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (event.getLookingEntity() != null && event.getLookingEntity().getType().is(EntityTypeTags.UNDEAD)
                && Unique.LYCHGATE.isWornBy(event.getEntity())) {
            event.modifyVisibility(UNNOTICED);
        }
    }

    // ---- Magpie ----

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Unique.MAGPIE.isWornBy(player)
                || player.isShiftKeyDown() || player.isSpectator() || !player.isAlive()) {
            return;
        }
        Vec3 middle = player.position().add(0, player.getBbHeight() / 2, 0);
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(PULL_RANGE),
                item -> item.distanceToSqr(middle) <= PULL_RANGE * PULL_RANGE && canPull(player, item))) {
            item.setDeltaMovement(middle.subtract(item.position()).normalize().scale(PULL_SPEED));
            item.hasImpulse = true;
        }
    }

    /** Items just thrown, kept for someone else, held still by another mod, or that don't fit are left where they are. */
    private static boolean canPull(ServerPlayer player, ItemEntity item) {
        return item.isAlive() && !item.hasPickUpDelay() && (item.getTarget() == null || item.getTarget().equals(player.getUUID()))
                && !item.getPersistentData().getBoolean("PreventRemoteMovement")
                && (player.getInventory().getFreeSlot() >= 0 || player.getInventory().getSlotWithRemainingSpace(item.getItem()) >= 0);
    }

    // ---- Ossuary ----

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer player
                && Unique.OSSUARY.isWornBy(player) && player.getAbsorptionAmount() < MAX_WARD) {
            player.setAbsorptionAmount(Math.min(MAX_WARD, player.getAbsorptionAmount() + WARD_PER_KILL));
            player.level().playSound(null, player.blockPosition(), SoundEvents.BONE_BLOCK_PLACE, SoundSource.PLAYERS, 0.6f, 1.3f);
        }
    }

    // ---- Near Miss ----

    /** Last, so that a hit something else stops doesn't use it up. Neither does one a shield stops, or one too soon after the last to hurt. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onHit(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(event.getEntity() instanceof ServerPlayer player) || !Unique.NEAR_MISS.isWornBy(player) || event.getAmount() <= 0
                || !(source.getEntity() instanceof Mob) || !source.isDirect() && !(source.getDirectEntity() instanceof Projectile)
                || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || player.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN) || player.isDamageSourceBlocked(source)) {
            return;
        }
        long now = player.level().getGameTime();
        if (player.getPersistentData().getLong(MISS_READY) <= now) {
            player.getPersistentData().putLong(MISS_READY, now + MISS_COOLDOWN);
            event.setCanceled(true);
            player.serverLevel().sendParticles(ParticleTypes.POOF, player.getX(), player.getY(0.4), player.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
            player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 1.0f, 1.4f);
        }
    }

    // ---- Long Way Down ----

    @SubscribeEvent
    static void onFall(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypeTags.IS_FALL) && event.getAmount() > 0
                && event.getEntity() instanceof ServerPlayer player && Unique.LONG_WAY_DOWN.isWornBy(player)) {
            float damage = Math.min(event.getAmount(), LANDING_MAX_DAMAGE);
            event.setCanceled(true);
            PerkSupport.later(() -> land(player, damage));
        }
    }

    private static void land(Player player, float damage) {
        ServerLevel level = (ServerLevel) player.level();
        level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY(), player.getZ(), 3, 1.0, 0.1, 1.0, 0);
        level.playSound(null, player.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.8f, 0.9f);
        for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(LANDING_RANGE),
                e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(player) <= LANDING_RANGE * LANDING_RANGE)) {
            enemy.hurt(level.damageSources().indirectMagic(player, player), damage);
        }
    }
}
