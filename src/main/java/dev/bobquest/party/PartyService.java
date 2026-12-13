package dev.bobquest.party;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import dev.bobquest.network.PartyStatePayload;
import dev.bobquest.party.Parties.Party;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Forming and leaving parties, and picking a role. Used by the party screen (through
 * {@code PartyActionPayload}) and by {@code /bobquest party}. Every change re-sends the party's
 * state to everyone it concerns. Parties have no size limit.
 */
public final class PartyService {
    /** How near a party member must be to share kill XP, in blocks, in the same dimension. */
    public static final double NEAR = 32.0;

    private PartyService() {
    }

    public static Parties parties(MinecraftServer server) {
        return Parties.get(server);
    }

    /** The player's party, or null. */
    public static Party party(ServerPlayer player) {
        return parties(player.server).partyOf(player.getUUID());
    }

    public static PartyRole role(ServerPlayer player) {
        return parties(player.server).role(player.getUUID());
    }

    public static boolean sameParty(ServerPlayer a, ServerPlayer b) {
        Party party = party(a);
        return party != null && a != b && party.has(b.getUUID());
    }

    /** Online members of the player's party, not counting the player. */
    public static List<ServerPlayer> others(ServerPlayer player) {
        Party party = party(player);
        List<ServerPlayer> out = new ArrayList<>();
        if (party != null) {
            for (UUID id : party.members()) {
                ServerPlayer other = player.server.getPlayerList().getPlayer(id);
                if (other != null && other != player) {
                    out.add(other);
                }
            }
        }
        return out;
    }

