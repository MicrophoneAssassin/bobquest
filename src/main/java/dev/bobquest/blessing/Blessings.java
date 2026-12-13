package dev.bobquest.blessing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import dev.bobquest.artifact.ArtifactPerks;
import dev.bobquest.castle.CastlePerks;
import dev.bobquest.Bobquest;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Giving, reading and applying shrine blessings. Stone, Ward and Wind are attribute modifiers on
 * their effect ({@code registry/ModEffects}); Night and Hearth tick in {@link BlessingEffect};
 * Hunt is here; Fortune is read by the coin code and Learning by {@code SkillService.grant}.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Blessings {
    public static final double STONE_BREAK_SPEED = 0.20;
    public static final double WARD_ARMOR = 2.0;
    public static final double WIND_SPEED = 0.10;
    public static final float HUNT_DAMAGE = 1.10f;
    /** Coins from chests and mobs are multiplied by this. */
    public static final double FORTUNE_COINS = 1.5;
    /** Each stack in a chest has this chance to come doubled. */
    public static final float FORTUNE_DOUBLE_CHANCE = 0.2f;
    public static final double LEARNING_XP = 1.10;
    /** Hearth heals this much (half a heart) every {@link #HEARTH_INTERVAL} ticks while food is above {@link #HEARTH_MIN_FOOD}. */
    public static final float HEARTH_HEAL = 1.0f;
    public static final int HEARTH_INTERVAL = 100;
    public static final int HEARTH_MIN_FOOD = 6;
    /** Rare blessings (Fortune, Learning) are only found this many blocks or more from the world's centre. */
    public static final int RARE_DISTANCE = 1000;

    /** Which blessing a player was given last, in their own saved data. */
    private static final String LATEST = "bobquest.latest_blessing";

    /** The blessings a dead player gets back when they respawn. */
    private static final String KEPT = "bobquest.kept_blessings";

    private Blessings() {
    }

    public static void bind(Blessing blessing, DeferredHolder<MobEffect, BlessingEffect> effect) {
        blessing.bind(effect);
    }

    /** The blessing a player carries (the first in the list if they have two), or null. */
    public static Blessing current(LivingEntity entity) {
        for (Blessing b : Blessing.values()) {
            if (entity.hasEffect(b.effect())) {
                return b;
            }
        }
        return null;
    }

    public static boolean has(LivingEntity entity, Blessing blessing) {
        return entity.hasEffect(blessing.effect());
    }

    /** Every blessing a player carries. */
    public static List<Blessing> all(LivingEntity entity) {
        return Arrays.stream(Blessing.values()).filter(b -> has(entity, b)).toList();
    }

    /**
     * Gives a blessing. It replaces the one the player carries, or the older of two once the
     * castle's chapel lets everyone carry two. Returns false if the player already carries it.
     */
    public static boolean bless(ServerPlayer player, Blessing blessing) {
        if (has(player, blessing)) {
            return false;
        }
        String latest = player.getPersistentData().getString(LATEST);
        List<Blessing> oldest = new ArrayList<>(all(player));
        oldest.sort(Comparator.comparing(b -> b.id().equals(latest)));
        int extra = oldest.size() - (CastlePerks.blessings(player.server) - 1);
        for (int i = 0; i < extra; i++) {
            player.removeEffect(oldest.get(i).effect());
        }
        player.getPersistentData().putString(LATEST, blessing.id());
        player.addEffect(new MobEffectInstance(blessing.effect(), MobEffectInstance.INFINITE_DURATION, 0, true, false, true));
        return true;
    }

    /** Blessings end with death, unless the Gravekeeper's Lantern stands at the castle. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ArtifactPerks.keepsBlessings(player.server)) {
            String latest = player.getPersistentData().getString(LATEST);
            ListTag kept = new ListTag();
            // Oldest first, so that they come back in the order they were given.
            all(player).stream().sorted(Comparator.comparing(b -> b.id().equals(latest))).forEach(b -> kept.add(StringTag.valueOf(b.id())));
            // Only this part of a player's data outlasts death.
            CompoundTag lasting = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            lasting.put(KEPT, kept);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, lasting);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CompoundTag lasting = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            List<String> kept = lasting.getList(KEPT, Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
            lasting.remove(KEPT);
            for (String id : kept) {
                Arrays.stream(Blessing.values()).filter(b -> b.id().equals(id)).forEach(b -> bless(player, b));
            }
        }
    }

    /** What a shrine says above the hotbar when a player prays at it. Keep it short: that line never wraps. */
    public static Component message(Blessing blessing, boolean granted) {
        return granted
                ? Component.translatable("bobquest.shrine.blessed", blessing.title(), blessing.summary())
                : Component.translatable("bobquest.shrine.already", blessing.title());
    }

    /** Whether a shrine at this spot may carry a rare blessing. */
    public static boolean farEnough(BlockPos pos) {
        return (long) pos.getX() * pos.getX() + (long) pos.getZ() * pos.getZ() >= (long) RARE_DISTANCE * RARE_DISTANCE;
    }

    /** Hunt: 10% more damage to mobs, melee or ranged. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player) && event.getSource().getEntity() instanceof ServerPlayer hunter
                && has(hunter, Blessing.HUNT)) {
            event.setAmount(event.getAmount() * HUNT_DAMAGE);
        }
    }
}
