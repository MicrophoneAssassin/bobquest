package dev.bobquest.alchemy;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * What a player has learned about alchemy: which ingredients' effects they know, and which
 * kinds of potion they have brewed before. Kept on death and synced to its own player, whose
 * client shows known effects in tooltips.
 */
public class AlchemyData {
    public static final Codec<AlchemyData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.listOf().optionalFieldOf("known", List.of()).forGetter(d -> List.copyOf(d.known)),
            Codec.STRING.listOf().optionalFieldOf("brewed", List.of()).forGetter(d -> List.copyOf(d.brewed))
    ).apply(instance, AlchemyData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, AlchemyData> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC);

    private final Set<ResourceLocation> known = new LinkedHashSet<>();
    private final Set<String> brewed = new LinkedHashSet<>();

    public AlchemyData() {
    }

    private AlchemyData(List<ResourceLocation> known, List<String> brewed) {
        this.known.addAll(known);
        this.brewed.addAll(brewed);
    }

    public boolean knows(Item item) {
        return known.contains(BuiltInRegistries.ITEM.getKey(item));
    }

    /** Returns true if the ingredient was new to the player. */
    public boolean learn(Item item) {
        return known.add(BuiltInRegistries.ITEM.getKey(item));
    }

    public Set<ResourceLocation> known() {
        return Collections.unmodifiableSet(known);
    }

    /** Records a kind of potion as brewed. Returns true the first time. */
    public boolean firstBrew(String kind) {
        return brewed.add(kind);
    }

    public void reset() {
        known.clear();
        brewed.clear();
    }
}