    /** Living party members in the player's dimension within {@code range} blocks, not counting the player. */
    public static List<ServerPlayer> near(ServerPlayer player, double range) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer other : others(player)) {
            if (other.level() == player.level() && other.isAlive() && !other.isSpectator()
                    && other.distanceTo(player) <= range) {
                out.add(other);
            }
        }
        return out;
    }

    /**
     * Who gets credit for what this player did: the player first, then online members of their party in
     * the same dimension who were {@code there}. Someone who died there a moment ago still counts.
     */
    public static List<ServerPlayer> credited(ServerPlayer player, Predicate<ServerPlayer> there) {
        List<ServerPlayer> out = new ArrayList<>(List.of(player));
        for (ServerPlayer other : others(player)) {
            if (other.level() == player.level() && !other.isSpectator() && there.test(other)) {
                out.add(other);
            }
        }
        return out;
    }

    /** Whether the player's role buff is on: they're in a party with another member online. */
    public static boolean roleActive(ServerPlayer player) {
        return role(player) != null && !others(player).isEmpty();
    }

    // ---- Actions ----

    /**
     * Puts a player in the shared party at login, unless they're in a party already, or left or were
     * removed from one since they last joined one. Returns whether they joined.
     */
    public static boolean autoJoin(ServerPlayer player) {
        Parties parties = parties(player.server);
        remember(player);
        if (parties.partyOf(player.getUUID()) != null || parties.staysOut(player.getUUID())) {
            return false;
        }
        joined(player, parties.joinShared(player.getUUID()));
        return true;
    }

    /** Tells everyone about a new member, and the member to pick a role if they have none. */
    private static void joined(ServerPlayer player, Party party) {
        tellParty(player.server, party, Component.translatable("bobquest.party.joined", player.getDisplayName()).withStyle(ChatFormatting.GREEN));
        if (role(player) == null) {
            player.sendSystemMessage(Component.translatable("bobquest.party.pick_role",
                    Component.keybind("key.bobquest.party").withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.YELLOW));
        }
        syncAll(player.server, party.members());
        PartyBuffs.refresh(player.server);
    }

    public static boolean invite(ServerPlayer from, ServerPlayer to) {
        Parties parties = parties(from.server);
        remember(from);
        remember(to);
        if (from == to) {
            return fail(from, "bobquest.party.invite_self");
        }
        if (sameParty(from, to)) {
            return fail(from, "bobquest.party.already_member", to.getDisplayName());
        }
        parties.invite(from.getUUID(), to.getUUID(), now(from.server));
        from.sendSystemMessage(Component.translatable("bobquest.party.invited", to.getDisplayName()).withStyle(ChatFormatting.GREEN));
        Component accept = Component.translatable("bobquest.party.accept_button").withStyle(style -> style
                .withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bobquest party accept " + from.getGameProfile().getName()))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("bobquest.party.accept_hover"))));
        to.sendSystemMessage(Component.translatable("bobquest.party.invite_received", from.getDisplayName(), accept,
                Component.keybind("key.bobquest.party").withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.YELLOW));
        to.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 1.2f);
        sync(to);
        return true;
    }

    /** Accepts an invite: joins the inviter's party, or starts one with them as leader. Leaves any old party first. */
    public static boolean accept(ServerPlayer player, UUID inviter) {
        MinecraftServer server = player.server;
        Parties parties = parties(server);
        remember(player);
        if (!parties.takeInvite(inviter, player.getUUID(), now(server))) {
            sync(player);
            return fail(player, "bobquest.party.no_invite");
        }
        Party party = parties.partyOf(inviter);
        if (party == null) {
            ServerPlayer host = server.getPlayerList().getPlayer(inviter);
            if (host == null) {
                sync(player);
                return fail(player, "bobquest.party.inviter_gone");
            }
            if (parties.partyOf(player.getUUID()) != null) {
                leave(player);
            }
            party = parties.create(inviter);
        } else if (party.has(player.getUUID())) {
            sync(player);
            return fail(player, "bobquest.party.already_in");
        } else if (parties.partyOf(player.getUUID()) != null) {
            leave(player);
        }
        parties.add(party, player.getUUID());
        joined(player, party);
        return true;
    }

    public static boolean decline(ServerPlayer player, UUID inviter) {
        boolean had = parties(player.server).takeInvite(inviter, player.getUUID(), now(player.server));
        sync(player);
        return had;
    }

    public static boolean leave(ServerPlayer player) {
        MinecraftServer server = player.server;
        Parties parties = parties(server);
        Party party = parties.partyOf(player.getUUID());
        if (party == null) {
            return fail(player, "bobquest.party.not_in");
        }
        List<UUID> left = parties.remove(player.getUUID());
        player.sendSystemMessage(Component.translatable("bobquest.party.you_left").withStyle(ChatFormatting.YELLOW));
        if (left.size() == 1 && parties.partyOf(left.get(0)) == null) {
            tellPlayers(server, left, Component.translatable("bobquest.party.disbanded", player.getDisplayName()).withStyle(ChatFormatting.YELLOW));
        } else {
            tellPlayers(server, left, Component.translatable("bobquest.party.left", player.getDisplayName()).withStyle(ChatFormatting.YELLOW));
        }
        sync(player);
        syncAll(server, left);
        PartyBuffs.refresh(server);
        return true;
    }

    /** The leader removes another member. */
    public static boolean kick(ServerPlayer leader, UUID target) {
        MinecraftServer server = leader.server;
        Parties parties = parties(server);
        Party party = parties.partyOf(leader.getUUID());
        if (party == null || !party.leader().equals(leader.getUUID())) {
            return fail(leader, "bobquest.party.not_leader");
        }
        if (target.equals(leader.getUUID()) || !party.has(target)) {
            return fail(leader, "bobquest.party.not_member");
        }
        String name = parties.name(target);
        List<UUID> left = parties.remove(target);
        tellPlayers(server, left, Component.translatable("bobquest.party.kicked", name).withStyle(ChatFormatting.YELLOW));
        ServerPlayer kicked = server.getPlayerList().getPlayer(target);
        if (kicked != null) {
            kicked.sendSystemMessage(Component.translatable("bobquest.party.you_were_kicked", leader.getDisplayName()).withStyle(ChatFormatting.YELLOW));
            sync(kicked);
        }
        syncAll(server, left);
        PartyBuffs.refresh(server);
        return true;
    }

    public static boolean setRole(ServerPlayer player, PartyRole role) {
        MinecraftServer server = player.server;
        Parties parties = parties(server);
        remember(player);
        parties.setRole(player.getUUID(), role);
        player.sendSystemMessage(Component.translatable("bobquest.party.role_set", role.displayName().copy().withColor(role.color()),
                role.description()).withStyle(ChatFormatting.GREEN));
        Party party = parties.partyOf(player.getUUID());
        if (party != null) {
            syncAll(server, party.members());
        } else {
            sync(player);
        }
        PartyBuffs.refresh(server);
        return true;
    }

    // ---- Sync and messages ----

    /** Sends a player the state of their party and their open invites, if their client has the mod. */
    public static void sync(ServerPlayer player) {
        if (player.connection == null || !player.connection.hasChannel(PartyStatePayload.TYPE)) {
            return;
        }
        PacketDistributor.sendToPlayer(player, PartyStatePayload.of(player));
    }

    static void syncAll(MinecraftServer server, Collection<UUID> players) {
        for (UUID id : players) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                sync(player);
            }
        }
    }

    /** Re-sends the player's party to its other members, e.g. when the player logs in or out. */
    static void syncParty(ServerPlayer player) {
        Party party = party(player);
        if (party != null) {
            syncAll(player.server, party.members());
        }
    }

    static void remember(ServerPlayer player) {
        parties(player.server).remember(player.getUUID(), player.getGameProfile().getName());
    }

    private static void tellParty(MinecraftServer server, Party party, Component message) {
        tellPlayers(server, party.members(), message);
    }

    private static void tellPlayers(MinecraftServer server, Collection<UUID> players, Component message) {
        for (UUID id : players) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                player.sendSystemMessage(message);
            }
        }
    }

    private static boolean fail(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED));
        return false;
    }

    static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }
}
