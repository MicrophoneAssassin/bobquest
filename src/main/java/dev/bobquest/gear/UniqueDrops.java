package dev.bobquest.gear;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import dev.bobquest.perk.PerkSupport;
import dev.bobquest.refill.Tries;
import dev.bobquest.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Who finds which {@link Unique}s, in stashes and in the main chests of big dungeons. */
public final class UniqueDrops {
    /** The chance at danger level 1; twice that at level 2, three times from level 3. */
    static final double CHANCE = 0.15;
    /** How much likelier a place's own uniques are than the others. */
    static final int HOME_WEIGHT = 3;
    /** The middle of a stash's three rows. */
    public static final int SLOT = 13;

    private UniqueDrops() {
    }

    /**
     * The unique in a player's new share of a stash, or an empty stack. {@code step} is 0 at danger level 1,
     * 1 at level 2 and 2 from level 3. {@code tries} are the place's.
     */
    public static ItemStack roll(ServerPlayer player, Tries tries, List<Unique> home, int step, RandomSource random) {
        Unique unique = find(player, tries, home, step, random);
        return unique == null ? ItemStack.EMPTY : new ItemStack(unique.item());
    }

    /**
     * A player's roll in a dungeon whose main chest they opened. Others use that chest too, so the unique goes
     * straight to the player, who is told about it.
     */
    public static void rollInDungeon(ServerPlayer player, Tries tries, List<Unique> home, int danger, RandomSource random) {
        Unique unique = find(player, tries, home, Math.clamp(danger - 1, 0, 2), random);
        if (unique != null) {
            ItemStack stack = new ItemStack(unique.item());
            player.sendSystemMessage(Component.translatable("bobquest.unique.found", stack.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
            player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 0.5f, 1.4f);
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    /** Rolls whether the player finds a unique, and which. Remembers it, so the next is another one. Null for none. */
    private static Unique find(ServerPlayer player, Tries tries, List<Unique> home, int step, RandomSource random) {
        double factor = tries.chance(player.getUUID());
        if (factor <= 0 || !PerkSupport.roll(random, CHANCE * (step + 1) * factor)) {
            return null;
        }
        Set<Unique> found = player.getData(ModAttachments.UNIQUES.get());
        Unique unique = pick(found, home, random);
        found.add(unique);
        tries.found(player.getUUID());
        return unique;
    }

    /** One the player hasn't found yet; any of them once they have found them all. */
    public static Unique pick(Set<Unique> found, List<Unique> home, RandomSource random) {
        List<Unique> left = Arrays.stream(Unique.values()).filter(unique -> !found.contains(unique)).toList();
        if (left.isEmpty()) {
            left = List.of(Unique.values());
        }
        int roll = random.nextInt(left.stream().mapToInt(unique -> weight(unique, home)).sum());
        for (Unique unique : left) {
            roll -= weight(unique, home);
            if (roll < 0) {
                return unique;
            }
        }
        return left.getLast();
    }

    private static int weight(Unique unique, List<Unique> home) {
        return home.contains(unique) ? HOME_WEIGHT : 1;
    }
}
