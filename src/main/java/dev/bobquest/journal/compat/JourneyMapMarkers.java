package dev.bobquest.journal.compat;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Place;
import dev.bobquest.journal.PagesData;
import dev.bobquest.journal.TravelPoint;
import dev.bobquest.network.BountyStatePayload;
import dev.bobquest.network.JournalPagesPayload;
import dev.bobquest.network.JournalStatePayload;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.display.DisplayType;
import journeymap.api.v2.client.display.MarkerOverlay;
import journeymap.api.v2.client.model.MapImage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * Client side, only touched when JourneyMap is installed: shows the journal on JourneyMap's
 * minimap and full map as markers (places as target points, towns as green banners, known travel
 * points as light blue banners, places to clear for a job as red crosses, the player's pins as banners in other colors). They're overlays, not saved waypoints, and are redrawn whenever
 * the server sends a new journal, new pins or new jobs.
 */
public final class JourneyMapMarkers {
    static volatile IClientAPI api;

    private JourneyMapMarkers() {
    }

    public static void refresh(JournalStatePayload state) {
        IClientAPI jm = api;
        if (jm == null) {
            return;
        }
        try {
            jm.removeAll(Bobquest.MODID, DisplayType.Marker); // the regions stay
            for (JournalStatePayload.PlaceEntry p : state.places()) {
                show(jm, "place/" + p.structure() + "/" + p.x() + "/" + p.z(), p.dimension(), new BlockPos(p.x(), 64, p.z()),
                        p.structure().equals(dev.bobquest.castle.CastleService.PLACE) ? "red_banner" : "target_point", Place.name(p.structure()).getString());
            }
            for (JournalStatePayload.TownEntry t : state.towns()) {
                show(jm, "town/" + t.id(), t.dimension(), t.pos(), "green_banner", t.name());
            }
            for (JournalStatePayload.PointEntry p : state.points()) {
                if (p.kind() != TravelPoint.Kind.TOWN && p.kind() != TravelPoint.Kind.CASTLE) {
                    show(jm, "point/" + p.key(), p.dimension(), p.pos(), "light_blue_banner", p.name());
                }
            }
            for (BountyStatePayload.Active active : BountyStatePayload.latest.active()) {
                Place place = active.job().place().orElse(null);
                if (place != null && !active.done()) {
                    show(jm, "job/" + active.job().id(), place.dimension().location(), place.approximatePos(), "red_x", active.job().title().getString());
                }
            }
            for (PagesData.Pin p : JournalPagesPayload.latest.pins()) {
                show(jm, "pin/" + p.id(), p.dimension().location(), p.pos(), p.color().getSerializedName() + "_banner", p.name());
            }
        } catch (Exception | LinkageError e) {
            Bobquest.LOGGER.warn("Couldn't show Bobquest markers on JourneyMap", e);
        }
    }

    private static void show(IClientAPI jm, String id, ResourceLocation dimension, BlockPos pos, String icon, String name) throws Exception {
        MapImage image = new MapImage(ResourceLocation.withDefaultNamespace("textures/map/decorations/" + icon + ".png"), 8, 8)
                .setDisplayWidth(12).setDisplayHeight(12).centerAnchors();
        MarkerOverlay marker = new MarkerOverlay(Bobquest.MODID, pos, image);
        marker.setDimension(ResourceKey.create(Registries.DIMENSION, dimension));
        marker.setTitle(name);
        marker.setLabel(name);
        jm.show(marker);
    }
}
