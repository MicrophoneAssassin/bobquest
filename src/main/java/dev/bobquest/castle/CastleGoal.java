package dev.bobquest.castle;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * One thing a castle stage asks for. Items and coins are handed in at the steward's table; the
 * rest count by themselves as anyone on the server does them. {@code key} names it
 * ({@code bobquest.castle.goal.<key>}), {@code icon} is shown on the screens, and
 * {@code ingredient} is only set for {@link Type#DELIVER}.
 */
public record CastleGoal(Type type, String key, Ingredient ingredient, Item icon, int count) {
    public enum Type {
        /** Items brought to the steward. */
        DELIVER,
        /** Coins paid to the steward, in copper. */
        COINS,
        /** Monsters killed by players on the castle grounds. */
        KILL,
        /** Servings cooked in any cooking pot. */
        COOK,
        /** Places discovered by any player. */
        DISCOVER,
        /** Undead killed by players anywhere. */
        UNDEAD,
        /** Skill levels gained by any player. */
        LEVEL,
        /** Gear crafted from iron or better by any player. */
        GEAR
    }

    public Component displayName() {
        return name(key);
    }

    public static Component name(String key) {
        return Component.translatable("bobquest.castle.goal." + key);
    }
}
