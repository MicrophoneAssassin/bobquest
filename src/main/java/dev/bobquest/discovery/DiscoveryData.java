package dev.bobquest.discovery;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.Codec;

/** The places a player has discovered, in the order they found them. Kept for the map and journal. */
public class DiscoveryData {
    public static final Codec<DiscoveryData> CODEC = Place.CODEC.listOf().xmap(DiscoveryData::new, d -> List.copyOf(d.places));

    private final List<Place> places = new ArrayList<>();
    private final Set<Place> known = new HashSet<>();

    public DiscoveryData() {
    }

    private DiscoveryData(List<Place> places) {
        places.forEach(this::add);
    }

    /** Records a place. Returns true if it is new to this player. */
    public boolean add(Place place) {
        if (!known.add(place)) {
            return false;
        }
        places.add(place);
        return true;
    }

    public boolean knows(Place place) {
        return known.contains(place);
    }

    public List<Place> places() {
        return Collections.unmodifiableList(places);
    }

    public void clear() {
        places.clear();
        known.clear();
    }
}
