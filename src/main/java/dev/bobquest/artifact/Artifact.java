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
    DROWNED_BELL,
    WAYFARERS_BOOT,
    CINDER_HEART,
    GRAVEKEEPERS_LANTERN,
    BANDIT_KINGS_CROWN,
    HOLLOW_STAR;

    public static final Codec<Artifact> CODEC = StringRepresentable.fromEnum(Artifact::values);

    private Supplier<? extends Item> item;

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

    /** What it does for everyone on its pedestal ({@link ArtifactPerks}). */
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
