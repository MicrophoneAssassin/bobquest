package dev.bobquest.skill;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.serialization.Codec;

/** A player's skill XP. Saved with the player and kept on death (no death penalty). */
public class SkillData {
    public static final Codec<SkillData> CODEC = Codec.unboundedMap(Skill.CODEC, Codec.LONG)
            .xmap(SkillData::new, SkillData::asMap);

    private final EnumMap<Skill, Long> xp = new EnumMap<>(Skill.class);

    public SkillData() {
    }

    private SkillData(Map<Skill, Long> saved) {
        xp.putAll(saved);
    }

    private Map<Skill, Long> asMap() {
        return xp;
    }

    public long xp(Skill skill) {
        return xp.getOrDefault(skill, 0L);
    }

    public int level(Skill skill) {
        return SkillCurve.levelForXp(xp(skill));
    }

    public void setXp(Skill skill, long amount) {
        long clamped = Math.max(0, Math.min(SkillCurve.xpToMaster(), amount));
        if (clamped == 0) {
            xp.remove(skill);
        } else {
            xp.put(skill, clamped);
        }
    }

    public void setLevel(Skill skill, int level) {
        setXp(skill, SkillCurve.totalXpForLevel(level));
    }

    public void reset() {
        xp.clear();
    }

    /** One perk point for every 10 levels in any skill. */
    public int perkPointsEarned() {
        int points = 0;
        for (Skill skill : Skill.values()) {
            points += level(skill) / SkillCurve.LEVELS_PER_PERK_POINT;
        }
        return points;
    }

    public int totalLevel() {
        int total = 0;
        for (Skill skill : Skill.values()) {
            total += level(skill);
        }
        return total;
    }
}
