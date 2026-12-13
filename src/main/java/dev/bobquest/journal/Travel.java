package dev.bobquest.journal;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.bobquest.artifact.ArtifactCarrying;
import dev.bobquest.castle.Castle;
import dev.bobquest.castle.CastleBuilds;
import dev.bobquest.castle.CastleWing;
import dev.bobquest.party.Parties;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownLevel;
import dev.bobquest.town.TownService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * Fast travel between travel points (the tavern's waystone, placed waystones, and level 3+ town
 * charters). Trips are free and go from the point you stand at to any point you know: one you've
 * visited on foot, one a party member has visited, or the tavern's or castle's, which everyone knows.
 * Nobody travels while carrying an artifact.
 */
public final class Travel {
    /** How close to a point you must stand to travel from it. */
    public static final double USE_RANGE = 8.0;
    /** How close you must come to a point to learn it. */
    public static final double VISIT_RANGE = 6.0;

    private Travel() {
    }

    public static Waystones waystones(MinecraftServer server) {
        return Waystones.get(server);
    }

    /** Every travel point on the server: waystones first, then towns that have their waypoint, then the restored castle gate. */
    public static List<TravelPoint> points(MinecraftServer server) {
        List<TravelPoint> points = new ArrayList<>();
        for (Waystones.Waystone w : waystones(server).all()) {
            points.add(new TravelPoint(w.key(), w.name(), w.tavern() ? TravelPoint.Kind.TAVERN : TravelPoint.Kind.WAYSTONE, w.dimension(), w.pos()));
        }
        for (Town town : TownService.towns(server).all()) {
            if (town.has(TownLevel.WAYPOINT)) {
                points.add(new TravelPoint(TravelPoint.townKey(town.id()), town.name(), TravelPoint.Kind.TOWN, town.dimension(), town.charter()));
            }
        }
        Castle castle = Castle.get(server);
        if (castle.exists() && castle.restored(CastleWing.GATEHOUSE)) {
            points.add(new TravelPoint(TravelPoint.CASTLE_KEY, Component.translatable("place.bobquest.castle").getString(),
                    TravelPoint.Kind.CASTLE, Level.OVERWORLD, castle.world(CastleBuilds.WAYSTONE)));
        }
        return points;
    }

    public static TravelPoint point(MinecraftServer server, String key) {
        for (TravelPoint p : points(server)) {
            if (p.key().equals(key)) {
                return p;
            }
        }
        return null;
    }

