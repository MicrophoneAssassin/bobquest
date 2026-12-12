package dev.bobquest.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.party.Parties;
import dev.bobquest.party.Parties.Party;
import dev.bobquest.party.PartyRole;
import dev.bobquest.party.PartyService;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server to client: the player's party, their role and their open invites, sent whenever any of
 * those change. The client keeps the latest one in {@link #latest} for the party screen.
 */
public record PartyStatePayload(List<Member> members, PartyRole role, List<Invite> invites) implements CustomPacketPayload {
    public static final Type<PartyStatePayload> TYPE = new Type<>(Bobquest.id("party_state"));

    public record Member(UUID id, String name, PartyRole role, boolean online, boolean leader) {
    }

    public record Invite(UUID from, String name) {
    }

    /** Before any state arrives: no party, no role. */
    public static final PartyStatePayload EMPTY = new PartyStatePayload(List.of(), null, List.of());

    /** The newest state this client received. Only set on the client. */
    public static volatile PartyStatePayload latest = EMPTY;

    public static final StreamCodec<FriendlyByteBuf, PartyStatePayload> STREAM_CODEC = StreamCodec.of(
            PartyStatePayload::write, PartyStatePayload::read);

    public static PartyStatePayload of(ServerPlayer player) {
        Parties parties = PartyService.parties(player.server);
        List<Member> members = new ArrayList<>();
        Party party = parties.partyOf(player.getUUID());
        if (party != null) {
            for (UUID id : party.members()) {
                ServerPlayer online = player.server.getPlayerList().getPlayer(id);
                members.add(new Member(id, online != null ? online.getGameProfile().getName() : parties.name(id),
                        parties.role(id), online != null, id.equals(party.leader())));
            }
        }
        List<Invite> invites = new ArrayList<>();
        for (UUID from : parties.invitesTo(player.getUUID(), player.server.overworld().getGameTime())) {
            invites.add(new Invite(from, parties.name(from)));
        }
        return new PartyStatePayload(members, parties.role(player.getUUID()), invites);
    }

    private static void write(FriendlyByteBuf buf, PartyStatePayload state) {
        buf.writeVarInt(state.members.size());
        for (Member m : state.members) {
            UUIDUtil.STREAM_CODEC.encode(buf, m.id());
            buf.writeUtf(m.name(), 32);
            writeRole(buf, m.role());
            buf.writeBoolean(m.online());
            buf.writeBoolean(m.leader());
        }
        writeRole(buf, state.role);
        buf.writeVarInt(state.invites.size());
        for (Invite i : state.invites) {
            UUIDUtil.STREAM_CODEC.encode(buf, i.from());
            buf.writeUtf(i.name(), 32);
        }
    }

    private static PartyStatePayload read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<Member> members = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            members.add(new Member(UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(32), readRole(buf), buf.readBoolean(), buf.readBoolean()));
        }
        PartyRole role = readRole(buf);
        count = buf.readVarInt();
        List<Invite> invites = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            invites.add(new Invite(UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(32)));
        }
        return new PartyStatePayload(members, role, invites);
    }

    private static void writeRole(FriendlyByteBuf buf, PartyRole role) {
        buf.writeVarInt(role == null ? -1 : role.ordinal());
    }

    private static PartyRole readRole(FriendlyByteBuf buf) {
        int i = buf.readVarInt();
        return i < 0 || i >= PartyRole.values().length ? null : PartyRole.values()[i];
    }

    public boolean inParty() {
        return !members.isEmpty();
    }

    public boolean isLeader(UUID player) {
        return members.stream().anyMatch(m -> m.leader() && m.id().equals(player));
    }

    public boolean isMember(UUID player) {
        return member(player) != null;
    }

    /** This player's entry in the party, or null if they aren't in it. */
    public Member member(UUID player) {
        for (Member m : members) {
            if (m.id().equals(player)) {
                return m;
            }
        }
        return null;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
