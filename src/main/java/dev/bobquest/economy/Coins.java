package dev.bobquest.economy;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import dev.bobquest.Config;

/** Counting, paying and handing out coins. All amounts are in copper. */
public final class Coins {
    private Coins() {
    }

    /** Copper value of a stack (0 if it isn't coins). */
    public static int value(ItemStack stack) {
        Coin coin = Coin.of(stack);
        return coin == null ? 0 : coin.value() * stack.getCount();
    }

    /** Copper value of all the coins a player carries. */
    public static int total(Player player) {
        Inventory inventory = player.getInventory();
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            total += value(inventory.getItem(slot));
        }
        return total;
    }

    /**
     * Takes {@code amount} copper from the player's coins, smallest coins first, and gives
     * back change. Returns false and takes nothing if they can't afford it.
     */
    public static boolean take(Player player, int amount) {
        if (amount <= 0) {
            return true;
        }
        if (total(player) < amount) {
            return false;
        }
        Inventory inventory = player.getInventory();
        int taken = 0;
        for (Coin coin : Coin.values()) {
            for (int slot = 0; slot < inventory.getContainerSize() && taken < amount; slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (Coin.of(stack) != coin) {
                    continue;
                }
                int needed = Math.min(stack.getCount(), ceilDiv(amount - taken, coin.value()));
                stack.shrink(needed);
                taken += needed * coin.value();
            }
        }
        give(player, taken - amount);
        inventory.setChanged();
        return true;
    }

    /** Gives {@code amount} copper as the fewest coins, dropping what doesn't fit. */
    public static void give(Player player, int amount) {
        for (ItemStack stack : stacksFor(amount)) {
            ItemHandlerHelper.giveItemToPlayer(player, stack);
        }
    }

    /** {@code amount} copper as the fewest coin stacks, largest coins first. */
    public static List<ItemStack> stacksFor(int amount) {
        List<ItemStack> stacks = new ArrayList<>();
        Coin[] coins = Coin.values();
        for (int i = coins.length - 1; i >= 0 && amount > 0; i--) {
            Coin coin = coins[i];
            int count = amount / coin.value();
            amount -= count * coin.value();
            while (count > 0) {
                int size = Math.min(count, coin.item().getDefaultMaxStackSize());
                stacks.add(new ItemStack(coin.item(), size));
                count -= size;
            }
        }
        return stacks;
    }

    /**
     * How much richer loot is at a spot: 1 at world spawn, rising by 1 every
     * {@code coinDistanceStep} blocks out, up to {@code coinDistanceMax}.
     */
    public static double distanceFactor(ServerLevel level, BlockPos pos) {
        BlockPos spawn = level.getSharedSpawnPos();
        double distance = Math.sqrt(Math.pow(pos.getX() - spawn.getX(), 2) + Math.pow(pos.getZ() - spawn.getZ(), 2));
        return Math.min(Config.COIN_DISTANCE_MAX.get(), 1.0 + distance / Config.COIN_DISTANCE_STEP.get());
    }

    /** Copper as gold, silver and copper coins, e.g. "2g 6s 3c". */
    public static String describe(int amount) {
        int gold = amount / 81;
        int silver = amount % 81 / 9;
        int copper = amount % 9;
        StringBuilder s = new StringBuilder();
        if (gold > 0) {
            s.append(gold).append("g ");
        }
        if (silver > 0) {
            s.append(silver).append("s ");
        }
        if (copper > 0 || s.isEmpty()) {
            s.append(copper).append("c");
        }
        return s.toString().trim();
    }

    private static int ceilDiv(int a, int b) {
        return (a + b - 1) / b;
    }
}
