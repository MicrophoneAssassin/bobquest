package dev.bobquest.test;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.journal.MapMarkers;
import dev.bobquest.journal.Pages;
import dev.bobquest.journal.PagesData;
import dev.bobquest.journal.PinColor;
import dev.bobquest.journal.Travel;
import dev.bobquest.journal.TravelPoint;
import dev.bobquest.journal.Waystones;
import dev.bobquest.network.JournalPagesPayload;
import dev.bobquest.network.JournalStatePayload;
import dev.bobquest.party.PartyService;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownLevel;
import dev.bobquest.town.TownService;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Waystones, fast travel, the journal's contents and map markers. Each test runs in its own batch
 * and takes down the waystones it set (the test world is saved between runs).
 */
// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class JournalTests {
    private static final BlockPos SPOT = new BlockPos(2, 1, 2);

    @GameTest(template = "empty", batch = "journal_waystone")
    public static void waystonesRegisterAndOnlyTheOwnerManages(GameTestHelper helper) {
        ServerPlayer owner = ClaimTests.player(helper);
        ServerPlayer other = ClaimTests.player(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        Waystones.Waystone w = waystone(helper, owner, pos, "Home");
        TravelPoint point = Travel.point(helper.getLevel().getServer(), w.key());
        helper.assertTrue(point != null && point.name().equals("Home"), "the waystone is a travel point");
        helper.assertTrue(Travel.knows(helper.getLevel().getServer(), owner.getUUID(), point), "the placer has visited it");
        helper.assertTrue(Travel.canManage(owner, w), "the owner manages it");
        if (!other.hasPermissions(2)) {
            helper.assertFalse(Travel.canManage(other, w), "others don't");
            helper.assertFalse(Travel.rename(other, w, "Mine"), "others can't rename it");
        }
        helper.assertTrue(Travel.rename(owner, w, "  Hearth  "), "the owner renames it");
        helper.assertValueEqual(w.name(), "Hearth", "renamed and trimmed");
        helper.getLevel().removeBlock(pos, false);
        helper.assertTrue(Travel.point(helper.getLevel().getServer(), w.key()) == null, "breaking it removes the point");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "journal_visit")
    public static void visitingAndPartiesShareTravelPoints(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerPlayer builder = ClaimTests.player(helper);
        ServerPlayer walker = ClaimTests.player(helper);
        ServerPlayer friend = ClaimTests.player(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        Waystones.Waystone w = waystone(helper, builder, pos, "Camp");
        TravelPoint point = Travel.point(server, w.key());

        walker.teleportTo(pos.getX() + 30.5, pos.getY(), pos.getZ() + 0.5);
        helper.assertFalse(Travel.visit(walker), "too far to learn it");
        helper.assertFalse(Travel.knows(server, walker.getUUID(), point), "not known yet");
        walker.teleportTo(pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
        helper.assertTrue(Travel.visit(walker), "learned on foot");
        helper.assertFalse(Travel.visit(walker), "only once");
        helper.assertTrue(Travel.knows(server, walker.getUUID(), point), "known after the visit");

        friend.teleportTo(pos.getX() + 60.5, pos.getY(), pos.getZ() + 0.5);
        helper.assertFalse(Travel.knows(server, friend.getUUID(), point), "a stranger doesn't know it");
        PartyService.invite(walker, friend);
        PartyService.accept(friend, walker.getUUID());
        helper.assertTrue(Travel.knows(server, friend.getUUID(), point), "a party member's visit counts");
        PartyService.leave(friend);
        helper.assertFalse(Travel.knows(server, friend.getUUID(), point), "not after leaving the party");
        PartyService.leave(walker);
        helper.getLevel().removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "journal_travel")
    public static void travelGoesBetweenKnownPoints(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ClaimTests.player(helper);
        BlockPos a = helper.absolutePos(SPOT);
        BlockPos b = a.offset(40, 0, 0);
        BlockPos c = a.offset(0, 0, 40);
        level.setBlock(b.below(), Blocks.STONE.defaultBlockState(), 3);
        Waystones.Waystone from = waystone(helper, player, a, "Here");
        Waystones.Waystone to = waystone(helper, player, b, "There");
        ServerPlayer stranger = ClaimTests.player(helper);
        Waystones.Waystone unknown = waystone(helper, stranger, c, "Secret");

        player.teleportTo(a.getX() + 20.5, a.getY(), a.getZ() + 20.5);
        helper.assertFalse(Travel.travel(player, to.key()), "can't travel away from a travel point");
        player.teleportTo(a.getX() + 1.5, a.getY(), a.getZ() + 0.5);
        helper.assertFalse(Travel.travel(player, from.key()), "not to where you are");
        if (!Travel.knows(level.getServer(), player.getUUID(), Travel.point(level.getServer(), unknown.key()))) {
            helper.assertFalse(Travel.travel(player, unknown.key()), "not to a point you don't know");
        }
        helper.assertTrue(Travel.travel(player, to.key()), "travelled");
        helper.assertTrue(player.blockPosition().distManhattan(b) <= 6, "arrived next to the other waystone");

        level.removeBlock(a, false);
        level.removeBlock(b, false);
        level.removeBlock(c, false);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "journal_tavern")
    public static void everyoneKnowsTheTavernWaystone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ClaimTests.player(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlock(pos, ModBlocks.WAYSTONE.get().defaultBlockState(), 3);
        Waystones.Waystone tavern = Travel.placeTavern(level, pos, "Tavern");
        TravelPoint point = Travel.point(level.getServer(), tavern.key());
        helper.assertValueEqual(point.kind(), TravelPoint.Kind.TAVERN, "a tavern point");
        helper.assertTrue(Travel.knows(level.getServer(), player.getUUID(), point), "known without a visit");
        if (!player.hasPermissions(2)) {
            helper.assertFalse(Travel.canManage(player, tavern), "only operators manage the tavern's");
        }
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "town_waypoint")
    public static void townsBecomeTravelPointsAtLevelThree(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerPlayer player = ClaimTests.player(helper);
        BlockPos home = helper.absolutePos(SPOT);
        BlockPos far = home.offset(TownService.MIN_DISTANCE + 20, 0, 0);
        Town a = ClaimTests.found(helper, player, home);
        Town b = TownService.found(player, helper.getLevel(), far, "Away");
        String keyA = TravelPoint.townKey(a.id());
        String keyB = TravelPoint.townKey(b.id());
        helper.assertTrue(Travel.point(server, keyA) == null, "no waypoint below level 3");

        TownService.setLevel(server, a, TownLevel.WAYPOINT);
        TownService.setLevel(server, b, TownLevel.WAYPOINT);
        helper.assertTrue(Travel.point(server, keyA) != null, "level 3 towns are travel points");
        player.teleportTo(far.getX() + 2.5, far.getY(), far.getZ() + 0.5);
        helper.assertTrue(Travel.visit(player), "learned the far town's charter");
        player.teleportTo(home.getX() + 2.5, home.getY(), home.getZ() + 0.5);
        helper.assertTrue(Travel.travel(player, keyB), "travelled from one charter to the other");
        helper.assertTrue(player.blockPosition().distManhattan(far) <= 8, "arrived next to the other charter");

        TownService.disband(helper.getLevel(), b);
        helper.assertTrue(Travel.point(server, keyB) == null, "a disbanded town is no travel point");
        helper.assertFalse(Travel.waystones(server).visited(keyB, player.getUUID()), "its visits are forgotten");
        ClaimTests.done(helper);
    }

    @GameTest(template = "empty", batch = "journal_state")
    public static void journalListsPlacesTownsAndPoints(GameTestHelper helper) {
        ServerPlayer player = ClaimTests.player(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        Waystones.Waystone w = waystone(helper, player, pos, "Lookout");
        Place place = new Place(helper.getLevel().dimension(), ResourceLocation.withDefaultNamespace("village_plains"),
                new ChunkPos(pos.offset(32, 0, 0)).toLong());
        Discovery.discover(player, place);

        player.teleportTo(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
        JournalStatePayload state = JournalStatePayload.of(player, JournalStatePayload.OPEN);
        helper.assertValueEqual(state.from(), w.key(), "opened at the waystone");
        helper.assertTrue(state.canRename(), "its owner may rename it");
        helper.assertTrue(state.places().stream().anyMatch(p -> p.structure().equals(place.structure())), "the place is listed");
        helper.assertTrue(state.points().stream().anyMatch(p -> p.key().equals(w.key())), "the waystone is listed");

        player.teleportTo(pos.getX() + 30.5, pos.getY(), pos.getZ() + 0.5);
        helper.assertValueEqual(JournalStatePayload.of(player, JournalStatePayload.OPEN).from(), "", "away from any point");
        helper.getLevel().removeBlock(pos, false);
        helper.succeed();
    }

    /** Waiting for land that isn't generated yet froze new worlds when someone opened the castle map. */
    @GameTest(template = "empty", batch = "journal_map")
    public static void heldMapsDontLoadLand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ClaimTests.player(helper);
        BlockPos here = player.blockPosition();
        helper.assertTrue(fillsIn(level, player), "a map fills in land that's loaded");

        BlockPos far = here.offset(40000, 0, 40000);
        player.setPos(far.getX(), far.getY(), far.getZ());
        // Moving there loads the chunk under the player, so count what the map adds to that.
        int before = loadedAround(level, player);
        fillsIn(level, player);
        int after = loadedAround(level, player);
        player.setPos(here.getX() + 0.5, here.getY(), here.getZ() + 0.5);
        helper.assertValueEqual(after, before, "loaded chunks around someone holding a map");
        helper.succeed();
    }

    private static int loadedAround(ServerLevel level, ServerPlayer player) {
        ChunkPos middle = player.chunkPosition();
        return (int) ChunkPos.rangeClosed(middle, 9)
                .filter(chunk -> level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null).count();
    }

    /** Updates a new map around the player until every column had its turn. */
    private static boolean fillsIn(ServerLevel level, ServerPlayer player) {
        ItemStack map = MapItem.create(level, player.getBlockX(), player.getBlockZ(), (byte) 0, true, false);
        MapItemSavedData data = MapItem.getSavedData(map, level);
        for (int i = 0; i < 16; i++) {
            ((MapItem) map.getItem()).update(level, player, data);
        }
        for (byte color : data.colors) {
            if (color != 0) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty", batch = "journal_map")
    public static void heldMapsShowMarkers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ClaimTests.player(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        // Test areas can lie on the edge of a map, where nothing is marked.
        pos = pos.offset(inward(pos.getX()), 0, inward(pos.getZ()));
        Waystones.Waystone w = waystone(helper, player, pos, "Beacon Hill");
        Place place = new Place(level.dimension(), ResourceLocation.withDefaultNamespace("village_plains"),
                new ChunkPos(pos.offset(inward(pos.getX()), 0, inward(pos.getZ()))).toLong());
        Discovery.discover(player, place);
        Place farAway = new Place(level.dimension(), ResourceLocation.withDefaultNamespace("mansion"),
                new ChunkPos(pos.offset(5000, 0, 0)).toLong());
        Discovery.discover(player, farAway);

        ItemStack map = MapItem.create(level, pos.getX(), pos.getZ(), (byte) 0, true, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, map);
        MapMarkers.update(player);
        MapItemSavedData data = MapItem.getSavedData(map, level);
        helper.assertTrue(data != null, "the map has data");
        String placeId = MapMarkers.PREFIX + "place/" + place.structure() + "/" + place.startChunk();
        helper.assertTrue(data.decorations.containsKey(placeId), "the discovered place is marked");
        helper.assertTrue(data.decorations.containsKey(MapMarkers.PREFIX + "point/" + w.key()), "the known waystone is marked");
        helper.assertFalse(data.decorations.keySet().stream().anyMatch(id -> id.contains("mansion")), "places off the map aren't");

        level.removeBlock(pos, false);
        MapMarkers.update(player);
        helper.assertFalse(data.decorations.containsKey(MapMarkers.PREFIX + "point/" + w.key()), "a removed waystone's marker goes");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "journal_pins")
    public static void pinsAreNamedEditedAndShownOnMaps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ClaimTests.player(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        pos = pos.offset(inward(pos.getX()), 0, inward(pos.getZ()));
        player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.assertTrue(Pages.addPin(player, "  Iron vein  ", PinColor.ORANGE), "pinned");
        helper.assertTrue(Pages.addPin(player, "", PinColor.BLUE), "pinned without a name");
        PagesData data = Pages.data(player);
        PagesData.Pin pin = data.pins().getFirst();
        helper.assertValueEqual(pin.name(), "Iron vein", "trimmed name");
        helper.assertValueEqual(pin.pos(), player.blockPosition(), "where the player stands");
        helper.assertFalse(data.pins().get(1).name().isEmpty(), "a pin always has a name");

        ItemStack map = MapItem.create(level, pos.getX(), pos.getZ(), (byte) 0, true, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, map);
        MapMarkers.update(player);
        MapItemSavedData mapData = MapItem.getSavedData(map, level);
        String id = MapMarkers.PREFIX + "pin/" + pin.id();
        helper.assertTrue(mapData.decorations.containsKey(id), "the pin is on the held map");
        helper.assertValueEqual(mapData.decorations.get(id).type(), PinColor.ORANGE.icon(), "its banner");

        helper.assertTrue(Pages.editPin(player, pin.id(), " ", PinColor.PINK), "recolored");
        helper.assertValueEqual(data.pins().getFirst().name(), "Iron vein", "a blank name keeps the old one");
        helper.assertValueEqual(data.pins().getFirst().color(), PinColor.PINK, "the new color");
        helper.assertTrue(Pages.removePin(player, pin.id()), "deleted");
        helper.assertFalse(Pages.editPin(player, pin.id(), "Back", PinColor.PINK), "a deleted pin can't be edited");
        MapMarkers.update(player);
        helper.assertFalse(mapData.decorations.containsKey(id), "a deleted pin leaves the map");

        while (data.pins().size() < PagesData.MAX_PINS) {
            Pages.addPin(player, "More", PinColor.WHITE);
        }
        helper.assertFalse(Pages.addPin(player, "Too many", PinColor.WHITE), "there's a limit");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "journal_notes")
    public static void notesAreKeptAndSent(GameTestHelper helper) {
        ServerPlayer player = ClaimTests.player(helper);
        helper.assertTrue(Pages.saveNote(player, 0, "Shopping\nbread\u0007"), "a new note");
        helper.assertTrue(Pages.saveNote(player, 0, "x".repeat(PagesData.MAX_NOTE + 50)), "a long note");
        helper.assertFalse(Pages.saveNote(player, 0, " \n "), "no blank notes");
        PagesData data = Pages.data(player);
        helper.assertValueEqual(data.notes().size(), 2, "two notes");
        helper.assertValueEqual(data.notes().getFirst().text().length(), PagesData.MAX_NOTE, "cut to the limit");
        PagesData.Note list = data.notes().get(1);
        helper.assertValueEqual(list.text(), "Shopping\nbread", "line breaks stay, other control characters go");
        helper.assertFalse(Pages.saveNote(player, list.id(), ""), "blank text doesn't wipe a note");
        helper.assertTrue(Pages.saveNote(player, list.id(), "Shopping\nmilk"), "edited");
        helper.assertValueEqual(data.notes().getFirst(), new PagesData.Note(list.id(), "Shopping\nmilk"), "the last edited is first");
        Pages.addPin(player, "Shop", PinColor.PURPLE);

        var saved = PagesData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        PagesData loaded = PagesData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertValueEqual(loaded.notes(), data.notes(), "notes after loading");
        helper.assertValueEqual(loaded.pins(), data.pins(), "pins after loading");
        JournalPagesPayload sent = JournalPagesPayload.of(player);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        JournalPagesPayload.STREAM_CODEC.encode(buf, sent);
        helper.assertValueEqual(JournalPagesPayload.STREAM_CODEC.decode(buf), sent, "what the client gets");

        helper.assertTrue(Pages.removeNote(player, list.id()), "deleted");
        helper.assertValueEqual(data.notes().size(), 1, "one left");
        helper.succeed();
    }

    // ---- Helpers ----

    /** 20 blocks towards the middle of the 128-block map a spot is on, so it's never off the edge. */
    private static int inward(int at) {
        return Math.floorMod(at + 64, 128) >= 64 ? -20 : 20;
    }

    /** Sets a waystone block and registers it as placed by {@code owner}. */
    static Waystones.Waystone waystone(GameTestHelper helper, ServerPlayer owner, BlockPos pos, String name) {
        helper.getLevel().setBlock(pos, ModBlocks.WAYSTONE.get().defaultBlockState(), 3);
        return Travel.place(owner, pos, name);
    }
}
