package dev.bobquest.gear;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.magic.Spells;
import dev.bobquest.perk.PerkSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** What each {@link Unique} weapon and tool does; armor is in {@link UniqueArmorEvents}. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class UniqueEvents {
    static final double BURST_RANGE = 4.0;
    static final float BURST_DAMAGE = 6.0f;
    static final float BACKSTAB = 2.0f;
    /** How far behind counts: 0 is level with the target's shoulders, -1 exactly behind. */
    static final double BEHIND = -0.25;
    /** Upward speed; this one lifts about four blocks. */
    static final double LIFT = 0.85;
    static final int MARK_TICKS = 160;
    static final float MARKED_DAMAGE = 1.2f;
    /** Candlejack places a torch where the light is this low or lower. */
    static final int DARK = 5;

    /** Game time until which an entity is marked by Longwatch, in its persistent data. */
    private static final String MARKED_TAG = "bobquest_marked_until";

    private UniqueEvents() {
    }

    // ---- Fighting ----

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.getEntity() != null && target.getPersistentData().getLong(MARKED_TAG) > level.getGameTime()) {
            event.setAmount(event.getAmount() * MARKED_DAMAGE);
        }
        if (weapon(source, target) == Unique.QUIET_WORD && source.isDirect() && isBehind(source.getEntity(), target)) {
            event.setAmount(event.getAmount() * BACKSTAB);
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.6), target.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        Unique unique = weapon(source, target);
        if (unique == Unique.UPHEAVAL && source.isDirect()
                && ((Player) source.getEntity()).getAttackStrengthScale(0.5f) > 0.9f) {
            // The attack's own knockback comes after this and would undo it.
            PerkSupport.later(() -> lift(target));
        } else if (unique == Unique.LONGWATCH && source.getDirectEntity() instanceof AbstractArrow && !(target instanceof Player)) {
            target.getPersistentData().putLong(MARKED_TAG, target.level().getGameTime() + MARK_TICKS);
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK_TICKS), source.getEntity());
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.getType().is(EntityTypeTags.UNDEAD) && weapon(event.getSource(), dead) == Unique.VESPER) {
            ServerPlayer player = (ServerPlayer) event.getSource().getEntity();
            PerkSupport.later(() -> burst(player, dead));
        }
    }

    /** The unique a player hit with, or null. */
    private static Unique weapon(DamageSource source, LivingEntity target) {
        ItemStack weapon = GearEvents.weapon(source, target);
        return weapon == null ? null : Unique.of(weapon);
    }

    /** True if the attacker stands behind the target, going by where its head faces. Height doesn't matter. */
    private static boolean isBehind(Entity attacker, LivingEntity target) {
        Vec3 toAttacker = attacker.position().subtract(target.position()).multiply(1, 0, 1).normalize();
        return Vec3.directionFromRotation(0, target.getYHeadRot()).dot(toAttacker) < BEHIND;
    }

    /** Throws a target straight up. Knockback resistance helps against it, and bosses don't move. */
    private static void lift(LivingEntity target) {
        double speed = LIFT * (1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (!target.isAlive() || target.getType().is(Tags.EntityTypes.BOSSES) || speed <= 0) {
            return;
        }
        Vec3 motion = target.getDeltaMovement();
        target.setDeltaMovement(motion.x, Math.max(motion.y, speed), motion.z);
        target.hasImpulse = true;
        target.hurtMarked = true;
        ((ServerLevel) target.level()).sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY(), target.getZ(), 1, 0, 0, 0, 0);
        target.level().playSound(null, target.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.6f, 1.2f);
    }

    /** Light from a slain undead hurts the other undead around it. Those that die of it burst too. */
    private static void burst(ServerPlayer player, LivingEntity dead) {
        ServerLevel level = (ServerLevel) dead.level();
        Vec3 center = dead.position().add(0, dead.getBbHeight() / 2, 0);
        level.sendParticles(ParticleTypes.FLASH, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 30, 0.3, 0.3, 0.3, 0.25);
        level.playSound(null, dead.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.5f, 0.8f);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(BURST_RANGE),
                e -> e != dead && e instanceof Enemy && e.isAlive() && e.getType().is(EntityTypeTags.UNDEAD)
                        && e.distanceToSqr(dead) <= BURST_RANGE * BURST_RANGE)) {
            other.hurt(level.damageSources().indirectMagic(player, player), BURST_DAMAGE);
        }
    }

    // ---- Digging ----

    /** Last, so that protected blocks are left out: their break has been cancelled by then. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)
                || Spells.isDigging() || PerkSupport.isChaining() || player.isShiftKeyDown() || !player.gameMode.isSurvival()) {
            return;
        }
        Unique tool = Unique.of(player.getMainHandItem());
        if (tool == Unique.SEXTONS_SPADE && isDirt(level, event.getPos(), event.getState())) {
            List<BlockPos> square = PerkSupport.squareAround(player, event.getPos());
            PerkSupport.queueChain(player, square.stream().filter(p -> isDirt(level, p, level.getBlockState(p))).toList(), null);
        } else if (tool == Unique.CANDLEJACK && event.getState().is(BlockTags.MINEABLE_WITH_PICKAXE)) {
            PerkSupport.later(() -> placeTorch(player, level));
        }
    }

    /** Anything a shovel digs. Not suspicious sand and gravel, which would lose what they hide. */
    private static boolean isDirt(ServerLevel level, BlockPos pos, BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_SHOVEL) && !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0;
    }

    /** Puts one of the player's torches at their feet if it is dark there, like a player would, so protection applies. */
    private static void placeTorch(ServerPlayer player, ServerLevel level) {
        BlockPos feet = player.blockPosition();
        if (player.isRemoved() || !level.isEmptyBlock(feet) || level.getMaxLocalRawBrightness(feet) > DARK) {
            return;
        }
        ItemStack torches = player.getOffhandItem();
        for (int i = 0; i < player.getInventory().items.size() && !torches.is(Items.TORCH); i++) {
            torches = player.getInventory().items.get(i);
        }
        if (!torches.is(Items.TORCH)) {
            return;
        }
        BlockHitResult floor = new BlockHitResult(Vec3.atBottomCenterOf(feet), Direction.UP, feet.below(), false);
        if (torches.useOn(new UseOnContext(level, player, InteractionHand.OFF_HAND, torches, floor)).consumesAction()) {
            // Placing plays its sound to everyone but the player, whose own game normally plays it.
            player.playNotifySound(SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
        }
    }
}
