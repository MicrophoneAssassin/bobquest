package dev.bobquest.perk;

import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.magic.Spells;
import dev.bobquest.skill.SkillService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Effects of the Archery perk tree. Eagle Eye's zoom is client-side, in ClientPerkEvents. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class ArcheryPerks {
    static final float STEADY_AIM = 1.05f;
    static final double FLETCHER_CHANCE = 0.25;
    static final double LONG_SHOT_FROM = 10.0;
    static final double LONG_SHOT_PER_BLOCK = 0.02;
    static final double LONG_SHOT_MAX = 0.5;
    /** Quick Nock: every 4th tick of drawing counts twice, so a full draw takes 16 ticks instead of 20. */
    static final int QUICK_NOCK_EVERY = 4;
    static final double RECOVERY_CHANCE = 0.5;
    static final float HEADSHOT = 1.5f;
    static final double HEAD_ZONE = 0.3;
    static final double VOLLEY_CHANCE = 0.10;
    static final float VOLLEY_SPREAD = 10.0f;
    public static final float EAGLE_EYE_FOV = 0.7f;

    static final String SHOT_FROM = Bobquest.MODID + ":shot_from";
    /** Arrows made by perks (volley, reflect). They don't trigger fletcher or volley again. */
    static final String EXTRA = Bobquest.MODID + ":extra_arrow";

    private ArcheryPerks() {
    }

    /** A player's arrow, not a trident. */
    static ServerPlayer shooter(AbstractArrow arrow) {
        return arrow instanceof ThrownTrident || !(arrow.getOwner() instanceof ServerPlayer player) ? null : player;
    }

    public static void markExtra(AbstractArrow arrow) {
        arrow.getPersistentData().putBoolean(EXTRA, true);
    }

    // ---- When an arrow is shot ----

    @SubscribeEvent
    static void onArrowJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof AbstractArrow arrow)) {
            return;
        }
        ServerPlayer player = shooter(arrow);
        if (player == null) {
            return;
        }
        CompoundTag data = arrow.getPersistentData();
        data.putDouble(SHOT_FROM + "_x", arrow.getX());
        data.putDouble(SHOT_FROM + "_y", arrow.getY());
        data.putDouble(SHOT_FROM + "_z", arrow.getZ());
        if (data.getBoolean(EXTRA)) {
            return;
        }
        if (arrow.isCritArrow() && SkillService.hasPerk(player, PerkList.ARCHERY_DEADEYE)) {
            arrow.setPierceLevel((byte) (arrow.getPierceLevel() + 1));
        }
        if (arrow.pickup == AbstractArrow.Pickup.ALLOWED && SkillService.hasPerk(player, PerkList.ARCHERY_FLETCHER)
                && PerkSupport.roll(level.getRandom(), FLETCHER_CHANCE)) {
            // The arrow wasn't used up: give it back, and make the one in flight unpickable like Infinity.
            ItemStack refund = arrow.getPickupItemStackOrigin().copyWithCount(1);
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            if (!player.getInventory().add(refund)) {
                player.drop(refund, false);
            }
        }
        if (arrow.getWeaponItem() != null && arrow.getWeaponItem().getItem() instanceof BowItem
                && SkillService.hasPerk(player, PerkList.ARCHERY_VOLLEY) && PerkSupport.roll(level.getRandom(), VOLLEY_CHANCE)) {
            // Spawning inside a join event is unsafe, so fire the extra arrows once this tick's events are done.
            PerkSupport.later(() -> volley(player, arrow));
        }
    }

    static void volley(ServerPlayer player, AbstractArrow original) {
        if (player.isRemoved()) {
            return;
        }
        float speed = (float) original.getDeltaMovement().length();
        for (float angle : new float[] {-VOLLEY_SPREAD, VOLLEY_SPREAD}) {
            Arrow extra = new Arrow(player.level(), player, original.getPickupItemStackOrigin().copyWithCount(1), null);
            extra.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            extra.setBaseDamage(original.getBaseDamage());
            extra.setCritArrow(original.isCritArrow());
            markExtra(extra);
            extra.shootFromRotation(player, player.getXRot(), player.getYRot() + angle, 0.0f, speed, 1.0f);
            player.level().addFreshEntity(extra);
        }
    }

    /** Quick Nock. Runs on both sides so the client's bow animation keeps up. */
    @SubscribeEvent
    static void onUseTick(LivingEntityUseItemEvent.Tick event) {
        if (event.getEntity() instanceof Player player && event.getItem().getItem() instanceof BowItem
                && player.tickCount % QUICK_NOCK_EVERY == 0 && event.getDuration() > 1
                && SkillService.hasPerk(player, PerkList.ARCHERY_QUICK_NOCK)) {
            event.setDuration(event.getDuration() - 1);
        }
    }

    // ---- When an arrow hits ----

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof AbstractArrow arrow) || Spells.isSpell(event.getSource())) {
            return;
        }
        ServerPlayer player = shooter(arrow);
        if (player == null) {
            return;
        }
        LivingEntity target = event.getEntity();
        float multiplier = 1.0f;
        if (SkillService.hasPerk(player, PerkList.ARCHERY_STEADY_AIM)) {
            multiplier *= STEADY_AIM;
        }
        if (SkillService.hasPerk(player, PerkList.ARCHERY_LONG_SHOT)) {
            multiplier *= (float) longShotMultiplier(arrow, target);
        }
        if (SkillService.hasPerk(player, PerkList.ARCHERY_HEADSHOT) && isHeadshot(arrow, target)) {
            multiplier *= HEADSHOT;
        }
        event.setAmount(event.getAmount() * multiplier);
    }

    /** +2% damage per block past 10, up to +50%. */
    static double longShotMultiplier(AbstractArrow arrow, LivingEntity target) {
        CompoundTag data = arrow.getPersistentData();
        if (!data.contains(SHOT_FROM + "_x")) {
            return 1.0;
        }
        Vec3 from = new Vec3(data.getDouble(SHOT_FROM + "_x"), data.getDouble(SHOT_FROM + "_y"), data.getDouble(SHOT_FROM + "_z"));
        double distance = from.distanceTo(target.position());
        return 1.0 + Math.min(LONG_SHOT_MAX, Math.max(0.0, (distance - LONG_SHOT_FROM) * LONG_SHOT_PER_BLOCK));
    }

    /** True if the arrow's path meets the target's box near eye level. */
    static boolean isHeadshot(AbstractArrow arrow, LivingEntity target) {
        Vec3 start = arrow.position();
        Optional<Vec3> hit = target.getBoundingBox().clip(start, start.add(arrow.getDeltaMovement()));
        double y = hit.map(Vec3::y).orElse(start.y);
        return y >= target.getEyeY() - HEAD_ZONE;
    }

    /** Recovery: an arrow that hits a mob sometimes drops back to be picked up. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getSource().getDirectEntity() instanceof AbstractArrow arrow) || Spells.isSpell(event.getSource())
                || event.getEntity() instanceof Player) {
            return;
        }
        ServerPlayer player = shooter(arrow);
        if (player != null && arrow.pickup == AbstractArrow.Pickup.ALLOWED && arrow.getPierceLevel() <= 0
                && SkillService.hasPerk(player, PerkList.ARCHERY_RECOVERY)
                && PerkSupport.roll(player.getRandom(), RECOVERY_CHANCE)
                && event.getEntity().level() instanceof ServerLevel level) {
            ItemStack stack = arrow.getPickupItemStackOrigin().copyWithCount(1);
            level.addFreshEntity(PerkSupport.dropAt(level, event.getEntity().blockPosition(), stack));
        }
    }
}
