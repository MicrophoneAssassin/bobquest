package dev.bobquest.party;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/**
 * The role a player plays in their party. Each player picks one, any number of players can pick
 * the same one, and its buff applies while the party has another member online (see {@link PartyBuffs}).
 */
public enum PartyRole {
    /** +2 hearts and some knockback resistance. */
    GUARDIAN(0xFF5080E0),
    /** +10% damage to mobs, melee and ranged. */
    STRIKER(0xFFE05040),
    /** +10% walking speed and 3 more blocks of safe falling. */
    SCOUT(0xFF60C060),
    /** Heals party members near them (and themself) half a heart every 5 seconds. */
    MEDIC(0xFFF0E070),
    /** Breaks blocks 15% faster. */
    PROSPECTOR(0xFFC08040);

    private final int color;

    PartyRole(int color) {
        this.color = color;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component displayName() {
        return Component.translatable("bobquest.role." + key());
    }

    public Component description() {
        return Component.translatable("bobquest.role." + key() + ".desc");
    }

    /** ARGB color for the party screen. */
    public int color() {
        return color;
    }

    public static PartyRole byKey(String key) {
        for (PartyRole role : values()) {
            if (role.key().equals(key)) {
                return role;
            }
        }
        return null;
    }
}
