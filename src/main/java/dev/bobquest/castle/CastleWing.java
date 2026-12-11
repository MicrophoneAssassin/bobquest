package dev.bobquest.castle;

import java.util.List;

import dev.bobquest.castle.CastleGoal.Type;
import dev.bobquest.registry.ModBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.Tags;

/**
 * The castle's wings. Each is a ruin at stage 0; finishing the goals of every entry in
 * {@link #stages} restores it. Wings with no stages can't be restored yet. What a restored wing does
 * for everyone is in {@link CastlePerks}. Coins are in copper (1 silver = 9, 1 gold = 81).
 */
public enum CastleWing {
    /** The whole front: gate, gate towers, corner towers and the wall between. */
    GATEHOUSE(List.of(
            new Stage("clear",
                    new CastleGoal(Type.KILL, "squatters", Ingredient.EMPTY, Items.IRON_SWORD, 20),
                    item("torches", Ingredient.of(Items.TORCH), Items.TORCH, 32)),
            new Stage("rebuild",
                    item("stone_bricks", Ingredient.of(ItemTags.STONE_BRICKS), Items.STONE_BRICKS, 192),
                    item("logs", Ingredient.of(ItemTags.LOGS), Items.SPRUCE_LOG, 96),
                    new CastleGoal(Type.COOK, "meals", Ingredient.EMPTY, ModBlocks.COOKING_POT_ITEM.get(), 12),
                    coins(54)),
            new Stage("fit_out",
                    item("iron", Ingredient.of(Items.IRON_INGOT), Items.IRON_INGOT, 32),
                    item("wool", Ingredient.of(ItemTags.WOOL), Items.RED_WOOL, 24),
                    new CastleGoal(Type.DISCOVER, "places", Ingredient.EMPTY, Items.FILLED_MAP, 5),
                    coins(108)))),
    /** Meal buffs last longer for everyone; hearths with cooking pots. */
    HALL(List.of(
            new Stage("rebuild",
                    item("stone_bricks", Ingredient.of(ItemTags.STONE_BRICKS), Items.STONE_BRICKS, 192),
                    item("logs", Ingredient.of(ItemTags.LOGS), Items.SPRUCE_LOG, 128),
                    coins(81)),
            new Stage("fit_out",
                    item("wool", Ingredient.of(ItemTags.WOOL), Items.RED_WOOL, 32),
                    item("candles", Ingredient.of(ItemTags.CANDLES), Items.CANDLE, 12),
                    new CastleGoal(Type.COOK, "meals", Ingredient.EMPTY, ModBlocks.COOKING_POT_ITEM.get(), 24),
                    coins(135)))),
    /** Everyone can carry two blessings; altars for the common ones. */
    CHAPEL(List.of(
            new Stage("rebuild",
                    item("stone_bricks", Ingredient.of(ItemTags.STONE_BRICKS), Items.STONE_BRICKS, 160),
                    item("logs", Ingredient.of(ItemTags.LOGS), Items.SPRUCE_LOG, 64),
                    coins(81)),
            new Stage("fit_out",
                    item("glass", Ingredient.of(Tags.Items.GLASS_BLOCKS), Items.GLASS, 48),
                    item("gold", Ingredient.of(Items.GOLD_INGOT), Items.GOLD_INGOT, 16),
                    new CastleGoal(Type.UNDEAD, "undead", Ingredient.EMPTY, Items.ROTTEN_FLESH, 60),
                    coins(135)))),
    /** More skill XP for everyone; an enchanting table at full power. */
    LIBRARY(List.of(
            new Stage("rebuild",
                    item("stone_bricks", Ingredient.of(ItemTags.STONE_BRICKS), Items.STONE_BRICKS, 128),
                    item("planks", Ingredient.of(ItemTags.PLANKS), Items.SPRUCE_PLANKS, 192),
                    coins(81)),
            new Stage("fit_out",
                    item("books", Ingredient.of(Items.BOOK), Items.BOOK, 48),
                    item("lapis", Ingredient.of(Items.LAPIS_LAZULI), Items.LAPIS_LAZULI, 32),
                    new CastleGoal(Type.LEVEL, "levels", Ingredient.EMPTY, Items.EXPERIENCE_BOTTLE, 20),
                    coins(162)))),
    /** Better odds of quality gear for everyone; repairs for coins. */
    FORGE(List.of(
            new Stage("rebuild",
                    item("stone_bricks", Ingredient.of(ItemTags.STONE_BRICKS), Items.STONE_BRICKS, 96),
                    item("logs", Ingredient.of(ItemTags.LOGS), Items.SPRUCE_LOG, 64),
                    coins(81)),
            new Stage("fit_out",
                    item("iron", Ingredient.of(Items.IRON_INGOT), Items.IRON_INGOT, 64),
                    item("coal", Ingredient.of(ItemTags.COALS), Items.COAL, 64),
                    new CastleGoal(Type.GEAR, "gear", Ingredient.EMPTY, Items.IRON_CHESTPLATE, 16),
                    coins(135)))),
    /** A higher daily emerald limit for everyone; a coin exchange and the shared vault. */
    TREASURY(List.of(
            new Stage("rebuild",
                    item("stone_bricks", Ingredient.of(ItemTags.STONE_BRICKS), Items.STONE_BRICKS, 192),
                    item("iron", Ingredient.of(Items.IRON_INGOT), Items.IRON_INGOT, 32),
                    coins(162)),
            new Stage("fit_out",
                    item("gold", Ingredient.of(Items.GOLD_INGOT), Items.GOLD_INGOT, 32),
                    item("emeralds", Ingredient.of(Items.EMERALD), Items.EMERALD, 32),
                    new CastleGoal(Type.DISCOVER, "places", Ingredient.EMPTY, Items.FILLED_MAP, 8),
                    coins(324))));

    /**
     * From this gatehouse stage on, the grounds are cleared: no monsters spawn there by themselves,
     * and the other wings can be worked on.
     */
    public static final int CLEARED = 1;

    /** One step of a wing's restoration; {@code key} names it ({@code bobquest.castle.stage.<wing>.<key>}). */
    public record Stage(String key, List<CastleGoal> goals) {
        Stage(String key, CastleGoal... goals) {
            this(key, List.of(goals));
        }
    }

    private final List<Stage> stages;

    CastleWing(List<Stage> stages) {
        this.stages = stages;
    }

    private static CastleGoal item(String key, Ingredient ingredient, Item icon, int count) {
        return new CastleGoal(Type.DELIVER, key, ingredient, icon, count);
    }

    private static CastleGoal coins(int copper) {
        return new CastleGoal(Type.COINS, "coins", Ingredient.EMPTY, dev.bobquest.economy.Coin.values()[1].item(), copper);
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static CastleWing byId(String id) {
        for (CastleWing wing : values()) {
            if (wing.id().equals(id)) {
                return wing;
            }
        }
        return null;
    }

    public List<Stage> stages() {
        return stages;
    }

    /** Whether there's anything to restore yet. */
    public boolean open() {
        return !stages.isEmpty();
    }

    public Component displayName() {
        return Component.translatable("bobquest.castle.wing." + id());
    }
}
