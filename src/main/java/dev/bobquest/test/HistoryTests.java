package dev.bobquest.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.economy.Coins;
import dev.bobquest.encounter.EncounterData;
import dev.bobquest.encounter.EncounterData.Status;
import dev.bobquest.encounter.EncounterService;
import dev.bobquest.history.BobquestEvent;
import dev.bobquest.history.BobquestEvent.LeaderKilled;
import dev.bobquest.history.BobquestEvent.PlaceCleared;
import dev.bobquest.history.BobquestEvent.PlaceDiscovered;
import dev.bobquest.history.BobquestEvent.TownLeveledUp;
import dev.bobquest.history.History;
import dev.bobquest.history.Milestone;
import dev.bobquest.history.ServerHistory;
import dev.bobquest.history.ServerHistory.Reached;
import dev.bobquest.party.PartyService;
import dev.bobquest.town.Town;
import dev.bobquest.town.TownLevel;
import dev.bobquest.town.TownService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Bobquest's events, clears and milestones. Each test has its own batch and starts with an empty
 * history, because other tests discover and clear places too.
 */
// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class HistoryTests {

    @GameTest(template = "empty_pair", batch = "historyGuarded")
    public static void aGuardedPlaceCanBeClearedTwice(GameTestHelper helper) {
        EncounterTests.inTower(helper, (tower, player) -> listen(helper, heard -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerHistory history = ServerHistory.get(server);
            EncounterService.check(player);
            helper.assertTrue(history.clears(tower.place()) == null, "guarded isn't cleared");
            Mob leader = tower.leader();
            String name = tower.site().leaderName();
            leader.kill();
            helper.assertValueEqual(heard.size(), 2, "events");
            LeaderKilled killed = (LeaderKilled) heard.get(0);
            helper.assertTrue(killed.leader() == leader && killed.leaderName().equals(name), "the leader");
            helper.assertValueEqual(killed.place(), tower.place(), "the leader's place");
            helper.assertTrue(killed.players().equals(List.of(player)), "no player killed them, so the one nearby gets credit");
            PlaceCleared cleared = (PlaceCleared) heard.get(1);
            helper.assertValueEqual(cleared.place(), tower.place(), "the cleared place");
            helper.assertValueEqual(cleared.dimension(), Level.OVERWORLD, "its dimension");
            helper.assertValueEqual(cleared.times(), 1, "the first time");
            helper.assertFalse(History.clear(server, tower.place(), List.of(player)), "can't be cleared while it lies cleared");

            // Guards come back, as they will once places refill.
            helper.getLevel().setBlockAndUpdate(tower.site().stash(), Blocks.AIR.defaultBlockState());
            EncounterData.get(server).forget(tower.place());
            EncounterService.check(player);
            helper.assertFalse(history.cleared(tower.place()), "guarded again");
            helper.assertValueEqual(history.clears(tower.place()).times(), 1, "the first clear still counts");
            tower.leader().kill();
            helper.assertValueEqual(heard.size(), 4, "events after the second time");
            helper.assertValueEqual(((PlaceCleared) heard.get(3)).times(), 2, "the second time");
            helper.assertTrue(history.cleared(tower.place()), "cleared again");
            helper.assertValueEqual(history.totalClears(), 2, "clears on the server");
        }));
        helper.succeed();
    }

    @GameTest(template = "empty_pair", batch = "historyParty")
    public static void partyMembersNearbyGetCredit(GameTestHelper helper) {
        EncounterTests.inTower(helper, (tower, killer) -> listen(helper, heard -> {
            ServerPlayer friend = MockPlayers.join(helper);
            ServerPlayer away = MockPlayers.join(helper);
            ServerPlayer stranger = MockPlayers.join(helper);
            try {
                PartyTests.party(killer, friend, away);
                EncounterService.check(killer);
                friend.setPos(tower.door().getCenter());
                stranger.setPos(tower.door().getCenter());
                away.setPos(tower.door().offset(0, 0, -200).getCenter());
                Mob leader = tower.leader();
                leader.setLastHurtByPlayer(killer);
                leader.kill();
                helper.assertValueEqual(heard.size(), 2, "events");
                for (BobquestEvent event : heard) {
                    helper.assertTrue(event.players().equals(List.of(killer, friend)), "killer and friend, got " + event.players());
                }
                helper.assertValueEqual(ServerHistory.get(helper.getLevel().getServer()).partyClears(PartyService.party(killer).id()), 1,
                        "clears together");
            } finally {
                PartyTests.disband(killer, friend, away);
                friend.discard();
                away.discard();
                stranger.discard();
            }
        }));
        helper.succeed();
    }

    @GameTest(template = "empty_camp", batch = "historyDungeon")
    public static void aMainChestClearsADungeonOncePerRound(GameTestHelper helper) {
        DungeonTests.inDungeon(helper, (d, player) -> listen(helper, heard -> {
            ServerPlayer friend = MockPlayers.join(helper);
            ServerPlayer away = MockPlayers.join(helper);
            MinecraftServer server = helper.getLevel().getServer();
            Place place = d.tower().place();
            try {
                PartyTests.party(player, friend, away);
                d.walkIn(player);
                d.stand(friend, d.inside());
                d.stand(away, d.tower().door().offset(0, 0, -200));
                BlockPos chest = d.open(player, DungeonTests.MAIN);
                helper.assertValueEqual(heard.size(), 1, "events");
                helper.assertTrue(heard.getFirst() instanceof PlaceCleared cleared && cleared.place().equals(place) && cleared.times() == 1,
                        "the dungeon is cleared");
                helper.assertTrue(heard.getFirst().players().equals(List.of(player, friend)), "opener and friend inside");
                d.click(friend, chest);
                d.open(player, DungeonTests.MAIN);
                helper.assertValueEqual(heard.size(), 1, "events after more main chests");

                History.ready(server, place);
                d.click(friend, chest);
                helper.assertValueEqual(heard.size(), 1, "events after an old empty chest, once it's ready again");
                d.open(friend, DungeonTests.MAIN);
                helper.assertValueEqual(heard.size(), 2, "events after a new chest");
                helper.assertValueEqual(((PlaceCleared) heard.get(1)).times(), 2, "the second time");
                helper.assertFalse(d.site().rollUnique(player.getUUID()), "the one roll for a unique stays used");
            } finally {
                PartyTests.disband(player, friend, away);
                friend.discard();
                away.discard();
            }
        }));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "historyDiscovery")
    public static void discoveriesAddUpAcrossPlayers(GameTestHelper helper) {
        ServerPlayer a = MockPlayers.join(helper);
        ServerPlayer b = MockPlayers.join(helper);
        listen(helper, heard -> {
            ServerHistory history = ServerHistory.get(helper.getLevel().getServer());
            for (int i = 0; i < 6; i++) {
                Discovery.discover(a, place(i));
            }
            Discovery.discover(a, place(0));
            helper.assertValueEqual(heard.size(), 6, "events, none for a place already known");
            helper.assertTrue(heard.getFirst().players().equals(List.of(a)), "who discovered it");
            helper.assertValueEqual(((PlaceDiscovered) heard.getFirst()).place(), place(0), "the place");
            for (int i = 3; i < 9; i++) {
                Discovery.discover(b, place(i));
            }
            helper.assertValueEqual(history.discoveredCount(), 9, "different places");
            helper.assertFalse(history.has(Milestone.DISCOVERED_10, null), "not yet");
            Discovery.discover(b, place(9));
            helper.assertTrue(history.has(Milestone.DISCOVERED_10, null), "10 places between them");
            Discovery.discover(a, place(10));
            helper.assertValueEqual(history.reached().size(), 1, "times reached");
        });
        a.discard();
        b.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "historyTown")
    public static void townsReachMilestones(GameTestHelper helper) {
        ServerPlayer player = ClaimTests.player(helper);
        ServerPlayer friend = ClaimTests.player(helper);
        BlockPos charter = helper.absolutePos(new BlockPos(2, 1, 2));
        listen(helper, heard -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerHistory history = ServerHistory.get(server);
            Town town = ClaimTests.found(helper, player, charter);
            PartyTests.party(player, friend);
            player.setPos(charter.getCenter());
            friend.setPos(charter.getCenter());
            for (TownLevel.Need need : TownLevel.LEVEL_2.needs()) {
                player.getInventory().add(need.iconStack().copyWithCount(need.count()));
            }
            Coins.give(player, TownLevel.LEVEL_2.coins());
            TownService.deliver(player, town);
            helper.assertValueEqual(heard.size(), 1, "events");
            TownLeveledUp event = (TownLeveledUp) heard.getFirst();
            helper.assertTrue(event.town() == town && event.level() == 2, "the town and its level");
            helper.assertTrue(event.players().equals(List.of(player, friend)), "whoever delivered, and their party in town");
            helper.assertTrue(history.reached().isEmpty(), "level 2 is no milestone");
            TownService.levelUp(server, town, List.of());
            helper.assertTrue(heard.get(1).players().isEmpty(), "nobody's credit for a command");
            helper.assertTrue(history.has(Milestone.TOWN_3, null), "the first level 3 town");
            PartyTests.disband(player, friend);
        });
        player.discard();
        friend.discard();
        ClaimTests.done(helper);
    }

    @GameTest(template = "empty", batch = "historyMilestones")
    public static void milestonesAreReachedOnceAndSaved(GameTestHelper helper) {
        ServerPlayer a = MockPlayers.join(helper);
        ServerPlayer b = MockPlayers.join(helper);
        listen(helper, heard -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerHistory history = ServerHistory.get(server);
            PartyTests.party(a, b);
            var party = PartyService.party(a).id();
            History.clear(server, place(0), List.of(a));
            helper.assertTrue(history.has(Milestone.CLEARED_1, null), "the server's first clear");
            helper.assertValueEqual(history.partyClears(party), 0, "clears together after one alone");
            for (int i = 0; i < 5; i++) {
                helper.assertFalse(history.has(Milestone.PARTY_CLEARED_5, party), "not after " + i);
                History.ready(server, place(0));
                helper.assertTrue(History.clear(server, place(0), List.of(a, b)), "cleared again");
            }
            helper.assertTrue(history.has(Milestone.PARTY_CLEARED_5, party), "5 clears together");
            helper.assertFalse(history.has(Milestone.PARTY_CLEARED_5, null), "by the party, not the server");
            History.clear(server, place(1), List.of(a, b));
            helper.assertValueEqual(history.reached().size(), 2, "milestones, each reached once");
            History.ready(server, place(1));

            helper.assertTrue(history.isDirty(), "gets saved");
            var registries = helper.getLevel().registryAccess();
            ServerHistory loaded = ServerHistory.load(history.save(new CompoundTag(), registries), registries);
            helper.assertValueEqual(loaded.clears(place(0)), history.clears(place(0)), "the first place's clears");
            helper.assertValueEqual(loaded.clears(place(0)).times(), 6, "how many");
            helper.assertTrue(loaded.cleared(place(0)) && !loaded.cleared(place(1)), "which lie cleared");
            helper.assertValueEqual(loaded.totalClears(), 7, "all clears");
            helper.assertValueEqual(loaded.partyClears(party), 6, "the party's clears");
            helper.assertValueEqual(loaded.reached(), history.reached(), "milestones");
            Reached together = loaded.reached().get(1);
            helper.assertTrue(together.party().equals(Optional.of(party)) && together.names().size() == 2 && together.day() > 0, "whose, and when");
            PartyTests.disband(a, b);
        });
        a.discard();
        b.discard();
        helper.succeed();
    }

    /** Clears from before there was a history count, but aren't announced as news. */
    @GameTest(template = "empty_pair", batch = "historyOldWorlds")
    public static void olderWorldsCatchUpQuietly(GameTestHelper helper) {
        EncounterTests.inTower(helper, (tower, player) -> listen(helper, heard -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerHistory history = ServerHistory.get(server);
            EncounterService.check(player);
            tower.leader().kill();
            helper.assertValueEqual(tower.site().status(), Status.CLEARED, "cleared");
            history.forgetAll();
            heard.clear();
            History.catchUp(server);
            History.catchUp(server);
            helper.assertTrue(history.cleared(tower.place()), "counted as cleared");
            helper.assertValueEqual(history.clears(tower.place()).times(), 1, "times cleared");
            helper.assertTrue(heard.isEmpty(), "without an event");
            helper.assertValueEqual(history.reached().getFirst().day(), 0L, "the milestone's day, from before");
        }));
        helper.succeed();
    }

    // ---- Helpers ----

    private interface Heard {
        void run(List<BobquestEvent> heard);
    }

    /** Notes every event of ours, in order. */
    public static final class Ear {
        private final List<BobquestEvent> heard = new ArrayList<>();

        @SubscribeEvent
        public void onDiscovered(PlaceDiscovered event) {
            heard.add(event);
        }

        @SubscribeEvent
        public void onLeaderKilled(LeaderKilled event) {
            heard.add(event);
        }

        @SubscribeEvent
        public void onCleared(PlaceCleared event) {
            heard.add(event);
        }

        @SubscribeEvent
        public void onTown(TownLeveledUp event) {
            heard.add(event);
        }
    }

    /** Runs a test with an empty history, and empties it again afterwards. */
    private static void listen(GameTestHelper helper, Heard test) {
        ServerHistory history = ServerHistory.get(helper.getLevel().getServer());
        Ear ear = new Ear();
        history.forgetAll();
        NeoForge.EVENT_BUS.register(ear);
        try {
            test.run(ear.heard);
        } finally {
            NeoForge.EVENT_BUS.unregister(ear);
            history.forgetAll();
        }
    }

    private static Place place(int i) {
        return new Place(Level.OVERWORLD, Bobquest.id("old_mill"), i);
    }
}
