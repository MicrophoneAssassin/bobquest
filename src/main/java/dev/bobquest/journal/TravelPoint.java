package dev.bobquest.journal;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Somewhere players can fast travel from and to: the starter tavern's waystone, a waystone a
 * player placed, the charter of a town at {@link dev.bobquest.town.TownLevel#WAYPOINT}, or the
 * waystone at the castle's restored gatehouse ({@link #CASTLE_KEY}).
 * {@code key} is "w&lt;id&gt;" for waystones and "t&lt;id&gt;" for towns.
 */
public record TravelPoint(String key, String name, Kind kind, ResourceKey<Level> dimension, BlockPos pos) {
    public static final String CASTLE_KEY = "castle";

    public enum Kind {
        TAVERN, WAYSTONE, TOWN, CASTLE
    }

    public static String waystoneKey(int id) {
        return "w" + id;
    }

    public static String townKey(int id) {
        return "t" + id;
    }
}
