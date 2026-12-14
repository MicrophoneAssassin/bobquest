package dev.bobquest.test;

import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.ArtifactCarrying;
import dev.bobquest.artifact.ArtifactHunt;
import dev.bobquest.dungeon.DungeonData;
import dev.bobquest.dungeon.DungeonWarp;
import dev.bobquest.gear.Unique;
import dev.bobquest.history.ServerHistory;
import dev.bobquest.party.PartyService;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.refill.Refills;
import dev.bobquest.refill.Tries;
import dev.bobquest.registry.ModAttachments;
import dev.bobquest.test.EncounterTests.Tower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
// YUNG's Better Dungeons isn't in the test run, so our own watchtower stands in for a dungeon.
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class DungeonTests {
    private static final ResourceLocation WATCHTOWER = Bobquest.id("ruined_watchtower");
    static final ResourceLocation MAIN = Bobquest.id("chests/bandit_camp");
    private static final ResourceLocation OTHER = ResourceLocation.withDefaultNamespace("chests/simple_dungeon");

    @GameTest(template = "empty_camp", batch = "dungeonWarp")
    public static void aMainChestOffersTheWayBack(GameTestHelper helper) {
        inDungeon(helper, (d, player) -> {
            d.walkIn(player);
            helper.assertTrue(d.site() != null && d.outside().equals(d.site().entry(player.getUUID())), "the spot outside is the way in");
            helper.assertFalse(DungeonWarp.leave(player), "nothing offered yet");
            d.open(player, OTHER);
            helper.assertFalse(d.site().offered(player.getUUID()), "other chests don't count");
            d.open(player, MAIN);
            helper.assertTrue(d.site().offered(player.getUUID()), "the main chest counts");
            d.stand(player, d.inside());
            helper.assertTrue(DungeonWarp.leave(player), "goes back");
            helper.assertTrue(player.blockPosition().equals(d.outside()), "to where they came in, got " + player.blockPosition());
        });
        helper.succeed();
    }

    @GameTest(template = "empty_camp", batch = "dungeonVisits")
    public static void aNewVisitMustEarnItAgain(GameTestHelper helper) {
        inDungeon(helper, (d, player) -> {
            d.walkIn(player);
            BlockPos chest = d.open(player, MAIN);
            BlockPos elsewhere = d.outside().east(3);
            checks(d, player, elsewhere, 5);
            checks(d, player, d.inside(), 1);
            helper.assertTrue(d.site().offered(player.getUUID()), "stepping out for a moment changes nothing");
            helper.assertTrue(d.outside().equals(d.site().entry(player.getUUID())), "nor does it move the way in");
            // Far enough to be out of the structure's bounds.
            checks(d, player, d.tower().door().offset(0, 0, -200), 30);
            checks(d, player, elsewhere, 1);
            checks(d, player, d.inside(), 1);
            helper.assertFalse(d.site().offered(player.getUUID()), "a new visit starts over");
            helper.assertTrue(elsewhere.equals(d.site().entry(player.getUUID())), "with a new way in");
            d.click(player, chest);
            helper.assertTrue(d.site().offered(player.getUUID()), "a main chest somebody emptied still counts");
        });
        helper.succeed();
    }

    @GameTest(template = "empty_camp", batch = "dungeonParty")
    public static void partyMembersInsideAreOfferedToo(GameTestHelper helper) {
        inDungeon(helper, (d, player) -> {
            ServerPlayer friend = MockPlayers.join(helper);
            ServerPlayer away = MockPlayers.join(helper);
            ServerPlayer stranger = MockPlayers.join(helper);
            try {
                for (ServerPlayer member : new ServerPlayer[] {friend, away}) {
                    PartyService.invite(player, member);
                    PartyService.accept(member, player.getUUID());
                }
                for (ServerPlayer p : new ServerPlayer[] {player, friend, away, stranger}) {
                    d.walkIn(p);
                }
                d.stand(away, d.tower().door().offset(0, 0, -200));
                d.open(player, MAIN);
                helper.assertTrue(d.site().offered(friend.getUUID()), "a party member inside");
                helper.assertFalse(d.site().offered(away.getUUID()), "not one who left");
                helper.assertFalse(d.site().offered(stranger.getUUID()), "not a stranger");
            } finally {
                for (ServerPlayer p : new ServerPlayer[] {friend, away, player}) {
                    PartyService.leave(p);
                }
                friend.discard();
                away.discard();
                stranger.discard();
            }
        });
        helper.succeed();
    }

    @GameTest(template = "empty_camp", batch = "dungeonSafe")
    public static void theLandingIsSafe(GameTestHelper helper) {
        inDungeon(helper, (d, player) -> {
            // Dropping in: no way in until they stand on something.
            BlockPos floor = d.inside();
            for (BlockPos p : BlockPos.betweenClosed(floor.offset(-1, -3, -1), floor.offset(1, 0, 1))) {
                d.tower().level().setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            }
            checks(d, player, floor, 1);
            helper.assertTrue(d.site().entry(player.getUUID()) == null, "not while falling");
            for (BlockPos p : BlockPos.betweenClosed(floor.offset(-1, -1, -1), floor.offset(1, -1, 1))) {
                d.tower().level().setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
            }
            d.tower().level().setBlockAndUpdate(d.outside().below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            checks(d, player, d.outside(), 1);
            checks(d, player, d.inside(), 1);
            BlockPos entry = d.site().entry(player.getUUID());
            helper.assertFalse(d.outside().equals(entry), "hot ground isn't a way in");
            d.open(player, MAIN);
            d.tower().level().setBlockAndUpdate(entry, Blocks.LAVA.defaultBlockState());
            d.stand(player, d.inside());
            helper.assertTrue(DungeonWarp.leave(player), "goes back");
            helper.assertFalse(player.blockPosition().equals(entry), "but not into lava");
            helper.assertTrue(player.blockPosition().closerThan(entry, 8), "still close by, got " + player.blockPosition());
            d.tower().level().setBlockAndUpdate(entry, Blocks.AIR.defaultBlockState());
        });
        helper.succeed();
    }

    @GameTest(template = "empty_camp", batch = "dungeonSaved")
    public static void waysInSurviveARestart(GameTestHelper helper) {
        inDungeon(helper, (d, player) -> {
            d.walkIn(player);
            helper.assertTrue(d.site() != null, "noticed walking in");
            BlockPos chest = d.open(player, MAIN);
            var registries = helper.getLevel().registryAccess();
            DungeonData saved = DungeonData.get(helper.getLevel().getServer());
            helper.assertTrue(saved.isDirty(), "gets saved");
            DungeonData.Site loaded = DungeonData.load(saved.save(new CompoundTag(), registries), registries).site(d.tower().place());
            helper.assertTrue(d.outside().equals(loaded.entry(player.getUUID())), "the way in");
            helper.assertTrue(loaded.offered(player.getUUID()), "the offer");
            helper.assertTrue(loaded.isChest(chest), "the opened chest");
        });
        helper.succeed();
    }

    @GameTest(template = "empty_camp", batch = "dungeonUniques")
    public static void everyPlayerGetsOneRollForAUnique(GameTestHelper helper) {
        inDungeon(helper, (d, player) -> {
            ServerPlayer friend = MockPlayers.join(helper);
            ServerPlayer unlucky = MockPlayers.join(helper);
            try {
                d.walkIn(player);
                PerkSupport.forcedRolls = true;
                d.open(player, OTHER);
                helper.assertValueEqual(uniques(player), 0, "uniques from a side chest");
                BlockPos chest = d.open(player, MAIN);
                helper.assertValueEqual(uniques(player), 1, "uniques from the main chest");
                helper.assertValueEqual(player.getData(ModAttachments.UNIQUES.get()).size(), 1, "uniques remembered");
                d.click(friend, chest);
                helper.assertValueEqual(uniques(friend), 1, "uniques for a friend who opens the same chest");
                d.open(player, MAIN);
                helper.assertValueEqual(uniques(player), 1, "uniques after another main chest");
                PerkSupport.forcedRolls = false;
                chest = d.open(unlucky, MAIN);
                PerkSupport.forcedRolls = true;
                d.click(unlucky, chest);
                helper.assertValueEqual(uniques(unlucky), 0, "uniques when the one roll failed");
                var registries = helper.getLevel().registryAccess();
                DungeonData.Site loaded = DungeonData.load(DungeonData.get(helper.getLevel().getServer()).save(new CompoundTag(), registries), registries)
                        .site(d.tower().place());
                helper.assertFalse(loaded.rollUnique(player.getUUID()), "the roll stays used after a restart");
            } finally {
                PerkSupport.forcedRolls = null;
                friend.discard();
                unlucky.discard();
            }
        });
        helper.succeed();
    }

    /** Chests get new loot without losing what's in them, and broken chests and spawners come back. */
    @GameTest(template = "empty_camp", batch = "dungeonRefill")
    public static void aClearedDungeonRefills(GameTestHelper helper) {
        inDungeon(helper, (d, player) -> {
            var level = helper.getLevel();
            var server = level.getServer();
            ServerHistory history = ServerHistory.get(server);
            BlockPos spawner = d.inside().west();
            BlockPos away = d.tower().door().offset(0, 0, -200);
            try {
                d.walkIn(player);
                PerkSupport.forcedRolls = false;
                BlockPos chest = d.open(player, MAIN);
                ChestBlockEntity inside = (ChestBlockEntity) level.getBlockEntity(chest);
                inside.clearContent();
                inside.setItem(0, new ItemStack(Blocks.SPONGE, 3));
                level.setBlockAndUpdate(spawner, Blocks.SPAWNER.defaultBlockState());
                ((SpawnerBlockEntity) level.getBlockEntity(spawner)).setEntityId(EntityType.CAVE_SPIDER, level.getRandom());
                player.gameMode.destroyBlock(spawner);
                helper.assertFalse(level.getBlockState(spawner).is(Blocks.SPAWNER), "the spawner is broken");

                Refills.skipWait(server);
                DungeonWarp.refill(server);
                helper.assertTrue(history.cleared(d.tower().place()), "not while somebody is inside");
                d.stand(player, away);
                DungeonWarp.refill(server);
                helper.assertFalse(history.cleared(d.tower().place()), "ready to be cleared again");
                helper.assertTrue(level.getBlockEntity(spawner) instanceof SpawnerBlockEntity s
                        && s.saveWithoutMetadata(level.registryAccess()).toString().contains("cave_spider"), "the same spawner is back");
                helper.assertTrue(inside.countItem(Blocks.SPONGE.asItem()) == 3, "the chest is left alone until someone opens it");
                DungeonData saved = DungeonData.load(DungeonData.get(server).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                helper.assertValueEqual(saved.site(d.tower().place()).tries().chance(player.getUUID()), Tries.LATER_CHANCE, "a second chance, after a restart");

                PerkSupport.forcedRolls = true;
                d.click(player, chest);
                helper.assertTrue(inside.countItem(Blocks.SPONGE.asItem()) == 3 && inside.getItem(0).is(Blocks.SPONGE.asItem()), "what was left stays");
                int full = full(inside);
                helper.assertTrue(full > 1, "with new loot");
                helper.assertValueEqual(history.clears(d.tower().place()).times(), 2, "clears");
                helper.assertValueEqual(uniques(player), 1, "uniques after the second try");
                d.click(player, chest);
                helper.assertValueEqual(full(inside), full, "only one load of loot");

                level.removeBlock(chest, false);
                Refills.skipWait(server);
                d.stand(player, away);
                DungeonWarp.refill(server);
                d.click(player, chest);
                helper.assertTrue(level.getBlockEntity(chest) instanceof ChestBlockEntity again && full(again) > 0, "a broken chest is back, with loot");
                helper.assertValueEqual(uniques(player), 1, "no more rolls for someone who found one here");
            } finally {
                PerkSupport.forcedRolls = null;
                level.removeBlock(spawner, false);
                history.forget(d.tower().place());
            }
        });
        helper.succeed();
    }

    private static int full(ChestBlockEntity chest) {
        int full = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            full += chest.getItem(i).isEmpty() ? 0 : 1;
        }
        return full;
    }

    /** The whole server searches a dungeon for the lantern once, whoever opens the chest. */
    @GameTest(template = "empty_camp", batch = "dungeonArtifact", timeoutTicks = 400)
    public static void aMainChestMayHoldTheLantern(GameTestHelper helper) {
        ArtifactHunt hunt = ArtifactHunt.get(helper.getLevel().getServer());
        CastleTests.build(helper, Direction.NORTH);
        inDungeon(helper, (d, player) -> {
            hunt.makeSure(Artifact.GRAVEKEEPERS_LANTERN);
            d.walkIn(player);
            d.open(player, OTHER);
            helper.assertFalse(ArtifactCarrying.carries(player, Artifact.GRAVEKEEPERS_LANTERN), "not in a side chest");
            d.open(player, MAIN);
            helper.assertTrue(ArtifactCarrying.carries(player, Artifact.GRAVEKEEPERS_LANTERN), "in the main chest");
            player.getInventory().clearContent();
            d.open(player, MAIN);
            helper.assertFalse(ArtifactCarrying.carries(player, Artifact.GRAVEKEEPERS_LANTERN), "only one");
        });
        hunt.reset(Artifact.GRAVEKEEPERS_LANTERN);
        CastleTests.done(helper);
    }

    private static int uniques(ServerPlayer player) {
        return (int) player.getInventory().items.stream().filter(stack -> Unique.of(stack) != null).count();
    }

    /** Without YUNG's installed, and in structures that aren't dungeons, nothing happens. */
    @GameTest(template = "empty_camp", batch = "dungeonMissing")
    public static void otherPlacesAreLeftAlone(GameTestHelper helper) {
        inDungeon(helper, (d, player) -> {
            DungeonWarp.attach(WATCHTOWER, null);
            d.walkIn(player);
            d.open(player, MAIN);
            helper.assertTrue(d.site() == null, "not a dungeon");
            helper.assertFalse(DungeonWarp.leave(player), "no way to leave it");
        });
        helper.succeed();
    }

    // ---- Helpers ----

    interface DungeonTest {
        void run(Dungeon dungeon, ServerPlayer player);
    }

    record Dungeon(Tower tower) {
        BlockPos outside() {
            return tower.door().north(4);
        }

        BlockPos inside() {
            return tower.door().south(2);
        }

        DungeonData.Site site() {
            return DungeonData.get(tower.level().getServer()).site(tower.place());
        }

        void stand(ServerPlayer player, BlockPos pos) {
            player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        }

        void walkIn(ServerPlayer player) {
            checks(this, player, outside(), 1);
            checks(this, player, inside(), 1);
        }

        /** Puts a chest with this loot table beside the player's spot inside and opens it. */
        BlockPos open(ServerPlayer player, ResourceLocation loot) {
            BlockPos pos = inside().east();
            tower.level().setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
            tower.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            tower.level().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) tower.level().getBlockEntity(pos)).setLootTable(ResourceKey.create(Registries.LOOT_TABLE, loot), 1L);
            click(player, pos);
            return pos;
        }

        void click(ServerPlayer player, BlockPos pos) {
            stand(player, inside());
            player.setGameMode(GameType.SURVIVAL);
            player.gameMode.useItemOn(player, tower.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
            player.closeContainer();
        }
    }

    /** The player spends this many seconds at a spot. */
    private static void checks(Dungeon dungeon, ServerPlayer player, BlockPos at, int seconds) {
        dungeon.stand(player, at);
        for (int i = 0; i < seconds; i++) {
            DungeonWarp.check(player);
        }
    }

    static void inDungeon(GameTestHelper helper, DungeonTest test) {
        EncounterTests.inTower(helper, (tower, player) -> {
            Dungeon dungeon = new Dungeon(tower);
            DungeonData data = DungeonData.get(tower.level().getServer());
            try {
                DungeonWarp.attach(WATCHTOWER, Set.of(MAIN));
                data.forget(tower.place());
                test.run(dungeon, player);
            } finally {
                DungeonWarp.attach(WATCHTOWER, null);
                tower.level().removeBlock(dungeon.inside().east(), false);
                data.forget(tower.place());
            }
        });
    }
}
