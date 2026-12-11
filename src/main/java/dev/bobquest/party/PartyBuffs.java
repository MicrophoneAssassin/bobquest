package dev.bobquest.party;

import dev.bobquest.Bobquest;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Role buffs. A player's role counts while they're in a party with another member online
 * ({@link PartyService#roleActive}). Attribute buffs are transient modifiers, checked every second
 * and right after any party change, so they also come back after respawning.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class PartyBuffs {
    static final double GUARDIAN_HEALTH = 4.0;
    static final double GUARDIAN_KNOCKBACK_RESISTANCE = 0.25;
    static final float STRIKER_DAMAGE = 1.10f;
    static final double SCOUT_SPEED = 0.10;
    static final double SCOUT_SAFE_FALL = 3.0;
    static final double PROSPECTOR_BREAK_SPEED = 0.15;
    /** Medics heal this much (half a heart) every {@link #MEDIC_INTERVAL} ticks. */
    static final float MEDIC_HEAL = 1.0f;
    static final int MEDIC_INTERVAL = 100;
    static final double MEDIC_RANGE = 16.0;

    private record Buff(PartyRole role, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
    }

    private static final Buff[] BUFFS = {
            new Buff(PartyRole.GUARDIAN, Attributes.MAX_HEALTH, Bobquest.id("role.guardian_health"), GUARDIAN_HEALTH, AttributeModifier.Operation.ADD_VALUE),
            new Buff(PartyRole.GUARDIAN, Attributes.KNOCKBACK_RESISTANCE, Bobquest.id("role.guardian_knockback"), GUARDIAN_KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE),
            new Buff(PartyRole.SCOUT, Attributes.MOVEMENT_SPEED, Bobquest.id("role.scout_speed"), SCOUT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            new Buff(PartyRole.SCOUT, Attributes.SAFE_FALL_DISTANCE, Bobquest.id("role.scout_fall"), SCOUT_SAFE_FALL, AttributeModifier.Operation.ADD_VALUE),
            new Buff(PartyRole.PROSPECTOR, Attributes.BLOCK_BREAK_SPEED, Bobquest.id("role.prospector_break"), PROSPECTOR_BREAK_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
    };

    private PartyBuffs() {
    }

    /** Puts every online player's role modifiers in line with their party and role. */
    public static void refresh(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            refresh(player);
        }
    }

    public static void refresh(ServerPlayer player) {
        PartyRole active = PartyService.roleActive(player) ? PartyService.role(player) : null;
        for (Buff buff : BUFFS) {
            AttributeInstance instance = player.getAttribute(buff.attribute());
            if (instance == null) {
                continue;
            }
            if (buff.role() == active) {
                if (instance.getModifier(buff.id()) == null) {
                    instance.addTransientModifier(new AttributeModifier(buff.id(), buff.amount(), buff.operation()));
                }
            } else if (instance.getModifier(buff.id()) != null) {
                instance.removeModifier(buff.id());
                if (player.getHealth() > player.getMaxHealth()) {
                    player.setHealth(player.getMaxHealth());
                }
            }
        }
    }

    public static boolean active(ServerPlayer player, PartyRole role) {
        return PartyService.role(player) == role && PartyService.roleActive(player);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();
        if (tick % 20 == 0) {
            refresh(server);
        }
        if (tick % MEDIC_INTERVAL == 0) {
            for (ServerPlayer medic : server.getPlayerList().getPlayers()) {
                medicHeal(medic);
            }
        }
    }

    /** Medic: heals themself and party members within 16 blocks a little. */
    public static void medicHeal(ServerPlayer medic) {
        if (!medic.isAlive() || !active(medic, PartyRole.MEDIC)) {
            return;
        }
        heal(medic);
        for (ServerPlayer other : PartyService.near(medic, MEDIC_RANGE)) {
            heal(other);
        }
    }

    private static void heal(ServerPlayer player) {
        if (player.getHealth() < player.getMaxHealth()) {
            player.heal(MEDIC_HEAL);
        }
    }

    /** Striker: 10% more damage to mobs, melee or ranged. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player) && event.getSource().getEntity() instanceof ServerPlayer striker
                && active(striker, PartyRole.STRIKER)) {
            event.setAmount(event.getAmount() * STRIKER_DAMAGE);
        }
    }
}
