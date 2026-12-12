package dev.bobquest.party;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.network.PartyStatePayload;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Puts players in the shared party at login, keeps party screens current as players come and go, and shares kill XP. */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class PartyEvents {
    /** Party members near a kill get this share of the kill bonus. */
    public static final double KILL_SHARE = 0.5;

    private PartyEvents() {
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PartyService.remember(player);
            // Only clients with the mod, which also leaves out the mock players in GameTests.
            if (Config.AUTO_JOIN_PARTY.get() && player.connection.hasChannel(PartyStatePayload.TYPE)) {
                PartyService.autoJoin(player);
            }
            PartyService.sync(player);
            PartyService.syncParty(player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // The player still counts as online during this event, so sync the others at the end of the tick.
            dev.bobquest.perk.PerkSupport.later(() -> {
                PartyService.syncParty(player);
                PartyBuffs.refresh(player.server);
            });
        }
    }

    /**
     * Called by {@link SkillEvents} after a player earns a kill bonus: party members within
     * {@link PartyService#NEAR} blocks get half of it, in the skill of the weapon they're holding
     * (Defense if they hold none).
     */
    public static void shareKill(ServerPlayer killer, double killXp) {
        for (ServerPlayer member : PartyService.near(killer, PartyService.NEAR)) {
            if (SkillEvents.earnsXp(member)) {
                SkillService.grant(member, sharedSkill(member.getMainHandItem()), killXp * KILL_SHARE);
            }
        }
    }

    static Skill sharedSkill(ItemStack held) {
        if (held.is(ItemTags.SWORDS)) {
            return Skill.BLADES;
        }
        if (held.is(ItemTags.AXES)) {
            return Skill.AXES;
        }
        if (held.getItem() instanceof BowItem || held.getItem() instanceof CrossbowItem) {
            return Skill.ARCHERY;
        }
        return Skill.DEFENSE;
    }
}
