package dev.bobquest.bounty;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Place;
import dev.bobquest.discovery.PlaceFinder;
import dev.bobquest.dungeon.DungeonWarp;
import dev.bobquest.encounter.EncounterData;
import dev.bobquest.encounter.Encounters;
import dev.bobquest.history.ServerHistory;
import dev.bobquest.region.Region;
import dev.bobquest.town.TownService;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Finds a place for a region's "clear this place" job: a guarded place or big dungeon near the region's
 * middle that nobody has to have seen yet. The search ({@link PlaceFinder}) costs a
 * little, so it's limited and its answer is kept for the day.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class BountyPlaces {
    /** How far from the region's middle a place may be, in chunks. */
    static final int RANGE = 64;
    /** Spots asked whether a structure could be there, and those where that's then made sure of, which costs more. */
    private static final int MAX_CHECKS = 40;
    private static final int MAX_LOOKS = 8;

    private record Key(ResourceKey<Level> dimension, int cellX, int cellZ) {
    }

    private static final Map<Key, Optional<Place>> FOUND = new HashMap<>();
    private static long foundOn;

    private BountyPlaces() {
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        FOUND.clear();
    }

    /** The place this region's job is about on a day, or null if there is none or it has been cleared since. */
    static Place of(ServerLevel level, Region region, long day, RandomSource random) {
        if (day != foundOn) {
            FOUND.clear();
            foundOn = day;
        }
        Key key = new Key(region.dimension(), region.cellX(), region.cellZ());
        Optional<Place> found = FOUND.get(key);
        if (found == null) {
            found = Optional.ofNullable(search(level, region, random));
            FOUND.put(key, found);
        }
        return found.filter(place -> canBeCleared(level, place)).orElse(null);
    }

    /** For GameTests, whose world has no structures: this region's place for a day. Null forgets it. */
    public static void set(Region region, long day, Place place) {
        if (day != foundOn) {
            FOUND.clear();
            foundOn = day;
        }
        Key key = new Key(region.dimension(), region.cellX(), region.cellZ());
        if (place == null) {
            FOUND.remove(key);
        } else {
            FOUND.put(key, Optional.of(place));
        }
    }

    private static boolean isClearable(ResourceLocation structure) {
        return Encounters.guarding(structure) != null || DungeonWarp.isDungeon(structure);
    }

    /** Whether the place's challenge is waiting for someone: not cleared, not a ruin without room for guards, not in a claimed town. */
    private static boolean canBeCleared(ServerLevel level, Place place) {
        EncounterData.Site site = EncounterData.get(level.getServer()).site(place);
        return isClearable(place.structure())
                && !ServerHistory.get(level.getServer()).cleared(place)
                && (site == null || site.status() == EncounterData.Status.GUARDED)
                && TownService.at(level, place.approximatePos()) == null;
    }

    private static Place search(ServerLevel level, Region region, RandomSource random) {
        return PlaceFinder.find(level, new ChunkPos(region.centerX() >> 4, region.centerZ() >> 4), RANGE, MAX_CHECKS, MAX_LOOKS,
                structure -> structure.unwrapKey().map(key -> isClearable(key.location())).orElse(false),
                place -> canBeCleared(level, place), random);
    }
}
