package dev.bobquest.townspeople;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.DiscoveryData;
import dev.bobquest.discovery.Place;
import dev.bobquest.discovery.PlaceFinder;
import dev.bobquest.town.Town;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The innkeeper's tip: the nearest place round the town that the player asking hasn't discovered.
 * It stays the same until they've been there.
 */
@EventBusSubscriber(modid = Bobquest.MODID)
public final class Rumors {
    /** How far from the town places are known, in chunks. */
    static final int RANGE = 64;
    private static final int MAX_CHECKS = 80;
    private static final int MAX_LOOKS = 8;
    private static final String[] DIRECTIONS = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};

    private record Key(int town, UUID player) {
    }

    /** An empty one means nothing new was found, and holds until {@code day} is over. */
    private record Tip(Optional<Place> place, long day) {
    }

    private static final Map<Key, Tip> TIPS = new HashMap<>();

    private Rumors() {
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TIPS.clear();
    }

    /** Has the townsperson with this id answer the player. */
    static void tell(ServerPlayer player, UUID personId) {
        Townspeople.Resident resident = Townspeople.byId(player.server, personId);
        if (resident != null) {
            player.sendSystemMessage(answer(player, resident.town(), resident.person()));
        }
    }

    public static Component answer(ServerPlayer player, Town town, Townsperson person) {
        Place place = tip(player, town);
        Component name = Component.literal(person.name()).withStyle(ChatFormatting.GOLD);
        if (place == null) {
            return Component.translatable("bobquest.townsperson.places.none", name);
        }
        BlockPos to = place.approximatePos();
        double dx = to.getX() - person.home().getX();
        double dz = to.getZ() - person.home().getZ();
        long blocks = Math.max(1, Math.round(Math.sqrt(dx * dx + dz * dz) / 50)) * 50;
        return Component.translatable("bobquest.townsperson.places.one", name, place.name().copy().withStyle(ChatFormatting.YELLOW),
                blocks, Component.translatable("bobquest.direction." + direction(dx, dz)));
    }

    /** One of eight compass directions; positive z is south. */
    public static String direction(double dx, double dz) {
        double degrees = Math.toDegrees(Mth.atan2(-dx, dz));
        return DIRECTIONS[(int) Math.floorMod(Math.round(degrees / 45), 8L)];
    }

    private static Place tip(ServerPlayer player, Town town) {
        ServerLevel level = player.server.getLevel(town.dimension());
        if (level == null) {
            return null;
        }
        DiscoveryData known = Discovery.data(player);
        long day = level.getGameTime() / 24000;
        Key key = new Key(town.id(), player.getUUID());
        Tip tip = TIPS.get(key);
        if (tip == null || tip.place.map(known::knows).orElse(tip.day != day)) {
            tip = new Tip(Optional.ofNullable(PlaceFinder.find(level, new ChunkPos(town.charter()), RANGE, MAX_CHECKS, MAX_LOOKS,
                    structure -> structure.is(Discovery.DISCOVERABLE), place -> !known.knows(place), null)), day);
            TIPS.put(key, tip);
        }
        return tip.place.orElse(null);
    }

    /** For GameTests, whose world has no structures: what this town's innkeeper tells a player next. */
    public static void set(Town town, ServerPlayer player, Place place) {
        TIPS.put(new Key(town.id(), player.getUUID()), new Tip(Optional.of(place), 0));
    }
}
