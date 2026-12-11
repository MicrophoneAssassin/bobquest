package dev.bobquest.journal.compat;

import java.awt.Color;

import dev.bobquest.Bobquest;
import dev.bobquest.castle.Castle;
import dev.bobquest.castle.CastleBuilds;
import dev.bobquest.castle.CastleService;
import dev.bobquest.journal.Travel;
import dev.bobquest.journal.Waystones;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import xyz.jpenilla.squaremap.api.Key;
import xyz.jpenilla.squaremap.api.MapWorld;
import xyz.jpenilla.squaremap.api.Point;
import xyz.jpenilla.squaremap.api.SimpleLayerProvider;
import xyz.jpenilla.squaremap.api.Squaremap;
import xyz.jpenilla.squaremap.api.SquaremapProvider;
import xyz.jpenilla.squaremap.api.WorldIdentifier;
import xyz.jpenilla.squaremap.api.marker.Marker;
import xyz.jpenilla.squaremap.api.marker.MarkerOptions;

/**
 * Only touched when squaremap is installed: a "Towns" layer (each town's border as a green circle, the castle in red)
 * and a "Waystones" layer on the web map. Places stay off it, since discoveries are personal.
 */
final class SquaremapLayers {
    private static final Key TOWNS = Key.of("bobquest_towns");
    private static final Key WAYSTONES = Key.of("bobquest_waystones");

    private SquaremapLayers() {
    }

    static void refresh(MinecraftServer server) {
        Squaremap api;
        try {
            api = SquaremapProvider.get();
        } catch (IllegalStateException notReady) {
            return;
        }
        try {
            for (ServerLevel level : server.getAllLevels()) {
                WorldIdentifier id = WorldIdentifier.create(level.dimension().location().getNamespace(), level.dimension().location().getPath());
                api.getWorldIfEnabled(id).ifPresent(world -> fill(server, level, world));
            }
        } catch (Exception | LinkageError e) {
            Bobquest.LOGGER.warn("Couldn't update Bobquest layers on squaremap", e);
        }
    }

    private static void fill(MinecraftServer server, ServerLevel level, MapWorld world) {
        SimpleLayerProvider towns = layer(world, TOWNS, "Towns", 10);
        SimpleLayerProvider waystones = layer(world, WAYSTONES, "Waystones", 11);
        towns.clearMarkers();
        waystones.clearMarkers();
        castle(server, level, towns);
        for (Town town : TownService.towns(server).all()) {
            if (town.dimension().equals(level.dimension())) {
                Point centre = Point.of(town.charter().getX() + 0.5, town.charter().getZ() + 0.5);
                String tip = escape(town.name()) + "<br>Level " + town.level();
                towns.addMarker(Key.of("town_" + town.id()), Marker.circle(centre, town.radius()).markerOptions(MarkerOptions.builder()
                        .strokeColor(new Color(0x40A040)).fillColor(new Color(0x60C060)).fillOpacity(0.15).hoverTooltip(tip)));
            }
        }
        for (Waystones.Waystone w : Travel.waystones(server).all()) {
            if (w.dimension().equals(level.dimension())) {
                Point at = Point.of(w.pos().getX() + 0.5, w.pos().getZ() + 0.5);
                waystones.addMarker(Key.of("waystone_" + w.id()), Marker.circle(at, 4).markerOptions(MarkerOptions.builder()
                        .strokeColor(new Color(0x3080E0)).fillColor(new Color(0x80D0FF)).fillOpacity(0.8).hoverTooltip(escape(w.name()))));
            }
        }
    }

    /** The castle in red, once someone has found it. */
    private static void castle(MinecraftServer server, ServerLevel level, SimpleLayerProvider layer) {
        Castle castle = Castle.get(server);
        if (castle.exists() && castle.found() && level.dimension() == Level.OVERWORLD) {
            BlockPos pos = castle.world(CastleBuilds.CENTER);
            layer.addMarker(Key.of("castle"), Marker.circle(Point.of(pos.getX() + 0.5, pos.getZ() + 0.5), 30).markerOptions(MarkerOptions.builder()
                    .strokeColor(new Color(0xB02020)).fillColor(new Color(0xE05050)).fillOpacity(0.3)
                    .hoverTooltip(escape(CastleService.name().getString()))));
        }
    }

    private static SimpleLayerProvider layer(MapWorld world, Key key, String label, int priority) {
        if (world.layerRegistry().hasEntry(key) && world.layerRegistry().get(key) instanceof SimpleLayerProvider existing) {
            return existing;
        }
        SimpleLayerProvider provider = SimpleLayerProvider.builder(label).showControls(true).layerPriority(priority).zIndex(priority).build();
        world.layerRegistry().register(key, provider);
        return provider;
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
