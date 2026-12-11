package dev.bobquest.discovery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * One structure in the world: its dimension, its structure type and the chunk it starts in.
 * Two villages of the same kind are two places.
 */
public record Place(ResourceKey<Level> dimension, ResourceLocation structure, long startChunk) {
    public static final Codec<Place> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Place::dimension),
            ResourceLocation.CODEC.fieldOf("structure").forGetter(Place::structure),
            Codec.LONG.fieldOf("chunk").forGetter(Place::startChunk)
    ).apply(instance, Place::new));

    /** The middle of the start chunk at sea level, close enough for a map marker or a list. */
    public BlockPos approximatePos() {
        return new ChunkPos(startChunk).getMiddleBlockPosition(63);
    }

    public Component name() {
        return name(structure);
    }

    /**
     * A structure's display name: {@code place.<namespace>.<path>} from the lang file, or the
     * path in title case ("old_mill" reads "Old Mill") when there is none.
     */
    public static Component name(ResourceLocation structure) {
        return Component.translatableWithFallback("place." + structure.getNamespace() + "." + structure.getPath(),
                titleCase(structure.getPath()));
    }

    static String titleCase(String path) {
        StringBuilder out = new StringBuilder();
        for (String word : path.split("[_/]")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
