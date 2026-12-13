package dev.bobquest.skill;

import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.Blessings;
import dev.bobquest.castle.CastleGoal;
import dev.bobquest.castle.CastlePerks;
import dev.bobquest.castle.CastleService;

import dev.bobquest.Config;
import dev.bobquest.perk.Perks;
import dev.bobquest.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** Grants skill XP and tells the player about it. */
public final class SkillService {
    private SkillService() {
    }

    /** Capstone perks give +25% XP in their skill. */
    public static final double CAPSTONE_XP_BONUS = 1.25;

    /** Works on both sides: the client has its own player's data through sync. */
    public static SkillData data(Player player) {
        return player.getData(ModAttachments.SKILLS);
    }

    public static boolean hasPerk(Player player, String perkId) {
        return data(player).hasPerk(perkId);
    }

    /** Call after changing a player's skill data in place, so their client sees it. */
    public static void changed(ServerPlayer player) {
        player.syncData(ModAttachments.SKILLS.get());
    }

    /**
     * Gives XP after applying the server's XP multiplier.
     * Returns the XP actually added (0 at max level or when the multiplier is 0).
     */
    public static long grant(ServerPlayer player, Skill skill, double baseXp) {
        SkillData data = data(player);
        double bonus = data.hasPerk(Perks.capstone(skill).id()) ? CAPSTONE_XP_BONUS : 1.0;
        if (Blessings.has(player, Blessing.LEARNING)) {
            bonus *= Blessings.LEARNING_XP;
        }
        bonus *= CastlePerks.skillXp(player.server);
        long amount = Math.round(baseXp * bonus * Config.SKILL_XP_MULTIPLIER.get());
        if (amount <= 0) {
            return 0;
        }
        long before = data.xp(skill);
        int levelBefore = data.level(skill);
        int perksBefore = data.perkPointsEarned();
        data.setXp(skill, before + amount);
        long added = data.xp(skill) - before;
        if (added <= 0) {
            return 0;
        }

        changed(player);
        int levelAfter = data.level(skill);
        showProgress(player, skill, data, added);
        if (levelAfter > levelBefore) {
            announceLevelUp(player, skill, levelAfter, data.perkPointsEarned() - perksBefore, data.perkPointsEarned());
            CastleService.record(player.server, CastleGoal.Type.LEVEL, levelAfter - levelBefore);
        }
        return added;
    }
public static boolean grantLevel(ServerPlayer player, Skill skill) {
        SkillData data = data(player);
        
        if (data.level(skill) >= SkillCurve.MAX_LEVEL) {
            return false;
        }
        
        long currentXp = data.xp(skill);
        long newXp = currentXp + SkillCurve.costOfNextLevel(data.level(skill));
        data.setXp(skill, newXp);
        
        changed(player);
        announceLevelUp(player, skill, data.level(skill), 1, data.perkPointsEarned());
        CastleService.record(player.server, CastleGoal.Type.LEVEL, 1);
        
        return true;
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
            player.sendSystemMessage(Component.translatable("bobquest.perk_point", newPerkPoints,
                            data(player).perkPointsUnspent(), Component.keybind("key.bobquest.skills").withStyle(ChatFormatting.WHITE))
                    .withStyle(ChatFormatting.YELLOW));
        }
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75f, 1.0f);
    }

    /**
     * Spends a perk point on {@code perk} if the player can take it, tells them how it went, and
     * syncs their data. Used by the perk command and the perk tree screen.
     */
    public static SkillData.UnlockResult unlockPerk(ServerPlayer player, dev.bobquest.perk.Perk perk) {
        SkillData data = data(player);
        SkillData.UnlockResult result = data.unlock(perk);
        if (result != SkillData.UnlockResult.OK) {
            player.sendSystemMessage(Component.translatable("bobquest.unlock." + result.name().toLowerCase(java.util.Locale.ROOT),
                    perk.displayName(), perk.skill().displayName(), perk.slot().requiredLevel()).withStyle(ChatFormatting.RED));
            return result;
        }
        changed(player);
        player.playNotifySound(SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8f, 1.2f);
        player.sendSystemMessage(Component.translatable("bobquest.unlock.ok", perk.displayName(), data.perkPointsUnspent())
                .withStyle(ChatFormatting.GREEN));
        if (!perk.active()) {
            player.sendSystemMessage(Component.translatable("bobquest.command.perk_inactive").withStyle(ChatFormatting.RED));
        }
        return result;
    }
}
