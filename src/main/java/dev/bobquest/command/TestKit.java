package dev.bobquest.command;

import dev.bobquest.economy.Coin;
import dev.bobquest.gear.Unique;
import dev.bobquest.registry.ModBlocks;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The kit for playtesting, /bobquest kit test: the iron and mage kits to wear and hold, and the rest in named shulker
 * boxes (27 stacks at most each), so it all fits in an empty inventory. Artifacts are a kit of their own: they don't go
 * in boxes, and carrying one stops fast travel.
 */
final class TestKit {
    static final String NAME = "test";

    private TestKit() {
    }

    static List<ItemStack> stacks(ServerPlayer player) {
        List<ItemStack> stacks = new ArrayList<>(TestingCommand.rollKit(player, "iron"));
        stacks.addAll(TestingCommand.rollKit(player, "mage"));

        stacks.add(box(Items.PURPLE_SHULKER_BOX, "uniques",
                Arrays.stream(Unique.values()).map(unique -> new ItemStack(unique.item())).toList()));

        List<ItemStack> magic = new ArrayList<>(TestingCommand.rollKit(player, "wands"));
        magic.add(new ItemStack(ItemRegistry.GRAYBEARD_STAFF.get()));
        magic.add(new ItemStack(ItemRegistry.ARCANE_ESSENCE.get(), 64));
        magic.add(new ItemStack(ItemRegistry.ARCANE_INGOT.get(), 16));
        stacks.add(box(Items.BLUE_SHULKER_BOX, "magic", magic));

        List<ItemStack> town = new ArrayList<>(List.of(
                new ItemStack(ModBlocks.CHARTER_ITEM.get()),
                new ItemStack(ModBlocks.WAYSTONE_ITEM.get(), 4),
                new ItemStack(ModBlocks.EXCHANGE_ITEM.get()),
                new ItemStack(ModBlocks.BOUNTY_BOARD_ITEM.get())));
        for (Coin coin : Coin.values()) {
            town.add(new ItemStack(coin.item(), 64));
        }
        stacks.add(box(Items.YELLOW_SHULKER_BOX, "town", town));

        List<ItemStack> meals = new ArrayList<>();
        meals.add(new ItemStack(ModBlocks.COOKING_POT_ITEM.get()));
        ModBlocks.MEALS.values().forEach(meal -> meals.add(new ItemStack(meal.get(), 16)));
        stacks.add(box(Items.ORANGE_SHULKER_BOX, "meals", meals));

        stacks.add(box(Items.BROWN_SHULKER_BOX, "crafting", TestingCommand.rollKit(player, "crafter")));
        return stacks;
    }

    private static ItemStack box(Item shulker, String name, List<ItemStack> contents) {
        ItemStack box = new ItemStack(shulker);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        box.set(DataComponents.CUSTOM_NAME, Component.translatable("bobquest.kit.test." + name));
        return box;
    }
}
