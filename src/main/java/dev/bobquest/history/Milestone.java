package dev.bobquest.history;

import java.util.Locale;

import com.mojang.serialization.Codec;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * Things the whole server, or one party, reaches together. Each is announced to everyone once (a
 * party's once per party). Within a kind they go from low to high. The text is
 * {@code bobquest.milestone.<id>}; ids are saved, so don't change them.
 */
public enum Milestone implements StringRepresentable {
    DISCOVERED_10(Kind.DISCOVERED, 10),
    DISCOVERED_25(Kind.DISCOVERED, 25),
    DISCOVERED_50(Kind.DISCOVERED, 50),
    DISCOVERED_100(Kind.DISCOVERED, 100),
    CLEARED_1(Kind.CLEARED, 1),
    CLEARED_10(Kind.CLEARED, 10),
    CLEARED_25(Kind.CLEARED, 25),
    CLEARED_50(Kind.CLEARED, 50),
    TOWN_3(Kind.TOWN, 3),
    TOWN_5(Kind.TOWN, 5),
    PARTY_CLEARED_5(Kind.PARTY_CLEARED, 5),
    PARTY_CLEARED_25(Kind.PARTY_CLEARED, 25);

    /** What is counted. */
    public enum Kind {
        /** Different places anyone on the server has discovered. */
        DISCOVERED,
        /** Clears by anyone, counting a place again each time. */
        CLEARED,
        /** The highest level any town reached. */
        TOWN,
        /** Clears by one party with at least two members there. */
        PARTY_CLEARED
    }

    public static final Codec<Milestone> CODEC = StringRepresentable.fromEnum(Milestone::values);

    private final Kind kind;
    private final int count;

    Milestone(Kind kind, int count) {
        this.kind = kind;
        this.count = count;
    }

    public Kind kind() {
        return kind;
    }

    public int count() {
        return count;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** {@code who} is the town's name or the party members' names; the other kinds don't use it. */
    public Component text(Component who) {
        return Component.translatable("bobquest.milestone." + getSerializedName(), who);
    }
}
