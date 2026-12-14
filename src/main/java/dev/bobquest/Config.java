package dev.bobquest;

import net.neoforged.neoforge.common.ModConfigSpec;

// Server-tunable numbers live here so balance changes don't need a rebuild.
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue SKILL_XP_MULTIPLIER = BUILDER
            .comment("Multiplier applied to all skill XP gains.")
            .defineInRange("skillXpMultiplier", 1.0, 0.0, 100.0);

    public static final ModConfigSpec.IntValue EMERALD_SELL_COPPER = BUILDER
            .comment("Copper coins a coin exchange pays for one emerald.")
            .defineInRange("emeraldSellCopper", 3, 0, 10000);

    public static final ModConfigSpec.IntValue EMERALD_BUY_COPPER = BUILDER
            .comment("Copper coins a coin exchange charges for one emerald.")
            .defineInRange("emeraldBuyCopper", 9, 1, 10000);

    public static final ModConfigSpec.IntValue EMERALDS_PER_DAY = BUILDER
            .comment("Emeralds each player may sell at coin exchanges per in-game day.")
            .defineInRange("emeraldsPerDay", 16, 0, 10000);

    public static final ModConfigSpec.IntValue BOUNTIES_PER_DAY = BUILDER
            .comment("Bounty board jobs each player can be paid for per in-game day.")
            .defineInRange("bountiesPerDay", 5, 0, 1000);

    public static final ModConfigSpec.DoubleValue MOB_COIN_CHANCE = BUILDER
            .comment("Chance that a hostile mob killed by a player drops coins. Spawner mobs never do.")
            .defineInRange("mobCoinChance", 0.3, 0.0, 1.0);

    public static final ModConfigSpec.IntValue DANGER_DISTANCE_STEP = BUILDER
            .comment("A region's danger level goes up by 1 for every this many blocks between its center and world spawn.")
            .defineInRange("dangerDistanceStep", 1000, 1, 1000000);

    public static final ModConfigSpec.IntValue DANGER_MAX = BUILDER
            .comment("The highest danger level. Coins are multiplied by the danger level, and guarded places get harder and richer with it.")
            .defineInRange("dangerMax", 4, 1, 100);

    public static final ModConfigSpec.IntValue REFILL_DAYS = BUILDER
            .comment("In-game days of server time (20 minutes each) until a cleared guarded place or big dungeon refills, once nobody is in it. 0 means never.")
            .defineInRange("refillDays", 7, 0, 10000);

    public static final ModConfigSpec.BooleanValue STARTER_TAVERN = BUILDER
            .comment("Build a starter tavern at spawn when a new world is created, and start new players inside it.")
            .define("starterTavern", true);

    public static final ModConfigSpec.BooleanValue CASTLE = BUILDER
            .comment("Build the ruined castle 500 to 1000 blocks from spawn when a new world is created. Operators can place one later with /bobquest castle place.")
            .define("castle", true);

    public static final ModConfigSpec.BooleanValue AUTO_JOIN_PARTY = BUILDER
            .comment("Put players in the server's shared party when they log in, unless they're in a party or have left one.")
            .define("autoJoinParty", true);

    public static final ModConfigSpec.BooleanValue STARTER_MAGIC = BUILDER
            .comment("Give every player a Mage's Pack (a spellbook with three spells and a Fire Wand) once, the first time they log in.")
            .define("starterMagic", true);

    static final ModConfigSpec SPEC = BUILDER.build();
}
