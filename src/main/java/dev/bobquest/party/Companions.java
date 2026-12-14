package dev.bobquest.party;

import dev.bobquest.Bobquest;
import dev.bobquest.party.Parties.Party;
import dev.bobquest.town.TownProtection;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SpawnerBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Rules for whatever fights for a player: hired companions (Modern Companions), tamed animals and summoned creatures.
 * They never go after or hurt their owner's party, what fights for the party, or the iron golems of a claimed town.
 * Works on ownership alone, so it needs no code from the mods.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Companions {
    public static final TagKey<Item> RECRUITS = TagKey.create(Registries.ITEM, Bobquest.id("companion_recruits"));
    public static final TagKey<Item> VETERANS = TagKey.create(Registries.ITEM, Bobquest.id("companion_veterans"));
    /** A companion's summoned creature's arrow is three steps from the player. */
    private static final int MAX_STEPS = 5;

    private Companions() {
    }

    /** The player behind this entity, also while they're offline: itself, its owner, its summoner or who shot it. Or null. */
    static UUID playerBehind(Entity entity) {
        for (int step = 0; entity != null && step < MAX_STEPS; step++) {
            if (entity instanceof Player) {
                return entity.getUUID();
            }
            if (entity instanceof OwnableEntity pet && pet.getOwnerUUID() != null) {
                Entity owner = pet.getOwner();
                if (owner == null || owner instanceof Player) {
                    return pet.getOwnerUUID();
                }
                entity = owner;
            } else if (entity instanceof IMagicSummon summon) {
                entity = summon.getSummoner();
            } else {
                entity = entity instanceof TraceableEntity shot ? shot.getOwner() : null;
            }
        }
        return null;
    }

    /** Whether {@code attacker} fights for a player who wouldn't want {@code target} hurt. Never true for players themselves. */
    public static boolean spares(Entity attacker, Entity target) {
        if (attacker == null || attacker == target || attacker instanceof Player || !(target.level() instanceof ServerLevel level)) {
            return false;
        }
        UUID player = playerBehind(attacker);
        if (player == null) {
            return false;
        }
        if (target instanceof IronGolem && TownProtection.protectedAt(level, target.blockPosition())) {
            return true;
        }
        UUID other = playerBehind(target);
        if (other == null) {
            return false;
        }
        Party party = PartyService.parties(level.getServer()).partyOf(player);
        return player.equals(other) || party != null && party.has(other);
    }

    @SubscribeEvent
    static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() != null && spares(event.getEntity(), event.getNewAboutToBeSetTarget())) {
            event.setCanceled(true);
        }
    }

    /** Splashes, stray arrows and spells hit without picking a target. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (spares(event.getSource().getEntity(), event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** Summon gems are spawn eggs underneath: on a spawner they would make it turn out companions and their gear forever. */
    @SubscribeEvent
    static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if ((stack.is(RECRUITS) || stack.is(VETERANS)) && !event.getEntity().isCreative()
                && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof SpawnerBlock) {
            event.setUseItem(TriState.FALSE);
        }
    }
}
