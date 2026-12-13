package dev.bobquest.history;

import java.util.List;

import dev.bobquest.discovery.Place;
import dev.bobquest.town.Town;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;

/**
 * Something that happened in the world that other parts of Bobquest may want to react to. Posted on
 * NeoForge's event bus, on the server, once it has happened and been saved; none can be cancelled.
 * Listen to one of the kinds below with {@code @SubscribeEvent}, not to this class itself.
 */
public abstract class BobquestEvent extends Event {
    private final MinecraftServer server;
    private final ResourceKey<Level> dimension;
    private final List<ServerPlayer> players;

    protected BobquestEvent(MinecraftServer server, ResourceKey<Level> dimension, List<ServerPlayer> players) {
        this.server = server;
        this.dimension = dimension;
        this.players = List.copyOf(players);
    }

    public MinecraftServer server() {
        return server;
    }

    public ResourceKey<Level> dimension() {
        return dimension;
    }

    /**
     * Everyone who gets credit: the player who did it first, then the members of their party who were
     * there. Empty if nobody was. Remember players by UUID, not by these objects.
     */
    public List<ServerPlayer> players() {
        return players;
    }

    /** A player found a place that was new to them. Only they get credit: everyone discovers places for themselves. */
    public static final class PlaceDiscovered extends BobquestEvent {
        private final Place place;

        public PlaceDiscovered(ServerPlayer player, Place place) {
            super(player.server, place.dimension(), List.of(player));
            this.place = place;
        }

        public Place place() {
            return place;
        }
    }

    /** The leader of a guarded place died, whatever killed them. {@link PlaceCleared} follows. */
    public static final class LeaderKilled extends BobquestEvent {
        private final Place place;
        private final LivingEntity leader;
        private final String leaderName;

        public LeaderKilled(MinecraftServer server, Place place, LivingEntity leader, String leaderName, List<ServerPlayer> players) {
            super(server, place.dimension(), players);
            this.place = place;
            this.leader = leader;
            this.leaderName = leaderName;
        }

        public Place place() {
            return place;
        }

        public LivingEntity leader() {
            return leader;
        }

        public String leaderName() {
            return leaderName;
        }
    }

    /** A place was cleared, see {@link History#clear}. The same place can be cleared again after it was made ready. */
    public static final class PlaceCleared extends BobquestEvent {
        private final Place place;
        private final int times;

        PlaceCleared(MinecraftServer server, Place place, int times, List<ServerPlayer> players) {
            super(server, place.dimension(), players);
            this.place = place;
            this.times = times;
        }

        public Place place() {
            return place;
        }

        /** How often the place has been cleared now, so 1 the first time. */
        public int times() {
            return times;
        }
    }

    /** A town went up a level. Nobody gets credit when an operator's command did it. */
    public static final class TownLeveledUp extends BobquestEvent {
        private final Town town;
        private final int level;

        public TownLeveledUp(MinecraftServer server, Town town, List<ServerPlayer> players) {
            super(server, town.dimension(), players);
            this.town = town;
            this.level = town.level();
        }

        public Town town() {
            return town;
        }

        /** The level it reached. */
        public int level() {
            return level;
        }
    }
}
