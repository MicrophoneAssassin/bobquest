package dev.bobquest.refill;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

/**
 * Who has had their turn at one place's loot and its unique. Everyone gets one turn each time the place
 * refills. The first rolls for a unique at the full chance, later ones at a lower chance, and whoever
 * found one here never rolls here again, so uniques can't be farmed. The owner does the saving.
 */
public final class Tries {
    /** What's left of the chance for a unique after a player's first turn at a place. */
    public static final double LATER_CHANCE = 0.5;

    private final Set<UUID> taken = new HashSet<>();
    private final Set<UUID> before = new HashSet<>();
    private final Set<UUID> lucky = new HashSet<>();

    /** Uses up the player's turn. Returns whether they still had it. */
    public boolean take(UUID player) {
        return taken.add(player);
    }

    /** What the chance for a unique is multiplied by for this player: 1, {@link #LATER_CHANCE} or 0. */
    public double chance(UUID player) {
        return lucky.contains(player) ? 0 : before.contains(player) ? LATER_CHANCE : 1;
    }

    /** The player found a unique here. */
    public void found(UUID player) {
        lucky.add(player);
    }

    /** The place refilled: everyone gets another turn. */
    public void next() {
        before.addAll(taken);
        taken.clear();
    }

    /** "rolled" is what dungeons saved before places refilled. */
    private Map<String, Set<UUID>> lists() {
        return Map.of("rolled", taken, "rolled_before", before, "found_unique", lucky);
    }

    public void save(CompoundTag tag) {
        lists().forEach((key, players) -> {
            ListTag list = new ListTag();
            players.forEach(id -> list.add(NbtUtils.createUUID(id)));
            tag.put(key, list);
        });
    }

    public void load(CompoundTag tag) {
        lists().forEach((key, players) -> {
            for (Tag id : tag.getList(key, Tag.TAG_INT_ARRAY)) {
                players.add(NbtUtils.loadUUID(id));
            }
        });
    }
}
