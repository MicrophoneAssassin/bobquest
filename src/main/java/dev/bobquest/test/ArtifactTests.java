package dev.bobquest.test;

import java.util.List;
import java.util.Map;

import dev.bobquest.Bobquest;
import dev.bobquest.artifact.Artifact;
import dev.bobquest.artifact.ArtifactCarrying;
import dev.bobquest.artifact.ArtifactHunt;
import dev.bobquest.artifact.ArtifactPerks;
import dev.bobquest.artifact.ArtifactPlaces;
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
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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

    /** The first loot chest opened in a far tower is the search there. */
    @GameTest(template = "empty_camp", batch = "artifact_chests", timeoutTicks = 400)
    public static void farTowersMayHoldTheBoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArtifactHunt hunt = ArtifactHunt.get(level.getServer());
        Artifact boot = Artifact.WAYFARERS_BOOT;
        CastleTests.build(helper, Direction.NORTH);
        BlockPos spawn = level.getSharedSpawnPos();
        float angle = level.getSharedSpawnAngle();
        EncounterTests.inTower(helper, (tower, player) -> {
            BlockPos chest = tower.door().south(2).east();
            hunt.makeSure(boot);
            try {
                level.setDefaultSpawnPos(chest.offset(ArtifactPlaces.FAR - 10, 0, 0), angle);
                openChest(player, chest, true);
                helper.assertFalse(ArtifactCarrying.carries(player, boot), "not in a tower near the spawn");
                level.setDefaultSpawnPos(chest.offset(ArtifactPlaces.FAR + 10, 0, 0), angle);
                openChest(player, chest, false);
                helper.assertFalse(ArtifactCarrying.carries(player, boot), "not in a chest without loot of its own");
                openChest(player, chest, true);
                helper.assertTrue(ArtifactCarrying.carries(player, boot), "in a far tower's chest");
                helper.assertTrue(hunt.isOut(boot), "it's out");
                player.getInventory().clearContent();
                openChest(player, chest, true);
                helper.assertFalse(ArtifactCarrying.carries(player, boot), "only one");
            } finally {
                level.setDefaultSpawnPos(spawn, angle);
                level.removeBlock(chest, false);
                hunt.reset(boot);
            }
        });
        CastleTests.done(helper);
    }

    private static void openChest(ServerPlayer player, BlockPos pos, boolean loot) {
        ServerLevel level = player.serverLevel();
        level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        if (loot) {
            ((ChestBlockEntity) level.getBlockEntity(pos)).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1L);
        }
        player.setPos(pos.getX() - 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setGameMode(GameType.SURVIVAL);
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        player.closeContainer();
    }

    /** Which places hold the others, and the elder guardian, which needs no chest. */
    @GameTest(template = "empty", batch = "artifact_places", timeoutTicks = 400)
    public static void eachArtifactHasItsPlaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArtifactHunt hunt = ArtifactHunt.get(level.getServer());
        CastleTests.build(helper, Direction.NORTH);
        ServerPlayer player = ClaimTests.player(helper);
        DiscoveryTests.inStructure(helper, player, BuiltinStructures.FORTRESS, () -> {
            ArtifactPlaces.Likely likely = ArtifactPlaces.at(level, player.blockPosition());
            helper.assertTrue(likely != null && likely.artifact() == Artifact.CINDER_HEART, "the heart in a fortress, got " + likely);
        });
        DiscoveryTests.inStructure(helper, player, BuiltinStructures.SWAMP_HUT, () ->
                helper.assertTrue(ArtifactPlaces.at(level, player.blockPosition()) == null, "nothing in a hut"));
        DiscoveryTests.inStructure(helper, player, BuiltinStructures.OCEAN_RUIN_COLD, () -> {
            ArtifactPlaces.Likely likely = ArtifactPlaces.at(level, player.blockPosition().below(30));
            helper.assertTrue(likely != null && likely.artifact() == Artifact.DROWNED_BELL, "the bell in a ruin, also if it sank, got " + likely);
            hunt.makeSure(Artifact.DROWNED_BELL);
            ElderGuardian elder = EntityType.ELDER_GUARDIAN.create(level);
            elder.setPos(player.position());
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(elder, level.damageSources().generic()));
            List<ItemEntity> bells = level.getEntitiesOfClass(ItemEntity.class, elder.getBoundingBox().inflate(3),
                    item -> Artifact.of(item.getItem()) == Artifact.DROWNED_BELL);
            helper.assertValueEqual(bells.size(), 1, "bells dropped by an elder guardian");
            hunt.reset(Artifact.DROWNED_BELL);
            bells.forEach(ItemEntity::discard);
        });
        for (var place : Map.of(BuiltinStructures.END_CITY, Artifact.HOLLOW_STAR, BuiltinStructures.OCEAN_MONUMENT, Artifact.DROWNED_BELL).entrySet()) {
            helper.assertTrue(level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(place.getKey())
                    .is(TagKey.create(Registries.STRUCTURE, Bobquest.id("artifact/" + place.getValue().id()))), place.getKey() + " may hold its artifact");
        }
        player.discard();
        CastleTests.done(helper);
    }

    @GameTest(template = "empty", batch = "artifact_attributes", timeoutTicks = 400)
    public static void statuesChangeWhatPlayersCanDo(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CastleTests.build(helper, Direction.NORTH);
        ServerPlayer player = ClaimTests.player(helper);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.DIRT_PATH);
        BlockPos path = helper.absolutePos(new BlockPos(1, 1, 1));
        player.setPos(path.getX() + 0.5, path.getY() + 15 / 16.0, path.getZ() + 0.5);
        player.setOnGround(true);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        List<Artifact> four = List.of(Artifact.DROWNED_BELL, Artifact.WAYFARERS_BOOT, Artifact.CINDER_HEART, Artifact.HOLLOW_STAR);

        ArtifactPerks.refresh(player);
        near(helper, player, Attributes.MOVEMENT_SPEED, speed, "nothing without the boot");
        four.forEach(artifact -> CastleService.setArtifact(server, artifact, "Bob", List.of()));
        ArtifactPerks.refresh(player);
        ArtifactPerks.refresh(player);
        near(helper, player, Attributes.OXYGEN_BONUS, 1, "bell: longer breath");
        near(helper, player, Attributes.BURNING_TIME, 0.5, "heart: shorter fires");
        near(helper, player, Attributes.FALL_DAMAGE_MULTIPLIER, 0.5, "star: softer falls");
        near(helper, player, Attributes.MOVEMENT_SPEED, speed * (1 + ArtifactPerks.PATH_SPEED), "boot: faster on a path");

        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        player.setPos(path.getX() + 0.5, path.getY() + 1, path.getZ() + 0.5);
        player.setOnGround(false);
        ArtifactPerks.refresh(player);
        near(helper, player, Attributes.MOVEMENT_SPEED, speed * (1 + ArtifactPerks.PATH_SPEED), "still fast in the middle of a jump");
        player.setOnGround(true);
        ArtifactPerks.refresh(player);
        near(helper, player, Attributes.MOVEMENT_SPEED, speed, "not on stone");

        four.forEach(artifact -> CastleService.setArtifact(server, artifact, null, List.of()));
        ArtifactPerks.refresh(player);
        near(helper, player, Attributes.OXYGEN_BONUS, 0, "gone with the statue");
        player.discard();
        CastleTests.done(helper);
    }

    private static void near(GameTestHelper helper, ServerPlayer player, Holder<Attribute> attribute, double wanted, String what) {
        double value = player.getAttributeValue(attribute);
        helper.assertTrue(Math.abs(value - wanted) < 1e-6, what + ": wanted " + wanted + ", got " + value);
    }

    private static Place place(int n) {
        return new Place(Level.OVERWORLD, ResourceLocation.fromNamespaceAndPath(Bobquest.MODID, "bandit_camp"), n);
    }
}
