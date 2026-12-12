package dev.bobquest.party;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every party on the server (one of them shared: everyone joins it when they log in), the role each player last picked and the last name seen for each
 * member (so offline members still show by name). Saved with the overworld. Invites are kept in
 * memory only: they expire after a few minutes anyway.
 */
public final class Parties extends SavedData {
    private static final String NAME = "bobquest_parties";
    /** How long an invite stays open, in ticks (5 minutes). */
    static final long INVITE_TICKS = 5 * 60 * 20;

    /** A party: members in the order they joined; the leader is one of them. */
    public static final class Party {
        final UUID id;
        UUID leader;
        final List<UUID> members = new ArrayList<>();

        Party(UUID id, UUID leader) {
            this.id = id;
            this.leader = leader;
        }

        public UUID id() {
            return id;
        }

        public UUID leader() {
            return leader;
        }

        public List<UUID> members() {
            return List.copyOf(members);
        }

        public boolean has(UUID player) {
            return members.contains(player);
        }
    }

    private final List<Party> parties = new ArrayList<>();
    private final Map<UUID, Party> byMember = new HashMap<>();
    /** The party players join by themselves at login. Null until the first login; the party itself may be gone if everyone left. */
    private UUID shared;
    /** Players who left their party or were removed from one: they aren't put in the shared party again until they join one. */
    private final Set<UUID> staysOut = new HashSet<>();
    private final Map<UUID, PartyRole> roles = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    /** Invitee to (inviter to the game time the invite expires). */
    private final Map<UUID, Map<UUID, Long>> invites = new HashMap<>();

    public static Parties get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Parties::new, Parties::load), NAME);
    }

    public Party partyOf(UUID player) {
        return byMember.get(player);
    }

    public PartyRole role(UUID player) {
        return roles.get(player);
    }

    void setRole(UUID player, PartyRole role) {
        roles.put(player, role);
        setDirty();
    }

    public String name(UUID player) {
        return names.getOrDefault(player, "?");
    }

    void remember(UUID player, String name) {
        if (!name.equals(names.put(player, name))) {
            setDirty();
        }
    }

    Party create(UUID leader) {
        Party party = new Party(UUID.randomUUID(), leader);
        parties.add(party);
        add(party, leader);
        return party;
    }

    void add(Party party, UUID player) {
        party.members.add(player);
        byMember.put(player, party);
        staysOut.remove(player);
        setDirty();
    }

    /**
     * The shared party, or null if it has nobody in it yet. The first time, a world that already has
     * parties turns the biggest one into the shared party, so friends who play together stay together.
     */
    Party shared() {
        if (shared == null) {
            parties.stream().max(Comparator.comparingInt(p -> p.members.size())).ifPresent(p -> {
                shared = p.id;
                setDirty();
            });
        }
        for (Party party : parties) {
            if (party.id.equals(shared)) {
                return party;
            }
        }
        return null;
    }

    boolean staysOut(UUID player) {
        return staysOut.contains(player);
    }

    /** Puts a player in the shared party, starting it with them as leader if it's empty. */
    Party joinShared(UUID player) {
        Party party = shared();
        if (party == null) {
            party = create(player);
            shared = party.id;
        } else {
            add(party, player);
        }
        return party;
    }

    /**
     * Takes a player out of their party. A party left with one member is disbanded, except the shared
     * one, which waits for others to log in. Returns who is left.
     */
    List<UUID> remove(UUID player) {
        Party party = byMember.remove(player);
        if (party == null) {
            return List.of();
        }
        party.members.remove(player);
        staysOut.add(player);
        if (player.equals(party.leader) && !party.members.isEmpty()) {
            party.leader = party.members.get(0);
        }
        List<UUID> left = List.copyOf(party.members);
        if (party.members.size() <= (party.id.equals(shared) ? 0 : 1)) {
            party.members.forEach(byMember::remove);
            party.members.clear();
            parties.remove(party);
        }
        setDirty();
        return left;
    }

    void invite(UUID inviter, UUID invitee, long now) {
        invites.computeIfAbsent(invitee, k -> new LinkedHashMap<>()).put(inviter, now + INVITE_TICKS);
    }

    /** Removes the invite and says whether it was still open. */
    boolean takeInvite(UUID inviter, UUID invitee, long now) {
        Map<UUID, Long> mine = invites.get(invitee);
        Long expires = mine == null ? null : mine.remove(inviter);
        return expires != null && expires >= now;
    }

    /** Open invites to a player: the inviters, oldest first. Drops expired ones. */
    public List<UUID> invitesTo(UUID invitee, long now) {
        Map<UUID, Long> mine = invites.get(invitee);
        if (mine == null) {
            return List.of();
        }
        for (Iterator<Long> it = mine.values().iterator(); it.hasNext();) {
            if (it.next() < now) {
                it.remove();
            }
        }
        return List.copyOf(mine.keySet());
    }

    public static Parties load(CompoundTag tag, HolderLookup.Provider registries) {
        Parties data = new Parties();
        if (tag.hasUUID("shared")) {
            data.shared = tag.getUUID("shared");
        }
        for (Tag t : tag.getList("stays_out", Tag.TAG_INT_ARRAY)) {
            data.staysOut.add(NbtUtils.loadUUID(t));
        }
        for (Tag t : tag.getList("parties", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            Party party = new Party(p.getUUID("id"), p.getUUID("leader"));
            for (Tag m : p.getList("members", Tag.TAG_INT_ARRAY)) {
                UUID member = NbtUtils.loadUUID(m);
                party.members.add(member);
                data.byMember.put(member, party);
            }
            if (party.members.size() > (party.id.equals(data.shared) ? 0 : 1)) {
                data.parties.add(party);
            } else {
                party.members.forEach(data.byMember::remove);
            }
        }
        CompoundTag roles = tag.getCompound("roles");
        for (String key : roles.getAllKeys()) {
            PartyRole role = PartyRole.byKey(roles.getString(key));
            if (role != null) {
                data.roles.put(UUID.fromString(key), role);
            }
        }
        CompoundTag names = tag.getCompound("names");
        for (String key : names.getAllKeys()) {
            data.names.put(UUID.fromString(key), names.getString(key));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Party party : parties) {
            CompoundTag p = new CompoundTag();
            p.putUUID("id", party.id);
            p.putUUID("leader", party.leader);
            ListTag members = new ListTag();
            party.members.forEach(m -> members.add(NbtUtils.createUUID(m)));
            p.put("members", members);
            list.add(p);
        }
        tag.put("parties", list);
        if (shared != null) {
            tag.putUUID("shared", shared);
        }
        ListTag out = new ListTag();
        staysOut.forEach(player -> out.add(NbtUtils.createUUID(player)));
        tag.put("stays_out", out);
        CompoundTag roleTag = new CompoundTag();
        roles.forEach((player, role) -> roleTag.putString(player.toString(), role.key()));
        tag.put("roles", roleTag);
        CompoundTag nameTag = new CompoundTag();
        names.forEach((player, name) -> nameTag.putString(player.toString(), name));
        tag.put("names", nameTag);
        return tag;
    }
}
