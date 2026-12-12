package dev.bobquest.gear;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import dev.bobquest.perk.PerkSupport;
import dev.bobquest.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** Puts {@link Unique}s in players' shares of a stash. */
public final class UniqueDrops {
    /** The chance in a near stash; twice that in a middle one, three times in a far one. */
    static final double CHANCE = 0.15;
    /** How much likelier a place's own uniques are than the others. */
    static final int HOME_WEIGHT = 3;
    /** The middle of a stash's three rows. */
    public static final int SLOT = 13;

    private UniqueDrops() {
    }

    /**
     * Maybe puts a unique in a new share. {@code step} is 0 for a near stash, 1 for a middle and 2 for a far one.
     * Call it before adding the other loot, which can fill every slot.
     */
    public static void roll(Container share, ServerPlayer player, List<Unique> home, int step, RandomSource random) {
        if (PerkSupport.roll(random, CHANCE * (step + 1))) {
            Set<Unique> found = player.getData(ModAttachments.UNIQUES.get());
            Unique unique = pick(found, home, random);
            found.add(unique);
            share.setItem(SLOT, new ItemStack(unique.item()));
        }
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
