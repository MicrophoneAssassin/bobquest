package dev.bobquest.economy;

import java.util.function.Supplier;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The three coins, worth 1, 9 and 81 copper. Nine of one coin craft into the next, like
 * nuggets and ingots, and back. Prices are always counted in copper.
 */
public enum Coin {
    COPPER("copper_coin", 1),
    SILVER("silver_coin", 9),
    GOLD("gold_coin", 81);

    private final String id;
    private final int value;
    private Supplier<Item> item;

    Coin(String id, int value) {
        this.id = id;
        this.value = value;
    }

    public String id() {
        return id;
    }

    /** Worth in copper. */
    public int value() {
        return value;
    }

    public Item item() {
        return item.get();
    }

    /** Called once by the item registry. */
    public void bind(Supplier<Item> item) {
        this.item = item;
    }

    /** The coin a stack is made of, or null. */
    public static Coin of(ItemStack stack) {
        for (Coin coin : values()) {
            if (stack.is(coin.item())) {
                return coin;
            }
        }
        return null;
    }
}
