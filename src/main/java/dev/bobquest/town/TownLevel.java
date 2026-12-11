package dev.bobquest.town;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * The five town levels: how far the border reaches and the project that raises a town to that
 * level. Level 1 is the claim itself, so it has no project. Coins are in copper (1 silver = 9).
 */
public enum TownLevel {
    CLAIMED(48, 0),
    LEVEL_2(64, 18,
            need("logs", Ingredient.of(ItemTags.LOGS), Items.OAK_LOG, 64),
            need("cobblestone", Ingredient.of(Items.COBBLESTONE), Items.COBBLESTONE, 64),
            need("torches", Ingredient.of(Items.TORCH), Items.TORCH, 16)),
    LEVEL_3(80, 54,
            need("iron", Ingredient.of(Items.IRON_INGOT), Items.IRON_INGOT, 24),
            need("bread", Ingredient.of(Items.BREAD), Items.BREAD, 32),
            need("stone_bricks", Ingredient.of(Items.STONE_BRICKS), Items.STONE_BRICKS, 64)),
    LEVEL_4(96, 135,
            need("ender_pearls", Ingredient.of(Items.ENDER_PEARL), Items.ENDER_PEARL, 8),
            need("gold", Ingredient.of(Items.GOLD_INGOT), Items.GOLD_INGOT, 16),
            need("lanterns", Ingredient.of(Items.LANTERN), Items.LANTERN, 16)),
    LEVEL_5(128, 243,
            need("diamonds", Ingredient.of(Items.DIAMOND), Items.DIAMOND, 8),
            need("emeralds", Ingredient.of(Items.EMERALD), Items.EMERALD, 16),
            need("hay", Ingredient.of(Items.HAY_BLOCK), Items.HAY_BLOCK, 32));

    /** Level numbers that unlock each upgrade. */
    public static final int CHEST = 2;
    public static final int FAST_CROPS = 2;
    public static final int GOLEMS = 3;
    public static final int HEALING = 3;
    /** The charter becomes a fast travel point (see {@link dev.bobquest.journal.Travel}). */
    public static final int WAYPOINT = 3;
    public static final int GUARDS = 5;
    public static final int TRADE_DISCOUNT = 5;
    /** The biggest border any town can reach. */
    public static final int MAX_RADIUS = 128;

    /** One line of a project: {@code count} of anything matching {@code ingredient}; {@code icon} is shown on the screen. */
    public record Need(String key, Ingredient ingredient, Item icon, int count) {
        public Component displayName() {
            return Component.translatable("bobquest.town.need." + key);
        }

        public ItemStack iconStack() {
            return new ItemStack(icon);
        }
    }

    private final int radius;
    private final int coins;
    private final List<Need> needs;

    TownLevel(int radius, int coins, Need... needs) {
        this.radius = radius;
        this.coins = coins;
        this.needs = List.of(needs);
    }

    private static Need need(String key, Ingredient ingredient, Item icon, int count) {
        return new Need(key, ingredient, icon, count);
    }

    /** 1 to 5. */
    public int number() {
        return ordinal() + 1;
    }

    public int radius() {
        return radius;
    }

    /** Copper this level's project asks for. */
    public int coins() {
        return coins;
    }

    public List<Need> needs() {
        return needs;
    }

    public static int max() {
        return values().length;
    }

    /** Level by number, clamped to 1..5. */
    public static TownLevel of(int number) {
        return values()[Math.max(1, Math.min(max(), number)) - 1];
    }

    /** The level after this one, or null at the top. */
    public TownLevel next() {
        return number() < max() ? values()[ordinal() + 1] : null;
    }

    /** Iron golems the town keeps: two at level 3, four at level 5. */
    public int golems() {
        return number() >= GUARDS ? 4 : number() >= GOLEMS ? 2 : 0;
    }
}
