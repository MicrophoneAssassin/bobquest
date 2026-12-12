package dev.bobquest.skill;

import com.mojang.serialization.Codec;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

public enum Skill implements StringRepresentable {
    // Combat
    BLADES("blades"),
    AXES("axes"),
    ARCHERY("archery"),
    DEFENSE("defense"),
    // Gathering
    MINING("mining"),
    WOODCUTTING("woodcutting"),
    FARMING("farming"),
    FISHING("fishing"),
    // Crafting
    SMITHING("smithing"),
    ENCHANTING("enchanting"),
    ALCHEMY("alchemy"),
    COOKING("cooking"),
    // Magic
    SORCERY("sorcery"),
    MENDING("mending");

    public static final Codec<Skill> CODEC = StringRepresentable.fromEnum(Skill::values);

    private final String id;

    Skill(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public Component displayName() {
        return Component.translatable("skill.bobquest." + id);
    }

    public static Skill byId(String id) {
        for (Skill skill : values()) {
            if (skill.id.equals(id)) {
                return skill;
            }
        }
        return null;
    }
}
