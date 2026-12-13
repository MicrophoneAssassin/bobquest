package dev.bobquest.journal.compat;

import java.util.HashMap;
import java.util.Map;

import dev.bobquest.Bobquest;
import dev.bobquest.network.RegionMapPayload;
import dev.bobquest.region.RegionBorders;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.DisplayType;
import journeymap.api.v2.client.display.PolygonOverlay;
import journeymap.api.v2.client.model.MapPolygon;
import journeymap.api.v2.client.model.ShapeProperties;
import journeymap.api.v2.client.model.TextProperties;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Client side, only touched when JourneyMap is installed: draws each region's border on its maps, shaded in
 * the color of its danger, with its name and danger on the full map. Regions stay until the player leaves
 * the server, so the map keeps the ones they have moved away from.
 */
public final class JourneyMapRegions {
    private static final int BORDER = 0xFFFFFF;

    private record Key(ResourceKey<Level> dimension, int cellX, int cellZ) {
    }

    private record Shown(RegionMapPayload.Entry region, PolygonOverlay overlay) {
    }

    private static final Map<Key, Shown> SHOWN = new HashMap<>();

    private JourneyMapRegions() {
    }

    public static void show(RegionMapPayload payload) {
        IClientAPI jm = JourneyMapMarkers.api;
        if (jm == null) {
            return;
        }
        try {
            for (RegionMapPayload.Entry region : payload.regions()) {
                Key key = new Key(payload.dimension(), region.cellX(), region.cellZ());
                Shown old = SHOWN.get(key);
                if (old != null && old.region().equals(region)) {
                    continue;
                }
                if (old != null) {
                    jm.remove(old.overlay());
                }
                PolygonOverlay overlay = overlay(payload.dimension(), region);
                jm.show(overlay);
                SHOWN.put(key, new Shown(region, overlay));
            }
        } catch (Exception | LinkageError e) {
            Bobquest.LOGGER.warn("Couldn't show regions on JourneyMap", e);
        }
    }

    /** Forgets the last server's regions. */
    public static void clear() {
        SHOWN.clear();
        IClientAPI jm = JourneyMapMarkers.api;
        if (jm != null) {
            jm.removeAll(Bobquest.MODID, DisplayType.Polygon);
        }
    }

    private static PolygonOverlay overlay(ResourceKey<Level> dimension, RegionMapPayload.Entry region) {
        int color = RegionBorders.color(region.danger()).getColor();
        ShapeProperties shape = new ShapeProperties().setStrokeColor(BORDER).setStrokeOpacity(0.6F).setStrokeWidth(1.5F)
                .setFillColor(color).setFillOpacity(0.15F);
        PolygonOverlay overlay = new PolygonOverlay(Bobquest.MODID, dimension, shape, new MapPolygon(region.outline()));
        overlay.setLabel(region.name() + "\n" + RegionBorders.danger(region.danger()).getString());
        // The minimap is too small for the names.
        overlay.setTextProperties(new TextProperties().setColor(color).setActiveUIs(Context.UI.Fullscreen));
        overlay.setDisplayOrder(0); // under the markers
        return overlay;
    }
}
