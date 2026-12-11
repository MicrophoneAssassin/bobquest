package dev.bobquest.skill;

import dev.bobquest.Config;
import dev.bobquest.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Grants skill XP and tells the player about it. */
public final class SkillService {
    private SkillService() {
    }

    public static SkillData data(ServerPlayer player) {
        return player.getData(ModAttachments.SKILLS);
    }

    /**
     * Gives XP after applying the server's XP multiplier.
     * Returns the XP actually added (0 at max level or when the multiplier is 0).
     */
    public static long grant(ServerPlayer player, Skill skill, double baseXp) {
        long amount = Math.round(baseXp * Config.SKILL_XP_MULTIPLIER.get());
        if (amount <= 0) {
            return 0;
        }
        SkillData data = data(player);
        long before = data.xp(skill);
        int levelBefore = data.level(skill);
        int perksBefore = data.perkPointsEarned();
        data.setXp(skill, before + amount);
        long added = data.xp(skill) - before;
        if (added <= 0) {
            return 0;
        }

        int levelAfter = data.level(skill);
        showProgress(player, skill, data, added);
        if (levelAfter > levelBefore) {
            announceLevelUp(player, skill, levelAfter, data.perkPointsEarned() - perksBefore, data.perkPointsEarned());
        }
        return added;
    }

    private static void showProgress(ServerPlayer player, Skill skill, SkillData data, long added) {
        int level = data.level(skill);
        Component bar;
        if (level >= SkillCurve.MAX_LEVEL) {
            bar = Component.translatable("bobquest.xp.gain_max", added, skill.displayName());
        } else {
            long into = SkillCurve.xpIntoLevel(data.xp(skill));
            long needed = SkillCurve.costOfNextLevel(level);
            bar = Component.translatable("bobquest.xp.gain", added, skill.displayName(), level, into, needed);
        }
        player.displayClientMessage(bar.copy().withStyle(ChatFormatting.AQUA), true);
    }

    private static void announceLevelUp(ServerPlayer player, Skill skill, int level, int newPerkPoints, int totalPerkPoints) {
        player.sendSystemMessage(Component.translatable("bobquest.level_up", skill.displayName(), level)
                .withStyle(ChatFormatting.GOLD));
        if (newPerkPoints > 0) {
            player.sendSystemMessage(Component.translatable("bobquest.perk_point", newPerkPoints, totalPerkPoints)
                    .withStyle(ChatFormatting.YELLOW));
        }
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75f, 1.0f);
    }
}
