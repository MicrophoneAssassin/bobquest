package dev.bobquest.perk;

import dev.bobquest.skill.Skill;
import net.minecraft.network.chat.Component;

/**
 * One perk. {@code active} is false for perks whose effect isn't built yet:
 * they can still be taken (so paths through a tree work), but do nothing for now.
 */
public record Perk(String id, Skill skill, PerkSlot slot, boolean active) {
    public Component displayName() {
        return Component.translatable("perk.bobquest." + id);
    }

    public Component description() {
        return Component.translatable("perk.bobquest." + id + ".desc");
    }
}