    /** Whether this player may travel to the point: the tavern or the castle, their own visit, or a party member's. */
    public static boolean knows(MinecraftServer server, UUID player, TravelPoint point) {
        if (point.kind() == TravelPoint.Kind.TAVERN || point.kind() == TravelPoint.Kind.CASTLE) {
            return true;
        }
        Waystones data = waystones(server);
        if (data.visited(point.key(), player)) {
            return true;
        }
        Parties.Party party = Parties.get(server).partyOf(player);
        if (party != null) {
            for (UUID member : party.members()) {
                if (data.visited(point.key(), member)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The points this player knows. */
    public static List<TravelPoint> known(ServerPlayer player) {
        List<TravelPoint> out = new ArrayList<>();
        for (TravelPoint p : points(player.server)) {
            if (knows(player.server, player.getUUID(), p)) {
                out.add(p);
            }
        }
        return out;
    }

    /** The closest point within {@code range} of the player, or null. */
    public static TravelPoint near(ServerPlayer player, double range) {
        TravelPoint best = null;
        double bestDist = range * range;
        for (TravelPoint p : points(player.server)) {
            if (p.dimension().equals(player.level().dimension())) {
                double d = player.distanceToSqr(p.pos().getCenter());
                if (d <= bestDist) {
                    best = p;
                    bestDist = d;
                }
            }
        }
        return best;
    }

    /** Learns the point the player stands by, if any. Returns true if it was new to them. */
    public static boolean visit(ServerPlayer player) {
        TravelPoint p = near(player, VISIT_RANGE);
        if (p == null || !waystones(player.server).visit(p.key(), player.getUUID())) {
            return false;
        }
        if (p.kind() != TravelPoint.Kind.TAVERN && p.kind() != TravelPoint.Kind.CASTLE) {
            player.displayClientMessage(Component.translatable("bobquest.travel.found",
                    Component.literal(p.name()).withStyle(ChatFormatting.AQUA)), true);
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.MASTER, 1.0f, 1.0f);
        }
        Journal.sync(player);
        return true;
    }

    /** Travels from the point the player stands at to {@code toKey}. Returns whether they went. */
    public static boolean travel(ServerPlayer player, String toKey) {
        TravelPoint from = near(player, USE_RANGE);
        TravelPoint to = point(player.server, toKey);
        if (from == null) {
            player.displayClientMessage(Component.translatable("bobquest.travel.not_at_point").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (to == null || to.key().equals(from.key()) || !knows(player.server, player.getUUID(), to)) {
            return false;
        }
        if (ArtifactCarrying.refuseTravel(player)) {
            return false;
        }
        ServerLevel level = player.server.getLevel(to.dimension());
        if (level == null) {
            return false;
        }
        waystones(player.server).visit(from.key(), player.getUUID());
        BlockPos spot = standingSpot(level, to.pos());
        teleport(player, level, spot);
        player.displayClientMessage(Component.translatable("bobquest.travel.arrived", Component.literal(to.name()).withStyle(ChatFormatting.GOLD)), true);
        return true;
    }

    /** Puts the player on the spot, with the travel sound at both ends. */
    public static void teleport(ServerPlayer player, ServerLevel level, BlockPos spot) {
        player.stopRiding();
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.0f);
        player.teleportTo(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.fallDistance = 0;
        level.playSound(null, spot, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.0f);
    }

    /** A spot next to the point with room to stand, or the top of it if there is none. */
    public static BlockPos standingSpot(ServerLevel level, BlockPos point) {
        level.getChunk(point);
        for (int r = 1; r <= 3; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = 1; dy >= -2; dy--) {
                        BlockPos feet = point.offset(dx, dy, dz);
                        if (level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                                && level.getFluidState(feet).isEmpty()) {
                            return feet;
                        }
                    }
                }
            }
        }
        return point.above();
    }

    // ---- Waystones ----

    /** Registers a placed waystone; the placer has visited it. An empty name becomes "Waystone". */
    public static Waystones.Waystone place(ServerPlayer player, BlockPos pos, String name) {
        String clean = TownService.clean(name, Waystones.MAX_NAME);
        Waystones.Waystone w = waystones(player.server).add(clean.isEmpty() ? Component.translatable("bobquest.waystone.default_name").getString() : clean,
                player.level().dimension(), pos, player.getUUID(), false);
        waystones(player.server).visit(w.key(), player.getUUID());
        changed(player.server);
        return w;
    }

    /** Registers the tavern's waystone, which only operators can break and everyone knows. */
    public static Waystones.Waystone placeTavern(ServerLevel level, BlockPos pos, String name) {
        Waystones.Waystone w = waystones(level.getServer()).add(name, level.dimension(), pos, null, true);
        changed(level.getServer());
        return w;
    }

    /** The waystone block at this spot was removed. */
    public static void removed(ServerLevel level, BlockPos pos) {
        Waystones data = waystones(level.getServer());
        Waystones.Waystone w = data.at(level.dimension(), pos);
        if (w != null) {
            data.remove(w);
            changed(level.getServer());
        }
    }

    /** The owner or an operator; only operators for the tavern's. */
    public static boolean canManage(ServerPlayer player, Waystones.Waystone w) {
        return player.hasPermissions(2) || (w.owner() != null && w.owner().equals(player.getUUID()));
    }

    public static boolean rename(ServerPlayer player, Waystones.Waystone w, String name) {
        String clean = TownService.clean(name, Waystones.MAX_NAME);
        if (clean.isEmpty() || !canManage(player, w)) {
            return false;
        }
        waystones(player.server).rename(w, clean);
        changed(player.server);
        return true;
    }

    /** A town was disbanded: forget who visited its waypoint. */
    public static void townGone(MinecraftServer server, int townId) {
        waystones(server).forget(TravelPoint.townKey(townId));
    }

    /** Travel points or towns changed: re-send journals and update web maps. */
    public static void changed(MinecraftServer server) {
        Journal.syncAll(server);
        dev.bobquest.journal.compat.WebMaps.refresh(server);
    }
}
