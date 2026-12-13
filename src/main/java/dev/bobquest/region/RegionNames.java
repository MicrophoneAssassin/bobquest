package dev.bobquest.region;

import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.Tags;

/** Region names: a word for the region and one for its land, such as "Thistle Fen". Changing a list renames regions in every world. */
final class RegionNames {
    private static final List<String> FIRST = List.of("Alder", "Amber", "Barrow", "Bramble", "Briar", "Candle", "Copper", "Crooked",
            "Crow's", "Drowsy", "Dusk", "Ember", "Fallow", "Fennel", "Foxglove", "Gilded", "Gloam", "Hallow", "Harrow", "Hollow",
            "Kettle", "Lantern", "Larkspur", "Little", "Long", "Lost", "Marrow", "Mill", "Moth", "Nettle", "Old", "Pilgrim's",
            "Quiet", "Rook's", "Rusty", "Saffron", "Silver", "Sleeping", "Thistle", "Thorn", "Tinker's", "Wandering",
            "Whistling", "Wicker", "Widow's", "Wren's");

    private record Land(TagKey<Biome> biomes, List<String> words) {
    }

    /** The first that fits the biome is used, so the more telling ones come first. */
    private static final List<Land> LANDS = List.of(
            new Land(Tags.Biomes.IS_NETHER, List.of("Furnace", "Pit", "Scar", "Cauldron", "Cinders", "Depths")),
            new Land(Tags.Biomes.IS_END, List.of("Void", "Silence", "Isles", "Edge", "Shards", "Expanse")),
            new Land(Tags.Biomes.IS_OCEAN, List.of("Sea", "Deep", "Sound", "Waters", "Tides", "Gulf")),
            new Land(Tags.Biomes.IS_MOUNTAIN, List.of("Peaks", "Heights", "Crags", "Ridge", "Summits", "Fells")),
            new Land(Tags.Biomes.IS_SWAMP, List.of("Fen", "Mire", "Marsh", "Bog", "Slough", "Bayou")),
            new Land(Tags.Biomes.IS_BADLANDS, List.of("Mesa", "Canyons", "Gulch", "Bluffs", "Badlands", "Buttes")),
            new Land(Tags.Biomes.IS_DESERT, List.of("Sands", "Dunes", "Desert", "Waste", "Flats", "Barrens")),
            new Land(Tags.Biomes.IS_SNOWY, List.of("Frost", "Snows", "Drifts", "Tundra", "Winter", "Glacier")),
            new Land(Tags.Biomes.IS_JUNGLE, List.of("Jungle", "Canopy", "Tangle", "Wilds", "Vines", "Greens")),
            new Land(Tags.Biomes.IS_SAVANNA, List.of("Savanna", "Plateau", "Grasslands", "Range", "Veld", "Steppe")),
            new Land(Tags.Biomes.IS_TAIGA, List.of("Pines", "Timberland", "Backwoods", "Spruces", "Needles", "Woods")),
            new Land(Tags.Biomes.IS_FOREST, List.of("Woods", "Forest", "Grove", "Thicket", "Weald", "Glades")));
    private static final List<String> OPEN = List.of("Vale", "Meadows", "Fields", "Downs", "Lea", "Reach");

    private RegionNames() {
    }

    static String pick(Holder<Biome> biome, RandomSource random) {
        List<String> words = LANDS.stream().filter(land -> biome.is(land.biomes())).findFirst().map(Land::words).orElse(OPEN);
        return FIRST.get(random.nextInt(FIRST.size())) + " " + words.get(random.nextInt(words.size()));
    }
}
