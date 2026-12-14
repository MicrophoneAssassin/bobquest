package dev.bobquest.party;

import dev.bobquest.Bobquest;
import dev.bobquest.Config;
import dev.bobquest.network.PartyStatePayload;
import dev.bobquest.magic.WandItem;
import dev.bobquest.skill.Skill;
import dev.bobquest.skill.SkillData;
import dev.bobquest.skill.SkillEvents;
import dev.bobquest.skill.SkillService;
import io.redspace.ironsspellbooks.registries.ComponentRegistry;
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
     * {@link PartyService#NEAR} blocks get half of it, in the skill of the weapon they're holding:
     * the higher of Sorcery and Mending for a staff, and Defense if they hold none.
     */
    public static void shareKill(ServerPlayer killer, double killXp) {
        for (ServerPlayer member : PartyService.near(killer, PartyService.NEAR)) {
            if (SkillEvents.earnsXp(member)) {
                SkillService.grant(member, sharedSkill(member), killXp * KILL_SHARE);
            }
        }
    }

    /** The skill of the weapon someone holds, which their share of a kill's XP goes to. */
    public static Skill sharedSkill(ServerPlayer member) {
        ItemStack held = member.getMainHandItem();
        if (held.is(ItemTags.SWORDS)) {
            return Skill.BLADES;
        }
        if (held.is(ItemTags.AXES)) {
            return Skill.AXES;
        }
        if (held.getItem() instanceof BowItem || held.getItem() instanceof CrossbowItem) {
            return Skill.ARCHERY;
        }
        if (held.getItem() instanceof WandItem wand) {
            return wand.skill();
        }
        if (held.has(ComponentRegistry.CASTING_IMPLEMENT)) {
            SkillData data = SkillService.data(member);
            return data.xp(Skill.MENDING) > data.xp(Skill.SORCERY) ? Skill.MENDING : Skill.SORCERY;
        }
        return Skill.DEFENSE;
    }
}
