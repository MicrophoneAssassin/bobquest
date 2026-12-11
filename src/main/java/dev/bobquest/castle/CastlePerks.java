package dev.bobquest.castle;

import net.minecraft.server.MinecraftServer;

/** What restored wings do for every player, wherever they are. Each number is neutral until its wing is restored. */
public final class CastlePerks {
    /** Great Hall: meal buffs last this much longer. */
    public static final double MEAL_DURATION = 1.25;
    /** Library: all skill XP is multiplied by this. */
    public static final double SKILL_XP = 1.10;
    /** Forge: each chance of better gear quality is multiplied by this. */
    public static final double GEAR_QUALITY = 1.25;
    /** Treasury: the coin exchange's daily emerald limit is multiplied by this. */
    public static final int EMERALD_LIMIT = 2;
    /** Chapel: how many blessings a player can carry at once. */
    public static final int BLESSINGS = 2;

    private CastlePerks() {
    }

    private static boolean has(MinecraftServer server, CastleWing wing) {
        return server != null && Castle.get(server).restored(wing);
    }

    public static double mealDuration(MinecraftServer server) {
        return has(server, CastleWing.HALL) ? MEAL_DURATION : 1.0;
    }

    public static double skillXp(MinecraftServer server) {
        return has(server, CastleWing.LIBRARY) ? SKILL_XP : 1.0;
    }

    public static double gearQuality(MinecraftServer server) {
        return has(server, CastleWing.FORGE) ? GEAR_QUALITY : 1.0;
    }

    public static int emeraldLimit(MinecraftServer server) {
        return has(server, CastleWing.TREASURY) ? EMERALD_LIMIT : 1;
    }

    public static int blessings(MinecraftServer server) {
        return has(server, CastleWing.CHAPEL) ? BLESSINGS : 1;
    }
}
