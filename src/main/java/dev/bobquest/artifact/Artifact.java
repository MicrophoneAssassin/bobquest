package dev.bobquest.artifact;

import java.util.Locale;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The artifacts: things the whole server looks for and brings to the castle, where each has its own
 * pedestal. Setting one there raises its statue ({@code castle/CastleStatues}) for good. Names,
 * descriptions and the pedestals' riddles are in the lang file; textures come from
 * {@code tools/artifacts.py}.
 */
public enum Artifact implements StringRepresentable {
    DROWNED_BELL(false),
    WAYFARERS_BOOT(false),
    CINDER_HEART(false),
    GRAVEKEEPERS_LANTERN(true),
    BANDIT_KINGS_CROWN(true),
    HOLLOW_STAR(false);

    public static final Codec<Artifact> CODEC = StringRepresentable.fromEnum(Artifact::values);

    private final boolean hidden;

    private Supplier<? extends Item> item;

    Artifact(boolean hidden) {
        this.hidden = hidden;
    }

    /** Whether it's hidden in the world and does something on its pedestal. The others aren't built yet. */
    public boolean hidden() {
        return hidden;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return id();
    }

    public void bind(Supplier<? extends Item> item) {
        this.item = item;
    }

    public Item item() {
        return item.get();
    }

    public MutableComponent displayName() {
        return Component.translatable("item.bobquest." + id()).withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    /** The hint on its empty pedestal. */
    public MutableComponent riddle() {
        return Component.translatable("bobquest.artifact.riddle." + id()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
    }

    /** What it does for everyone on its pedestal ({@link ArtifactPerks}). Only for {@link #hidden} ones. */
    public MutableComponent bonus() {
        return Component.translatable("bobquest.artifact.bonus." + id()).withStyle(ChatFormatting.AQUA);
    }

    /** The artifact this stack is, or null. */
    public static Artifact of(ItemStack stack) {
        return stack.getItem() instanceof ArtifactItem a ? a.artifact() : null;
    }

    public static Artifact byId(String id) {
        for (Artifact artifact : values()) {
            if (artifact.id().equals(id)) {
                return artifact;
            }
        }
        return null;
    }
}
