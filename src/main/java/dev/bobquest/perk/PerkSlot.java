package dev.bobquest.perk;

import java.util.List;

/**
 * The nine positions in every perk tree (the simplified web). A perk needs its
 * skill level and ANY ONE of its parents. See tools/perks.py for the diagram.
 */
public enum PerkSlot {
    ROOT(0, 0),
    A1(10, 1),
    B1(10, 1),
    A2(20, 2),
    MID(20, 2),
    B2(20, 2),
    A3(30, 3),
    B3(30, 3),
    CAP(50, 4);

    private final int requiredLevel;
    private final int row;

    PerkSlot(int requiredLevel, int row) {
        this.requiredLevel = requiredLevel;
        this.row = row;
    }

    public int requiredLevel() {
        return requiredLevel;
    }

    public int row() {
        return row;
    }

    public List<PerkSlot> parents() {
        return switch (this) {
            case ROOT -> List.of();
            case A1, B1 -> List.of(ROOT);
            case A2 -> List.of(A1);
            case MID -> List.of(A1, B1);
            case B2 -> List.of(B1);
            case A3 -> List.of(A2, MID);
            case B3 -> List.of(MID, B2);
            case CAP -> List.of(A3, B3);
        };
    }
}
