package dev.bobquest.perk;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.skill.SkillService;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Effects of the Blades and Axes perk trees.
 *
 * <p>A player's attack fires several events in order: attack, critical hit, sweep, then the main
 * target's damage events, then each sweep victim's. The current attack is remembered so later
 * events know which hit is the main one and whether it was a critical.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class CombatPerks {
    // Blades
    static final float KEEN_EDGE = 1.05f;
    static final float PRECISE_STRIKES = 1.25f;
    static final double WIDE_SWEEP_EXTRA = 1.0;
    static final int BLEED_HITS = 3;
    static final int BLEED_INTERVAL = 20;
    static final float BLEED_DAMAGE = 1.0f;
    static final double QUICK_DRAW = 0.10;
    static final float EXECUTE_BELOW = 0.25f;
    static final float EXECUTIONER = 1.5f;
    static final float MOMENTUM_PER_STACK = 0.10f;
    static final int MOMENTUM_MAX = 3;
    static final int MOMENTUM_TICKS = 100;
    static final float BLADE_MASTER_ARMOR = 0.75f;
    // Axes
    static final float HEAVY_BLOWS = 1.05f;
    static final int SHIELD_BREAKER_TICKS = 100 + 40;
    static final float CLEAVE = 0.30f;
    static final double CLEAVE_RANGE = 3.0;
    static final double ARMOR_CRUSH = -2.0;
    static final int ARMOR_CRUSH_TICKS = 100;
    static final float BRUTE_FORCE = 1.5f;
    static final float BERSERK = 1.2f;
    static final float BLOODLUST_HEAL = 4.0f;
    static final double HEADSMAN_CHANCE = 0.10;

    static final ResourceLocation QUICK_DRAW_ID = Bobquest.id("quick_draw");
    static final ResourceLocation ARMOR_CRUSH_ID = Bobquest.id("armor_crusher");
    static final ResourceKey<DamageType> BLEED_DAMAGE_TYPE = ResourceKey.create(Registries.DAMAGE_TYPE, Bobquest.id("bleed"));

    /** The attack in progress this tick. */
    private static Attack current;
    /** True while a perk deals its own extra damage (cleave, wide sweep), so that damage isn't modified again. */
    private static boolean extraHit;

    private static final Map<LivingEntity, Bleed> BLEEDING = new HashMap<>();
    private static final Map<LivingEntity, Long> CRUSHED = new HashMap<>();
    private static final Map<UUID, Momentum> MOMENTUM = new HashMap<>();

    private static final class Attack {
        final ServerPlayer player;
        final Entity target;
        boolean crit;
        float mainDamage;

        Attack(ServerPlayer player, Entity target) {
            this.player = player;
            this.target = target;
        }
    }

    private record Bleed(ServerPlayer attacker, int hitsLeft, long nextTick) {
    }

    private record Momentum(int stacks, long expires) {
    }

    private CombatPerks() {
    }

    static boolean sword(Player player) {
        return player.getMainHandItem().is(ItemTags.SWORDS);
    }

    static boolean axe(Player player) {
        return player.getMainHandItem().is(ItemTags.AXES);
    }

    /** The player who hit with a melee attack, or null. */
    static ServerPlayer meleePlayer(DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer player && source.getDirectEntity() == player
                && source.is(DamageTypes.PLAYER_ATTACK)) {
            return player;
        }
        return null;
    }

    private static Attack attackOn(ServerPlayer player, Entity target) {
        if (current == null || current.player != player || current.target != target) {
            current = new Attack(player, target);
        }
        return current;
    }

    /** True if this is the attack's main hit, not a sweep. Damage with no attack event counts as main. */
    private static boolean isMainHit(ServerPlayer player, Entity target) {
        return current == null || current.player != player || current.target == target;
    }

    private static boolean wasCrit(ServerPlayer player, Entity target) {
        return current != null && current.player == player && current.target == target && current.crit;
    }

    private static long now(Entity entity) {
        return entity.level().getGameTime();
    }

    // ---- Attack start, criticals and sweeps ----

    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            current = new Attack(player, event.getTarget());
        }
    }

    @SubscribeEvent
    static void onCrit(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        attackOn(player, event.getTarget()).crit = event.isCriticalHit();
        if (event.isCriticalHit() && sword(player) && SkillService.hasPerk(player, PerkList.BLADES_PRECISE_STRIKES)) {
            event.setDamageMultiplier(event.getDamageMultiplier() * PRECISE_STRIKES);
        }
    }

    /** Wide Sweep: after the normal sweep, also hit enemies one block farther out. */
    @SubscribeEvent
    static void onSweep(SweepAttackEvent event) {
        if (!event.isSweeping() || !(event.getEntity() instanceof ServerPlayer player)
                || !SkillService.hasPerk(player, PerkList.BLADES_WIDE_SWEEP)) {
            return;
        }
        Entity target = event.getTarget();
        Attack attack = attackOn(player, target);
        float strength = player.getAttackStrengthScale(0.5f);
        float sweepDamage = (1.0f + (float) (player.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO)
                * player.getAttributeValue(Attributes.ATTACK_DAMAGE))) * strength;
        // The main hit hasn't landed yet, so wait until the attack is over.
        PerkSupport.later(() -> wideSweep(player, target, attack, sweepDamage));
    }

    private static void wideSweep(ServerPlayer player, Entity target, Attack attack, float sweepDamage) {
        if (player.isRemoved() || target.isRemoved()) {
            return;
        }
        boolean whirlwind = SkillService.hasPerk(player, PerkList.BLADES_WHIRLWIND) && attack.mainDamage > 0;
        float damage = whirlwind ? attack.mainDamage : sweepDamage;
        AABB vanilla = player.getMainHandItem().getSweepHitBox(player, target);
        AABB wide = vanilla.inflate(WIDE_SWEEP_EXTRA, 0, WIDE_SWEEP_EXTRA);
        double reach = player.entityInteractionRange() + WIDE_SWEEP_EXTRA;
        for (LivingEntity victim : player.level().getEntitiesOfClass(LivingEntity.class, wide)) {
            if (victim == player || victim == target || vanilla.intersects(victim.getBoundingBox())
                    || player.isAlliedTo(victim) || victim instanceof ArmorStand stand && stand.isMarker()
                    || player.distanceToSqr(victim) >= reach * reach) {
                continue;
            }
            victim.knockback(0.4f, Mth.sin(player.getYRot() * Mth.DEG_TO_RAD), -Mth.cos(player.getYRot() * Mth.DEG_TO_RAD));
            dealExtra(victim, player.damageSources().playerAttack(player), damage);
        }
    }

    private static void dealExtra(LivingEntity victim, DamageSource source, float amount) {
        extraHit = true;
        try {
            victim.hurt(source, amount);
        } finally {
            extraHit = false;
        }
    }

    // ---- Damage before armor ----

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        ServerPlayer player = meleePlayer(event.getSource());
        if (player == null || extraHit) {
            return;
        }
        LivingEntity target = event.getEntity();
        boolean main = isMainHit(player, target);
        if (sword(player)) {
            if (main) {
                event.setAmount(event.getAmount() * bladesMultiplier(player, target));
                recordMain(player, event.getAmount());
            } else if (current != null && SkillService.hasPerk(player, PerkList.BLADES_WHIRLWIND) && current.mainDamage > 0) {
                event.setAmount(current.mainDamage);
            }
            if (SkillService.hasPerk(player, PerkList.BLADES_BLADE_MASTER)) {
                event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * BLADE_MASTER_ARMOR);
            }
        } else if (axe(player) && main) {
            event.setAmount(event.getAmount() * axesMultiplier(player));
            recordMain(player, event.getAmount());
            if (wasCrit(player, target) && SkillService.hasPerk(player, PerkList.AXES_SUNDER)) {
                event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0.0f);
            }
        }
    }

    private static void recordMain(ServerPlayer player, float amount) {
        if (current != null && current.player == player) {
            current.mainDamage = amount;
        }
    }

    static float bladesMultiplier(ServerPlayer player, LivingEntity target) {
        float multiplier = 1.0f;
        if (SkillService.hasPerk(player, PerkList.BLADES_KEEN_EDGE)) {
            multiplier *= KEEN_EDGE;
        }
        if (SkillService.hasPerk(player, PerkList.BLADES_EXECUTIONER) && target.getHealth() < target.getMaxHealth() * EXECUTE_BELOW) {
            multiplier *= EXECUTIONER;
        }
        if (SkillService.hasPerk(player, PerkList.BLADES_MOMENTUM)) {
            multiplier *= 1.0f + MOMENTUM_PER_STACK * momentumStacks(player);
        }
        return multiplier;
    }

    static float axesMultiplier(ServerPlayer player) {
        float multiplier = 1.0f;
        if (SkillService.hasPerk(player, PerkList.AXES_HEAVY_BLOWS)) {
            multiplier *= HEAVY_BLOWS;
        }
        if (SkillService.hasPerk(player, PerkList.AXES_BERSERK) && player.getHealth() < player.getMaxHealth() / 2) {
            multiplier *= BERSERK;
        }
        return multiplier;
    }

    // ---- After a hit lands ----

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        ServerPlayer player = meleePlayer(event.getSource());
        LivingEntity target = event.getEntity();
        if (player == null || extraHit || event.getNewDamage() <= 0 || !isMainHit(player, target)) {
            return;
        }
        if (sword(player)) {
            if (wasCrit(player, target) && SkillService.hasPerk(player, PerkList.BLADES_BLEED) && target.isAlive()) {
                BLEEDING.put(target, new Bleed(player, BLEED_HITS, now(target) + BLEED_INTERVAL));
            }
        } else if (axe(player)) {
            if (SkillService.hasPerk(player, PerkList.AXES_ARMOR_CRUSHER) && target.isAlive()) {
                crushArmor(target);
            }
            if (SkillService.hasPerk(player, PerkList.AXES_CLEAVE)) {
                cleave(player, target, current != null && current.mainDamage > 0 ? current.mainDamage : event.getNewDamage());
            }
        }
    }

    static void crushArmor(LivingEntity target) {
        AttributeInstance armor = target.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.addOrUpdateTransientModifier(new AttributeModifier(ARMOR_CRUSH_ID, ARMOR_CRUSH, AttributeModifier.Operation.ADD_VALUE));
            CRUSHED.put(target, now(target) + ARMOR_CRUSH_TICKS);
        }
    }

    /** Cleave: the nearest other enemy within reach takes part of the hit. */
    static void cleave(ServerPlayer player, LivingEntity target, float mainDamage) {
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity other : target.level().getEntitiesOfClass(LivingEntity.class,
                target.getBoundingBox().inflate(CLEAVE_RANGE), e -> e instanceof Enemy && e.isAlive())) {
            if (other == target || other == player || player.isAlliedTo(other)) {
                continue;
            }
            double dist = other.distanceToSqr(target);
            if (dist < best) {
                best = dist;
                nearest = other;
            }
        }
        if (nearest != null) {
            dealExtra(nearest, player.damageSources().playerAttack(player), mainDamage * CLEAVE);
        }
    }

    // ---- Knockback and shields ----

    @SubscribeEvent
    static void onKnockback(LivingKnockBackEvent event) {
        if (current != null && current.target == event.getEntity() && axe(current.player)
                && SkillService.hasPerk(current.player, PerkList.AXES_BRUTE_FORCE)) {
            event.setStrength(event.getStrength() * BRUTE_FORCE);
        }
    }

    /** Shield Breaker: a shield an axe knocks down stays down 2 seconds longer. */
    @SubscribeEvent
    static void onShieldBlock(LivingShieldBlockEvent event) {
        ServerPlayer attacker = meleePlayer(event.getDamageSource());
        if (event.getBlocked() && attacker != null && event.getEntity() instanceof Player defender
                && axe(attacker) && SkillService.hasPerk(attacker, PerkList.AXES_SHIELD_BREAKER)) {
            Item shield = defender.getUseItem().getItem();
            PerkSupport.later(() -> defender.getCooldowns().addCooldown(shield, SHIELD_BREAKER_TICKS));
        }
    }

    // ---- Kills ----

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        ServerPlayer player = meleePlayer(event.getSource());
        if (player == null) {
            return;
        }
        if (sword(player) && SkillService.hasPerk(player, PerkList.BLADES_MOMENTUM)) {
            int stacks = Math.min(MOMENTUM_MAX, momentumStacks(player) + 1);
            MOMENTUM.put(player.getUUID(), new Momentum(stacks, now(player) + MOMENTUM_TICKS));
        } else if (axe(player) && SkillService.hasPerk(player, PerkList.AXES_BLOODLUST)) {
            player.heal(BLOODLUST_HEAL);
        }
    }

    static int momentumStacks(ServerPlayer player) {
        Momentum momentum = MOMENTUM.get(player.getUUID());
        return momentum == null || momentum.expires() < now(player) ? 0 : momentum.stacks();
    }

    private static final TagKey<EntityType<?>> DROPS_ZOMBIE_HEAD = TagKey.create(Registries.ENTITY_TYPE, Bobquest.id("drops_zombie_head"));
    private static final TagKey<EntityType<?>> DROPS_SKELETON_SKULL = TagKey.create(Registries.ENTITY_TYPE, Bobquest.id("drops_skeleton_skull"));

    /** Headsman: axe kills sometimes drop the mob's head. */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        ServerPlayer player = meleePlayer(event.getSource());
        if (player == null || !axe(player) || !SkillService.hasPerk(player, PerkList.AXES_HEADSMAN)) {
            return;
        }
        LivingEntity victim = event.getEntity();
        Item head = headOf(victim);
        if (head != null && PerkSupport.roll(victim.getRandom(), HEADSMAN_CHANCE)) {
            event.getDrops().add(PerkSupport.dropAt((ServerLevel) victim.level(), victim.blockPosition(), new ItemStack(head)));
        }
    }

    /** Mobs from other mods count too: zombies and skeletons through the tags, creepers by class. */
    static Item headOf(LivingEntity victim) {
        EntityType<?> type = victim.getType();
        if (type.is(DROPS_ZOMBIE_HEAD)) {
            return Items.ZOMBIE_HEAD;
        }
        if (type.is(DROPS_SKELETON_SKULL)) {
            return Items.SKELETON_SKULL;
        }
        if (type == EntityType.WITHER_SKELETON) {
            return Items.WITHER_SKELETON_SKULL;
        }
        if (victim instanceof Creeper) {
            return Items.CREEPER_HEAD;
        }
        if (type == EntityType.PIGLIN) {
            return Items.PIGLIN_HEAD;
        }
        return null;
    }

    // ---- Ticking: quick draw, bleeding, crushed armor ----

    /** Quick Draw: swords swing 10% faster while held. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        PerkSupport.keepModifier(player, Attributes.ATTACK_SPEED, QUICK_DRAW_ID, QUICK_DRAW,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,
                sword(player) && SkillService.hasPerk(player, PerkList.BLADES_QUICK_DRAW));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        current = null;
        tickBleeding(event.getServer());
        tickCrushed();
    }

    private static void tickBleeding(MinecraftServer server) {
        Iterator<Map.Entry<LivingEntity, Bleed>> it = BLEEDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Bleed> entry = it.next();
            LivingEntity target = entry.getKey();
            Bleed bleed = entry.getValue();
            if (!target.isAlive() || target.isRemoved()) {
                it.remove();
                continue;
            }
            if (now(target) < bleed.nextTick()) {
                continue;
            }
            // Bleed damage skips the brief immunity after a hit, so no tick is lost to it.
            DamageSource source = new DamageSource(target.level().registryAccess()
                    .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BLEED_DAMAGE_TYPE), null, bleed.attacker());
            target.hurt(source, BLEED_DAMAGE);
            if (target.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY(0.6), target.getZ(),
                        3, 0.2, 0.2, 0.2, 0.0);
            }
            if (bleed.hitsLeft() <= 1) {
                it.remove();
            } else {
                entry.setValue(new Bleed(bleed.attacker(), bleed.hitsLeft() - 1, bleed.nextTick() + BLEED_INTERVAL));
            }
        }
    }

    private static void tickCrushed() {
        Iterator<Map.Entry<LivingEntity, Long>> it = CRUSHED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Long> entry = it.next();
            LivingEntity target = entry.getKey();
            if (target.isRemoved() || now(target) >= entry.getValue()) {
                AttributeInstance armor = target.getAttribute(Attributes.ARMOR);
                if (armor != null) {
                    armor.removeModifier(ARMOR_CRUSH_ID);
                }
                it.remove();
            }
        }
    }

    /** For tests: whether a target is bleeding. */
    public static boolean isBleeding(LivingEntity target) {
        return BLEEDING.containsKey(target);
    }

    /** For tests: forget the attack in progress. */
    public static void clearAttack() {
        current = null;
    }
}
