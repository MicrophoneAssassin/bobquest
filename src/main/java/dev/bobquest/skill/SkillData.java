package dev.bobquest.skill;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.perk.Perk;
import dev.bobquest.perk.PerkSlot;
import dev.bobquest.perk.Perks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's skill XP and unlocked perks. Saved with the player, kept on death
 * (no death penalty), and synced to that player's client.
 */
public class SkillData {
    public static final Codec<SkillData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Skill.CODEC, Codec.LONG).optionalFieldOf("xp", Map.of()).forGetter(d -> d.xp),
            Codec.STRING.listOf().optionalFieldOf("perks", List.of()).forGetter(d -> List.copyOf(d.perks)),
            Codec.INT.optionalFieldOf("bonus_points", 0).forGetter(d -> d.bonusPoints)
    ).apply(instance, SkillData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SkillData> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public enum UnlockResult {
        OK, UNKNOWN, ALREADY_UNLOCKED, LEVEL_TOO_LOW, NOT_CONNECTED, NO_POINTS
    }

    private final EnumMap<Skill, Long> xp = new EnumMap<>(Skill.class);
    private final Set<String> perks = new LinkedHashSet<>();
    /** Perk points handed out by operators (/bobquest perk points), on top of those from levels. */
    private int bonusPoints;

    public SkillData() {
    }

    private SkillData(Map<Skill, Long> savedXp, List<String> savedPerks, int savedBonusPoints) {
        xp.putAll(savedXp);
        bonusPoints = savedBonusPoints;
        for (String id : savedPerks) {
            if (Perks.byId(id) != null) {
                perks.add(id);
            }
        }
    }

    // ---- XP and levels ----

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

    /** Wipes XP and perks. */
    public void reset() {
        xp.clear();
        perks.clear();
        bonusPoints = 0;
    }

    public int totalLevel() {
        int total = 0;
        for (Skill skill : Skill.values()) {
            total += level(skill);
        }
        return total;
    }

    // ---- Perks ----

    /** One perk point for every 10 levels in any skill, plus any an operator gave. */
    public int perkPointsEarned() {
        int points = bonusPoints;
        for (Skill skill : Skill.values()) {
            points += level(skill) / SkillCurve.LEVELS_PER_PERK_POINT;
        }
        return points;
    }

    public int bonusPoints() {
        return bonusPoints;
    }

    /** Adds (or with a negative amount takes away) operator-given perk points; never below zero. */
    public void addBonusPoints(int amount) {
        bonusPoints = Math.max(0, bonusPoints + amount);
    }

    public int perkPointsSpent() {
        return perks.size();
    }

    /** Can be below zero if an operator lowered a skill after perks were taken; shown as 0. */
    public int perkPointsUnspent() {
        return Math.max(0, perkPointsEarned() - perkPointsSpent());
    }

    public boolean hasPerk(String id) {
        return perks.contains(id);
    }

    public Set<String> unlockedPerks() {
        return Collections.unmodifiableSet(perks);
    }

    public UnlockResult canUnlock(Perk perk) {
        if (perk == null) {
            return UnlockResult.UNKNOWN;
        }
        if (perks.contains(perk.id())) {
            return UnlockResult.ALREADY_UNLOCKED;
        }
        if (level(perk.skill()) < perk.slot().requiredLevel()) {
            return UnlockResult.LEVEL_TOO_LOW;
        }
        if (!perk.slot().parents().isEmpty()) {
            boolean connected = false;
            for (PerkSlot parent : perk.slot().parents()) {
                if (perks.contains(Perks.get(perk.skill(), parent).id())) {
                    connected = true;
                    break;
                }
            }
            if (!connected) {
                return UnlockResult.NOT_CONNECTED;
            }
        }
        if (perkPointsEarned() - perkPointsSpent() <= 0) {
            return UnlockResult.NO_POINTS;
        }
        return UnlockResult.OK;
    }

    public UnlockResult unlock(Perk perk) {
        UnlockResult result = canUnlock(perk);
        if (result == UnlockResult.OK) {
            perks.add(perk.id());
        }
        return result;
    }

    /** Adds a perk without checking level, connection or points. For tests. */
    public void grantPerk(String id) {
        if (Perks.byId(id) != null) {
            perks.add(id);
        }
    }

    /** Refunds every perk point. */
    public int resetPerks() {
        int refunded = perks.size();
        perks.clear();
        return refunded;
    }
}
