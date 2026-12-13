package dev.bobquest.test;

import java.util.List;

import dev.bobquest.Bobquest;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.ArtifactCarrying;
import dev.bobquest.artifact.ArtifactHunt;
import dev.bobquest.artifact.ArtifactPerks;
import dev.bobquest.blessing.Blessing;
import dev.bobquest.blessing.Blessings;
import dev.bobquest.castle.CastleService;
import dev.bobquest.castle.CastleWing;
import dev.bobquest.discovery.Place;
import dev.bobquest.encounter.EncounterService;
import dev.bobquest.encounter.Encounters;
import dev.bobquest.journal.Travel;
import dev.bobquest.journal.TravelPoint;
import dev.bobquest.perk.PerkSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Finding artifacts, carrying them home and what they do there. Pedestals and statues are in
 * {@link CastleTests}, and the lantern's dungeon chests in {@link DungeonTests}. There's no search without
 * a castle, so each test builds one in its own batch.
 */
// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class ArtifactTests {
    private static final Artifact CROWN = Artifact.BANDIT_KINGS_CROWN;
    private static final Artifact LANTERN = Artifact.GRAVEKEEPERS_LANTERN;

    @GameTest(template = "empty", batch = "artifact_search", timeoutTicks = 400)
    public static void theFifthPlaceSurelyHoldsIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArtifactHunt hunt = ArtifactHunt.get(level.getServer());
        hunt.reset(CROWN);
        PerkSupport.forcedRolls = true;
        try {
            helper.assertFalse(ArtifactHunt.search(level, CROWN, place(0)), "nothing to find without a castle");
            CastleTests.build(helper, Direction.NORTH);
            helper.assertFalse(ArtifactHunt.search(level, Artifact.HOLLOW_STAR, place(0)), "one that isn't hidden yet");
            PerkSupport.forcedRolls = false;
            for (int i = 1; i < ArtifactHunt.SURE_AFTER; i++) {
                helper.assertFalse(ArtifactHunt.search(level, CROWN, place(i)), "place " + i);
                helper.assertFalse(ArtifactHunt.search(level, CROWN, place(i)), "place " + i + " again");
                helper.assertValueEqual(hunt.misses(CROWN), i, "places searched");
            }
            // No forced luck: the odds alone must do it now, also after a restart.
            PerkSupport.forcedRolls = null;
            ArtifactHunt loaded = ArtifactHunt.load(hunt.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            helper.assertValueEqual(loaded.misses(CROWN), ArtifactHunt.SURE_AFTER - 1, "places searched after a restart");
            helper.assertFalse(ArtifactHunt.search(level, CROWN, place(1)), "an old place holds nothing");
            helper.assertTrue(ArtifactHunt.search(level, CROWN, place(10)), "the fifth new place");
            helper.assertTrue(hunt.isOut(CROWN), "it's out");
            helper.assertFalse(ArtifactHunt.search(level, CROWN, place(11)), "there is only one");
            helper.assertTrue(ArtifactHunt.load(hunt.save(new CompoundTag(), level.registryAccess()), level.registryAccess()).isOut(CROWN), "after a restart too");
        } finally {
            PerkSupport.forcedRolls = null;
            hunt.reset(CROWN);
        }
        CastleTests.done(helper);
    }

    /** A bandit leader drops the crown, nothing but the void destroys it, and then it can be found again. */
    @GameTest(template = "empty_pair", batch = "artifact_leader", timeoutTicks = 400)
    public static void banditLeadersDropTheCrown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArtifactHunt hunt = ArtifactHunt.get(level.getServer());
        CastleTests.build(helper, Direction.NORTH);
        EncounterTests.inTower(helper, (tower, player) -> {
            Encounters.attach(Bobquest.id("ruined_watchtower"), Bobquest.id("bandit_camp"));
            hunt.makeSure(CROWN);
            EncounterService.check(player);
            tower.leader().kill();
            List<ItemEntity> crowns = level.getEntitiesOfClass(ItemEntity.class, AABB.of(tower.piece().getBoundingBox()).inflate(8),
                    item -> Artifact.of(item.getItem()) == CROWN);
            helper.assertValueEqual(crowns.size(), 1, "crowns dropped");
            helper.assertTrue(hunt.isOut(CROWN), "it's out");
            ItemEntity crown = crowns.getFirst();
            crown.hurt(level.damageSources().explosion(null, null), 1000);
            crown.hurt(level.damageSources().lava(), 1000);
            helper.assertTrue(crown.isAlive() && crown.isCurrentlyGlowing(), "it lasts and glows");
            hunt.follow(level.getServer(), CROWN, ArtifactHunt.LOST_SECONDS - 1);
            helper.assertTrue(hunt.isOut(CROWN), "there's time to come and get it");

            crown.hurt(level.damageSources().fellOutOfWorld(), 1000);
            helper.assertFalse(crown.isAlive(), "the void takes it");
        });
        // The entity leaves the level at the end of its tick at the latest.
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(hunt.isOut(CROWN), "lost");
            helper.assertValueEqual(hunt.misses(CROWN), ArtifactHunt.SURE_AFTER - 1, "and sure to be in the next place");
            hunt.reset(CROWN);
            CastleTests.done(helper);
        });
    }

    @GameTest(template = "empty", batch = "artifact_carry", timeoutTicks = 400)
    public static void carriersWalkHome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ArtifactHunt hunt = ArtifactHunt.get(server);
        CastleTests.build(helper, Direction.NORTH);
        CastleService.setStage(server, CastleWing.GATEHOUSE, CastleWing.GATEHOUSE.stages().size());
        ServerPlayer player = ClaimTests.player(helper);
        BlockPos here = helper.absolutePos(new BlockPos(1, 1, 1));
        player.teleportTo(here.getX() + 0.5, here.getY(), here.getZ() + 0.5);
        Travel.place(player, here, "Test");
        hunt.makeSure(CROWN);
        helper.assertTrue(ArtifactHunt.search(level, CROWN, place(20)), "found");

        player.getInventory().setItem(20, new ItemStack(CROWN.item()));
        helper.assertFalse(Travel.travel(player, TravelPoint.CASTLE_KEY), "no fast travel with it");
        hunt.follow(server, CROWN, ArtifactHunt.LOST_SECONDS);
        helper.assertTrue(hunt.isOut(CROWN), "not lost while someone carries it");

        player.getInventory().setItem(20, ItemStack.EMPTY);
        player.getEnderChestInventory().setItem(3, new ItemStack(CROWN.item()));
        ArtifactCarrying.emptyEnderChest(player);
        helper.assertTrue(player.getEnderChestInventory().isEmpty(), "ender chests don't keep it");
        helper.assertTrue(ArtifactCarrying.carries(player, CROWN), "it comes back out");
        helper.assertFalse(new ItemStack(CROWN.item()).canFitInsideContainerItems(), "nor do bundles");

        player.getInventory().clearContent();
        helper.assertTrue(Travel.travel(player, TravelPoint.CASTLE_KEY), "fast travel without it");
        hunt.follow(server, CROWN, ArtifactHunt.LOST_SECONDS);
        helper.assertFalse(hunt.isOut(CROWN), "lost when nobody has had it for long");
        Travel.removed(level, here);
        hunt.reset(CROWN);
        player.discard();
        CastleTests.done(helper);
    }

    @GameTest(template = "empty", batch = "artifact_perks", timeoutTicks = 400)
    public static void statuesHelpEveryone(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CastleTests.build(helper, Direction.NORTH);
        helper.assertTrue(ArtifactPerks.mobCoins(server) == 1.0, "no more coins yet");
        helper.assertFalse(survivesDeath(helper), "blessings end with death");

        ArtifactHunt.get(server).makeSure(CROWN);
        CastleService.setArtifact(server, CROWN, "Bob", List.of());
        helper.assertValueEqual(ArtifactHunt.get(server).misses(CROWN), 0, "the search is over");
        // The least a mob drops is 1 copper, and half more of that rounds to 2.
        helper.assertTrue(EconomyTests.killZombie(helper, false) >= 2, "mobs drop more");

        CastleService.setArtifact(server, LANTERN, "Bob", List.of());
        helper.assertTrue(survivesDeath(helper), "blessings outlast death");
        CastleTests.done(helper);
    }

    /** Whether a blessed player who dies and respawns, as the game does it, still has the blessing. */
    private static boolean survivesDeath(GameTestHelper helper) {
        ServerPlayer player = ClaimTests.player(helper);
        Blessings.bless(player, Blessing.WARD);
        NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().generic()));
        // Dying clears a player's effects, and a new player gets only this part of the old one's data.
        ServerPlayer again = ClaimTests.player(helper);
        again.getPersistentData().put(Player.PERSISTED_NBT_TAG, player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).copy());
        player.discard();
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(again, false));
        boolean kept = Blessings.has(again, Blessing.WARD);
        again.discard();
        return kept;
    }

    private static Place place(int n) {
        return new Place(Level.OVERWORLD, ResourceLocation.fromNamespaceAndPath(Bobquest.MODID, "bandit_camp"), n);
    }
}
