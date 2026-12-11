package dev.bobquest.castle;

import java.util.List;

import dev.bobquest.castle.CastleGoal.Type;
import dev.bobquest.registry.ModBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * The castle's wings. Each is a ruin at stage 0; finishing the goals of every entry in
 * {@link #stages} restores it. Wings with no stages can't be restored yet. Coins are in copper
 * (1 silver = 9, 1 gold = 81).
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
    HALL(List.of()),
    CHAPEL(List.of()),
    LIBRARY(List.of()),
    FORGE(List.of()),
    TREASURY(List.of());

    /** From this gatehouse stage on, the grounds are cleared and no monsters spawn there by themselves. */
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
