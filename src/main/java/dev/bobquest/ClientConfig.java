package dev.bobquest;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings for this player's own game (config/bobquest-client.toml). */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue JOURNEYMAP_DEFAULTS_APPLIED = BUILDER
            .comment("Whether Bobquest has already hidden JourneyMap's minimap and moved its map key from J to M. It does this once; set to false to do it again.")
            .define("journeyMapDefaultsApplied", false);

    public static final ModConfigSpec.BooleanValue PARTY_COMPASS = BUILDER
            .comment("Show the party compass at the top of the screen while other party members are online.")
            .define("partyCompass", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }
}
