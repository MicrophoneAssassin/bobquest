package dev.bobquest.perk;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import dev.bobquest.skill.Skill;

/** Lookups over {@link PerkList}. */
public final class Perks {
    private static final Map<String, Perk> BY_ID = new HashMap<>();
    private static final Map<Skill, Map<PerkSlot, Perk>> BY_SKILL = new EnumMap<>(Skill.class);

    static {
        for (Perk perk : PerkList.ALL) {
            if (BY_ID.put(perk.id(), perk) != null) {
                throw new IllegalStateException("Duplicate perk id " + perk.id());
            }
            BY_SKILL.computeIfAbsent(perk.skill(), s -> new EnumMap<>(PerkSlot.class)).put(perk.slot(), perk);
        }
        for (Skill skill : Skill.values()) {
            Map<PerkSlot, Perk> tree = BY_SKILL.get(skill);
            if (tree == null || tree.size() != PerkSlot.values().length) {
                throw new IllegalStateException("Perk tree for " + skill.id() + " must have 9 perks");
            }
        }
    }

    private Perks() {
    }

    public static Perk byId(String id) {
        return BY_ID.get(id);
    }

    public static Perk get(Skill skill, PerkSlot slot) {
        return BY_SKILL.get(skill).get(slot);
    }

    public static Perk capstone(Skill skill) {
        return get(skill, PerkSlot.CAP);
    }

    public static Iterable<Perk> all() {
        return PerkList.ALL;
    }
}
