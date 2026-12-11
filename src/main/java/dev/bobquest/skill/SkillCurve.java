package dev.bobquest.skill;

/**
 * XP needed per level. Mastering a skill (1 to 50) takes about 200,000 XP,
 * and XP sources are tuned to about 10,000 XP per hour of focused play,
 * so mastery takes about 20 hours.
 *
 * Cost of the next level = 29 x level^1.5, rounded to the nearest 5.
 */
public final class SkillCurve {
    public static final int MAX_LEVEL = 50;
    public static final int LEVELS_PER_PERK_POINT = 10;

    private static final double K = 29.0;

    /** TOTAL_XP[level] = total XP needed to reach that level. TOTAL_XP[1] = 0. */
    private static final long[] TOTAL_XP = new long[MAX_LEVEL + 1];

    static {
        long total = 0;
        TOTAL_XP[0] = 0;
        TOTAL_XP[1] = 0;
        for (int level = 1; level < MAX_LEVEL; level++) {
            total += costOfNextLevel(level);
            TOTAL_XP[level + 1] = total;
        }
    }

    private SkillCurve() {
    }

    /** XP needed to go from {@code level} to {@code level + 1}. */
    public static long costOfNextLevel(int level) {
        if (level < 1 || level >= MAX_LEVEL) {
            return 0;
        }
        long raw = Math.round(K * Math.pow(level, 1.5));
        return Math.max(5, Math.round(raw / 5.0) * 5);
    }

    /** Total XP needed to reach {@code level}, clamped to 1..50. */
    public static long totalXpForLevel(int level) {
        int clamped = Math.max(1, Math.min(MAX_LEVEL, level));
        return TOTAL_XP[clamped];
    }

    public static long xpToMaster() {
        return TOTAL_XP[MAX_LEVEL];
    }

    public static int levelForXp(long xp) {
        int level = 1;
        while (level < MAX_LEVEL && xp >= TOTAL_XP[level + 1]) {
            level++;
        }
        return level;
    }

    /** XP earned inside the current level, for progress display. */
    public static long xpIntoLevel(long xp) {
        return xp - TOTAL_XP[levelForXp(xp)];
    }
}
