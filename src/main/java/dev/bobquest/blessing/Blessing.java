package dev.bobquest.blessing;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Locale;

/**
 * Shrine blessings. A player carries one (two once the castle's chapel is restored); praying at a
 * shrine replaces it, and it lasts until they die. Each is a mob effect ({@code bobquest:<id>_blessing}) with no cure, so milk and
 * totems leave it alone. The three {@link #atSpawn} blessings have shrines by the starter tavern;
 * the rest are found at wild and town shrines, the {@link #rare} ones only far from spawn.
 */
public enum Blessing implements StringRepresentable {
    STONE(0x8A8A8A, true, 0),
    NIGHT(0x2F3A8F, false, 3),
    FORTUNE(0xE8C547, false, 1),
    WARD(0xC0C8D0, true, 0),
    WIND(0xBFEFFF, false, 3),
    HUNT(0xA83232, false, 3),
    LEARNING(0x3C5BD6, false, 1),
    HEARTH(0xE07B39, true, 0);

    public static final Codec<Blessing> CODEC = StringRepresentable.fromEnum(Blessing::values);

    private final int color;
    private final boolean atSpawn;
    private final int wildWeight;
    private DeferredHolder<MobEffect, BlessingEffect> effect;

    Blessing(int color, boolean atSpawn, int wildWeight) {
        this.color = color;
        this.atSpawn = atSpawn;
        this.wildWeight = wildWeight;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return id();
    }

    public int color() {
        return color;
    }

    /** Whether this blessing's shrine stands by the starter tavern (and never in the wild). */
    public boolean atSpawn() {
        return atSpawn;
    }

    /** Found only far from spawn ({@link Blessings#RARE_DISTANCE}), and less often. */
    public boolean rare() {
        return wildWeight == 1;
    }

    /** What it does, in a few words. */
    public Component summary() {
        return Component.translatable("bobquest.blessing." + id());
    }

    public Component title() {
        return Component.translatable("effect.bobquest." + id() + "_blessing");
    }

    public Holder<MobEffect> effect() {
        return effect;
    }

    void bind(DeferredHolder<MobEffect, BlessingEffect> effect) {
        this.effect = effect;
    }

    /** The effect's blessing, or null if it isn't one. */
    public static Blessing of(Holder<MobEffect> effect) {
        for (Blessing b : values()) {
            if (b.effect != null && b.effect.is(effect)) {
                return b;
            }
        }
        return null;
    }

    /** A blessing for a shrine found in the world: never a spawn one; the rare ones only if {@code allowRare}. */
    public static Blessing wild(RandomSource random, boolean allowRare) {
        int total = 0;
        for (Blessing b : values()) {
            total += weight(b, allowRare);
        }
        int roll = random.nextInt(total);
        for (Blessing b : values()) {
            roll -= weight(b, allowRare);
            if (roll < 0) {
                return b;
            }
        }
        return NIGHT;
    }

    private static int weight(Blessing b, boolean allowRare) {
        return b.rare() && !allowRare ? 0 : b.wildWeight;
    }
}
