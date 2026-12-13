package dev.bobquest;

import java.util.List;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings for this player's own game (config/bobquest-client.toml). */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue JOURNEYMAP_DEFAULTS_APPLIED = BUILDER
            .comment("Whether Bobquest has already hidden JourneyMap's minimap and moved its map key from J to M. It does this once; set to false to do it again.")
            .define("journeyMapDefaultsApplied", false);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> MOVED_KEYS = BUILDER
            .comment("Other mods' keys that Bobquest has already moved off keys it uses. It does this once for each; remove one from the list to do it again.")
            .defineListAllowEmpty("movedKeys", List.of(), () -> "", value -> value instanceof String);

    public static final ModConfigSpec.BooleanValue PARTY_COMPASS = BUILDER
            .comment("Show the party compass at the top of the screen while other party members are online.")
            .define("partyCompass", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }
}
