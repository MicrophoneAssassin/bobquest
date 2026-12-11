package dev.bobquest.inventory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Sorts the storage part of an open chest, barrel, ender chest or shulker box: merges partial
 * stacks, then orders them by item (registry order keeps related blocks together), then by name
 * and size. The player's own inventory is left alone.
 */
public final class ContainerSort {
    static final Comparator<ItemStack> ORDER = Comparator
            .comparingInt((ItemStack stack) -> BuiltInRegistries.ITEM.getId(stack.getItem()))
            .thenComparing(stack -> stack.getHoverName().getString())
            .thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed());

    private ContainerSort() {
    }

    /** Menus that get a sort button. */
    public static boolean sortable(AbstractContainerMenu menu) {
        return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu;
    }

    /** Sorts the player's open menu if it is the one the client asked about. */
    public static void sortOpen(ServerPlayer player, int containerId) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != containerId || !sortable(menu) || !menu.stillValid(player)
                || !menu.getCarried().isEmpty()) {
            return;
        }
        sort(menu);
    }

    /** Sorts every slot of the menu that isn't part of a player inventory. */
    public static void sort(AbstractContainerMenu menu) {
        List<Slot> slots = new ArrayList<>();
        for (Slot slot : menu.slots) {
            if (!(slot.container instanceof Inventory)) {
                slots.add(slot);
            }
        }
        List<ItemStack> items = new ArrayList<>();
        for (Slot slot : slots) {
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty()) {
                items.add(stack.copy());
            }
        }
        List<ItemStack> sorted = merge(items);
        sorted.sort(ORDER);
        for (int i = 0; i < slots.size(); i++) {
            slots.get(i).set(i < sorted.size() ? sorted.get(i) : ItemStack.EMPTY);
        }
        menu.broadcastChanges();
    }

    /** Combines stacks of the same item and components into as few full stacks as fit. */
    static List<ItemStack> merge(List<ItemStack> items) {
        List<ItemStack> merged = new ArrayList<>();
        for (ItemStack stack : items) {
            for (ItemStack into : merged) {
                if (stack.isEmpty()) {
                    break;
                }
                if (ItemStack.isSameItemSameComponents(into, stack) && into.getCount() < into.getMaxStackSize()) {
                    int moved = Math.min(stack.getCount(), into.getMaxStackSize() - into.getCount());
                    into.grow(moved);
                    stack.shrink(moved);
                }
            }
            if (!stack.isEmpty()) {
                merged.add(stack);
            }
        }
        return merged;
    }
}
