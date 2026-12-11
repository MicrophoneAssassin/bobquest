package dev.bobquest;

import net.neoforged.neoforge.common.ModConfigSpec;

// Server-tunable numbers live here so balance changes don't need a rebuild.
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue SKILL_XP_MULTIPLIER = BUILDER
            .comment("Multiplier applied to all skill XP gains.")
            .defineInRange("skillXpMultiplier", 1.0, 0.0, 100.0);

    static final ModConfigSpec SPEC = BUILDER.build();
}
