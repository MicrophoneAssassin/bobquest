package dev.bobquest.cooking;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * A player's cooking record: how many batches of each pot meal they have cooked (the most cooked
 * is their favorite), and which effects are their current meal buffs, oldest first.
 */
public class CookingData {
    public static final Codec<CookingData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT).optionalFieldOf("cooked", Map.of()).forGetter(d -> d.cooked),
            ResourceLocation.CODEC.listOf().optionalFieldOf("buffs", List.of()).forGetter(d -> List.copyOf(d.buffs))
    ).apply(instance, CookingData::new));

    private final Map<ResourceLocation, Integer> cooked = new LinkedHashMap<>();
    private final List<ResourceLocation> buffs = new ArrayList<>();

    public CookingData() {
    }

    private CookingData(Map<ResourceLocation, Integer> cooked, List<ResourceLocation> buffs) {
        this.cooked.putAll(cooked);
        this.buffs.addAll(buffs);
    }

    /** Counts a cooked batch. Returns true if it was the first of that meal. */
    public boolean countCooked(Item meal) {
        return cooked.merge(BuiltInRegistries.ITEM.getKey(meal), 1, Integer::sum) == 1;
    }

    public int timesCooked(Item meal) {
        return cooked.getOrDefault(BuiltInRegistries.ITEM.getKey(meal), 0);
    }

    /** The meal cooked most often (the first one to reach that count on a tie), or null. */
    public ResourceLocation favorite() {
        ResourceLocation best = null;
        int most = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : cooked.entrySet()) {
            if (entry.getValue() > most) {
                best = entry.getKey();
                most = entry.getValue();
            }
        }
        return best;
    }

    /** Current meal buff effects, oldest first. Changed in place by {@link Meals}. */
    List<ResourceLocation> buffs() {
        return buffs;
    }

    public void reset() {
        cooked.clear();
        buffs.clear();
    }
}
