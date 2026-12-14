package dev.bobquest.journal;

import java.util.HashMap;
import java.util.Map;

import dev.bobquest.bounty.Bounties;
import dev.bobquest.bounty.BountyData;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * Markers on vanilla filled maps: while a player holds a map, it shows the places they've
 * discovered, every town (green banner), the travel points they know (light blue banner) and
 * their own pins (banners in other colors) and the places their jobs send them to (a red cross).
 * Markers are kept in the map's live data, not saved; they're refreshed once a second and
 * follow whoever holds the map. Places that have a vanilla map icon use it.
 */
public final class MapMarkers {
    /** Prefix of every decoration id we add, so we can find and replace ours. */
    public static final String PREFIX = "bobquest:";

    private MapMarkers() {
    }

    public static void update(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof MapItem) {
                MapItemSavedData data = MapItem.getSavedData(stack, player.level());
                if (data != null) {
                    mark(player, data);
                }
            }
        }
    }

    /** Replaces our markers on this map with the ones this player should see. */
    public static void mark(ServerPlayer player, MapItemSavedData data) {
        Map<String, Marker> wanted = new HashMap<>();
        if (data.dimension.equals(player.level().dimension())) {
            for (Place place : Discovery.data(player).places()) {
                if (place.dimension().equals(data.dimension)) {
                    BlockPos pos = place.approximatePos();
                    wanted.put(PREFIX + "place/" + place.structure() + "/" + place.startChunk(),
                            new Marker(icon(place.structure()), pos, place.name()));
                }
            }
            for (Town town : TownService.towns(player.server).all()) {
                if (town.dimension().equals(data.dimension)) {
                    wanted.put(PREFIX + "town/" + town.id(), new Marker(MapDecorationTypes.GREEN_BANNER, town.charter(), Component.literal(town.name())));
                }
            }
            for (TravelPoint p : Travel.known(player)) {
                if (p.dimension().equals(data.dimension) && p.kind() != TravelPoint.Kind.TOWN && p.kind() != TravelPoint.Kind.CASTLE) {
                    wanted.put(PREFIX + "point/" + p.key(), new Marker(MapDecorationTypes.LIGHT_BLUE_BANNER, p.pos(), Component.literal(p.name())));
                }
            }
            for (BountyData.Active active : Bounties.data(player).active()) {
                Place place = active.job().place().orElse(null);
                if (place != null && !active.done() && place.dimension().equals(data.dimension)) {
                    wanted.put(PREFIX + "job/" + active.job().id(), new Marker(MapDecorationTypes.RED_X, place.approximatePos(), active.job().title()));
                }
            }
            for (PagesData.Pin pin : Pages.data(player).pins()) {
                if (pin.dimension().equals(data.dimension)) {
                    wanted.put(PREFIX + "pin/" + pin.id(), new Marker(pin.color().icon(), pin.pos(), Component.literal(pin.name())));
                }
            }
        }
        for (String id : data.decorations.keySet().toArray(String[]::new)) {
            if (id.startsWith(PREFIX) && !wanted.containsKey(id)) {
                data.removeDecoration(id);
            }
        }
        wanted.forEach((id, m) -> data.addDecoration(m.type, null, id, m.pos.getX() + 0.5, m.pos.getZ() + 0.5, 180.0, m.name));
    }

    /** The vanilla map icon for a structure, or a small target mark. */
    static Holder<MapDecorationType> icon(ResourceLocation structure) {
        if (structure.equals(dev.bobquest.castle.CastleService.PLACE)) {
            return MapDecorationTypes.RED_BANNER;
        }
        if (!structure.getNamespace().equals("minecraft")) {
            return MapDecorationTypes.TARGET_POINT;
        }
        return switch (structure.getPath()) {
            case "village_plains" -> MapDecorationTypes.PLAINS_VILLAGE;
            case "village_desert" -> MapDecorationTypes.DESERT_VILLAGE;
            case "village_savanna" -> MapDecorationTypes.SAVANNA_VILLAGE;
            case "village_snowy" -> MapDecorationTypes.SNOWY_VILLAGE;
            case "village_taiga" -> MapDecorationTypes.TAIGA_VILLAGE;
            case "mansion" -> MapDecorationTypes.WOODLAND_MANSION;
            case "monument" -> MapDecorationTypes.OCEAN_MONUMENT;
            case "jungle_pyramid" -> MapDecorationTypes.JUNGLE_TEMPLE;
            case "swamp_hut" -> MapDecorationTypes.SWAMP_HUT;
            case "trial_chambers" -> MapDecorationTypes.TRIAL_CHAMBERS;
            default -> MapDecorationTypes.TARGET_POINT;
        };
    }

    private record Marker(Holder<MapDecorationType> type, BlockPos pos, Component name) {
    }
}
