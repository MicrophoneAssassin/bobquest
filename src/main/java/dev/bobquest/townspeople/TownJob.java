package dev.bobquest.townspeople;

import com.mojang.serialization.Codec;

import dev.bobquest.Bobquest;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/** What a townsperson does. Ids are saved, name the preset file and are the lang keys. */
public enum TownJob implements StringRepresentable {
    INNKEEPER("innkeeper", 2);

    public static final Codec<TownJob> CODEC = StringRepresentable.fromEnum(TownJob::values);

    private final String id;
    private final int townLevel;

    TownJob(String id, int townLevel) {
        this.id = id;
        this.townLevel = townLevel;
    }

    /** The town level that brings them. */
    public int townLevel() {
        return townLevel;
    }

    /** Looks and dialogue: an Easy NPC preset in our data. It only takes them from this folder. */
    public ResourceLocation preset() {
        return Bobquest.id("easy_npc/preset/townspeople/" + id + ".npc.snbt");
    }

    public Component displayName() {
        return Component.translatable("bobquest.townsperson.job." + id);
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
