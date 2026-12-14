package dev.bobquest.test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.economy.CoinLootModifier;
import dev.bobquest.economy.Coins;
import dev.bobquest.encounter.Encounter;
import dev.bobquest.encounter.EncounterData;
import dev.bobquest.encounter.EncounterData.Site;
import dev.bobquest.encounter.EncounterData.Status;
import dev.bobquest.encounter.EncounterService;
import dev.bobquest.encounter.Encounters;
import dev.bobquest.encounter.SpotFinder;
import dev.bobquest.encounter.StashBlock;
import dev.bobquest.gear.Unique;
import dev.bobquest.gear.UniqueDrops;
import dev.bobquest.history.ServerHistory;
import dev.bobquest.perk.PerkSupport;
import dev.bobquest.refill.Refills;
import dev.bobquest.refill.Tries;
import dev.bobquest.network.JournalStatePayload;
import dev.bobquest.registry.ModBlocks;
import dev.bobquest.structure.gen.BuildingPlacer;
import dev.bobquest.structure.gen.BuildingType;
import dev.bobquest.structure.gen.GeneratedBuildingPiece;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
// The shipped encounters guard other mods' structures, so these put one on our own watchtower.
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class EncounterTests {
    private static final ResourceLocation WATCHTOWER = Bobquest.id("ruined_watchtower");
    private static final ResourceLocation GRAVEYARD = Bobquest.id("graveyard");

    @GameTest(template = "empty_pair", batch = "encounterOnce")
    public static void guardsAreSetOnceInsideTheStructure(GameTestHelper helper) {
        inTower(helper, (tower, player) -> {
            EncounterService.check(player);
            Site site = tower.site();
            helper.assertTrue(site != null && site.status() == Status.GUARDED, "the tower is guarded");
            List<Mob> guards = tower.guards();
            Encounter encounter = Encounters.get(GRAVEYARD);
            int most = encounter.maxGuards() + 1 + 3;
            helper.assertTrue(guards.size() > encounter.minGuards() && guards.size() <= most, "leader and guards, got " + guards.size());
            for (Mob guard : guards) {
                helper.assertTrue(helper.getLevel().noCollision(guard), guard + " has room");
                helper.assertTrue(guard.isPersistenceRequired(), "guards don't despawn");
            }
            Mob leader = tower.leader();
            helper.assertTrue(leader != null && leader.hasCustomName(), "the leader has a name");
            helper.assertTrue(encounter.leaderNames().contains(leader.getCustomName().getString()), "from the list");
            helper.assertValueEqual(site.leaderName(), leader.getCustomName().getString(), "the same name on the stash");
            helper.assertTrue(helper.getLevel().getBlockState(site.stash()).is(ModBlocks.STASH.get()), "the stash is placed");
            helper.assertTrue(site.stash().getY() > tower.door.getY() + 4, "up the ladder, away from the door");

            EncounterService.check(player);
            helper.assertValueEqual(tower.guards().size(), guards.size(), "a second check adds nobody");
            guards.stream().filter(g -> g != leader).forEach(LivingEntity::kill);
            EncounterService.check(player);
            helper.assertValueEqual(tower.living(), 1L, "dead guards stay dead");
        });
        helper.succeed();
    }

    @GameTest(template = "empty_pair", batch = "encounterClear")
    public static void theStashOpensWhenTheLeaderDies(GameTestHelper helper) {
        inTower(helper, (tower, player) -> {
            ServerLevel level = helper.getLevel();
            EncounterService.check(player);
            Site site = tower.site();
            Discovery.discover(player, tower.place);
            tower.guards().stream().filter(g -> g != tower.leader()).forEach(LivingEntity::kill);
            helper.assertTrue(EncounterService.openShare(level, site, player) == null, "sealed while the leader lives");
            helper.assertTrue(level.getBlockState(site.stash()).getValue(StashBlock.LOCKED), "and looks it");
            helper.assertFalse(JournalStatePayload.of(player, JournalStatePayload.SYNC).places().getFirst().cleared(), "journal: not cleared");

            tower.leader().kill();
            helper.assertValueEqual(site.status(), Status.CLEARED, "cleared");
            helper.assertFalse(level.getBlockState(site.stash()).getValue(StashBlock.LOCKED), "the stash opens");
            helper.assertTrue(JournalStatePayload.of(player, JournalStatePayload.SYNC).places().getFirst().cleared(), "journal: cleared");
            EncounterService.check(player);
            helper.assertValueEqual(tower.living(), 0L, "nobody comes back");

            SimpleContainer mine = EncounterService.openShare(level, site, player);
            helper.assertFalse(mine.isEmpty(), "there is loot");
            helper.assertTrue(mine.getItems().stream().mapToInt(Coins::value).sum() > 0, "with coins");
            ServerPlayer friend = MockPlayers.join(helper);
            helper.assertFalse(friend.getUUID().equals(player.getUUID()), "two different players");
            mine.clearContent();
            helper.assertFalse(EncounterService.openShare(level, site, friend).isEmpty(), "a friend has their own share");
            helper.assertTrue(EncounterService.openShare(level, site, player).isEmpty(), "mine isn't refilled");
        });
        helper.succeed();
    }

    @GameTest(template = "empty_pair", batch = "encounterVanish")
    public static void aVanishedLeaderIsPutBack(GameTestHelper helper) {
        inTower(helper, (tower, player) -> {
            EncounterService.check(player);
            Mob first = tower.leader();
            first.discard();
            helper.assertValueEqual(tower.site().status(), Status.GUARDED, "vanishing isn't dying");
            EncounterService.check(player);
            Mob second = tower.leader();
            helper.assertTrue(second != null && second != first, "a new leader stands there");
            helper.assertValueEqual(second.getCustomName().getString(), first.getCustomName().getString(), "with the same name");
            second.kill();
            helper.assertValueEqual(tower.site().status(), Status.CLEARED, "and can be beaten");
        });
        helper.succeed();
    }

    @GameTest(template = "empty_pair", batch = "encounterDanger")
    public static void guardsAndLootGrowWithDanger(GameTestHelper helper) {
        Encounter encounter = Encounters.get(GRAVEYARD);
        RandomSource random = RandomSource.create(7);
        for (int i = 0; i < 50; i++) {
            int near = encounter.guardCount(1, random), far = encounter.guardCount(4, random);
            helper.assertTrue(near >= encounter.minGuards() && near <= encounter.maxGuards(), "near count " + near);
            helper.assertTrue(far >= encounter.minGuards() + 3 && far <= encounter.maxGuards() + 3, "far count " + far);
        }
        helper.assertValueEqual(encounter.lootAt(1), encounter.loot().getFirst(), "near loot");
        helper.assertValueEqual(encounter.lootAt(2), encounter.loot().get(1), "middle loot");
        helper.assertValueEqual(encounter.lootAt(4), encounter.loot().getLast(), "far loot");
        inTower(helper, (tower, player) -> {
            float near = tower.leaderHealthAt(1), far = tower.leaderHealthAt(4);
            double expected = 1 + 3 * EncounterService.HEALTH_PER_STEP;
            helper.assertTrue(Math.abs(far / near - expected) < 0.01, "health grows by " + expected + ", got " + near + " to " + far);

            player.invulnerableTime = 0;
            Mob leader = tower.leader();
            var event = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(player.damageSources().mobAttack(leader), 10));
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 10 * (1 + 3 * EncounterService.DAMAGE_PER_STEP)) < 0.01, "damage grows, got " + event.getAmount());
        });
        helper.succeed();
    }

    @GameTest(template = "empty_pair", batch = "encounterSave")
    public static void encountersSurviveARestart(GameTestHelper helper) {
        inTower(helper, (tower, player) -> {
            ServerLevel level = helper.getLevel();
            EncounterService.check(player);
            Site before = tower.site();
            EncounterData data = EncounterData.get(level.getServer());
            Site loaded = EncounterData.load(data.save(new CompoundTag(), level.registryAccess()), level.registryAccess()).site(tower.place);
            helper.assertValueEqual(loaded.status(), Status.GUARDED, "status");
            helper.assertValueEqual(loaded.stash(), before.stash(), "stash");
            helper.assertValueEqual(loaded.leader(), before.leader(), "leader");
            helper.assertValueEqual(loaded.leaderName(), before.leaderName(), "leader's name");

            tower.leader().kill();
            SimpleContainer share = EncounterService.openShare(level, before, player);
            share.clearContent();
            share.setItem(5, new ItemStack(Blocks.STONE, 3));
            loaded = EncounterData.load(data.save(new CompoundTag(), level.registryAccess()), level.registryAccess()).site(tower.place);
            helper.assertValueEqual(loaded.status(), Status.CLEARED, "cleared");
            helper.assertValueEqual(loaded.share(player.getUUID()).getItem(5).getCount(), 3, "what was left in the stash");
            helper.assertTrue(loaded.share(player.getUUID()).getItem(0).isEmpty(), "what was taken stays taken");
        });
        helper.succeed();
    }

    /** Guards, a new share for everyone and a smaller second chance at a unique, while what was left in the stash stays. */
    @GameTest(template = "empty_pair", batch = "encounterRefill")
    public static void aClearedPlaceRefills(GameTestHelper helper) {
        inTower(helper, (tower, player) -> {
            ServerLevel level = helper.getLevel();
            ServerPlayer friend = MockPlayers.join(helper);
            try {
                EncounterService.check(player);
                Site site = tower.site();
                BlockPos stash = site.stash();
                tower.guards().forEach(LivingEntity::kill);
                PerkSupport.forcedRolls = false;
                SimpleContainer mine = EncounterService.openShare(level, site, player);
                mine.clearContent();
                mine.setItem(UniqueDrops.SLOT, new ItemStack(Blocks.SPONGE, 3));
                PerkSupport.forcedRolls = true;
                helper.assertValueEqual(uniques(EncounterService.openShare(level, site, friend)), 1L, "the friend's first unique");
                EncounterService.openShare(level, site, friend).clearContent();

                BlockPos away = tower.door.north(26);
                friend.setPos(away.getX(), away.getY(), away.getZ());
                player.setPos(away.getX(), away.getY(), away.getZ());
                EncounterService.check(player);
                helper.assertValueEqual(site.status(), Status.CLEARED, "too early");
                Refills.skipWait(level.getServer());
                player.setPos(tower.door.getX(), tower.door.getY(), tower.door.getZ() - 5);
                EncounterService.check(player);
                helper.assertValueEqual(site.status(), Status.CLEARED, "not while somebody is there");
                player.setPos(away.getX(), away.getY(), away.getZ());
                EncounterService.check(player);
                helper.assertValueEqual(site.status(), Status.GUARDED, "guarded again");
                helper.assertTrue(tower.living() > Encounters.get(GRAVEYARD).minGuards(), "with guards and a leader, got " + tower.living());
                helper.assertTrue(stash.equals(site.stash()) && level.getBlockState(stash).getValue(StashBlock.LOCKED), "the same stash, sealed");
                helper.assertTrue(EncounterService.openShare(level, site, player) == null, "for everyone");

                EncounterData data = EncounterData.get(level.getServer());
                Site loaded = EncounterData.load(data.save(new CompoundTag(), level.registryAccess()), level.registryAccess()).site(tower.place);
                helper.assertValueEqual(loaded.share(player.getUUID()).getItem(UniqueDrops.SLOT).getCount(), 3, "what was left, after a restart");
                helper.assertValueEqual(loaded.tries().chance(player.getUUID()), Tries.LATER_CHANCE, "a second chance, after a restart");
                helper.assertValueEqual(loaded.tries().chance(friend.getUUID()), 0.0, "none for the one who has it, after a restart");

                tower.leader().kill();
                helper.assertValueEqual(ServerHistory.get(level.getServer()).clears(tower.place).times(), 2, "clears");
                SimpleContainer theirs = EncounterService.openShare(level, site, friend);
                helper.assertTrue(!theirs.isEmpty() && uniques(theirs) == 0, "new loot for the friend, but no second unique");
                mine = EncounterService.openShare(level, site, player);
                helper.assertValueEqual(uniques(mine), 1L, "the unique found on the second try");
                helper.assertValueEqual(mine.countItem(Blocks.SPONGE.asItem()) + player.getInventory().countItem(Blocks.SPONGE.asItem()), 3, "what was left is still there");
            } finally {
                PerkSupport.forcedRolls = null;
                friend.discard();
            }
        });
        helper.succeed();
    }

    private static long uniques(SimpleContainer share) {
        return share.getItems().stream().filter(stack -> Unique.of(stack) != null).count();
    }

    /** A closed hut and an open one: only the open one's floor counts, and neither roof does. */
    @GameTest(template = "empty_pair")
    public static void spotsCanBeWalkedTo(GameTestHelper helper) {
        for (int x = 0; x < 40; x++) {
            for (int z = 0; z < 20; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        for (int hut : new int[] {6, 14}) {
            for (int x = hut; x < hut + 5; x++) {
                for (int z = 6; z < 11; z++) {
                    for (int y = 2; y <= 5; y++) {
                        boolean wall = x == hut || x == hut + 4 || z == 6 || z == 10 || y == 5;
                        helper.setBlock(x, y, z, wall ? Blocks.STONE : Blocks.AIR);
                    }
                }
            }
        }
        helper.setBlock(16, 2, 6, Blocks.AIR);
        helper.setBlock(16, 3, 6, Blocks.AIR);
        BoundingBox box = BoundingBox.fromCorners(helper.absolutePos(new BlockPos(6, 1, 6)), helper.absolutePos(new BlockPos(18, 5, 10)));
        Set<BlockPos> spots = new HashSet<>();
        new SpotFinder(helper.getLevel(), List.of(box)).find(null).forEach(s -> spots.add(s.pos()));
        helper.assertTrue(spots.contains(helper.absolutePos(new BlockPos(16, 2, 8))), "the open hut's floor");
        helper.assertFalse(spots.contains(helper.absolutePos(new BlockPos(8, 2, 8))), "not the sealed hut's");
        helper.assertFalse(spots.contains(helper.absolutePos(new BlockPos(8, 6, 8))), "not a roof");
        Set<BlockPos> blocked = new HashSet<>();
        new SpotFinder(helper.getLevel(), List.of(box)).find(helper.absolutePos(new BlockPos(16, 2, 6))).forEach(s -> blocked.add(s.pos()));
        helper.assertFalse(blocked.contains(helper.absolutePos(new BlockPos(16, 2, 8))), "a stash in the doorway would shut it");
        helper.succeed();
    }

    /** What ships for the optional mods, which aren't installed here: it loads, and it does nothing without them. */
    @GameTest(template = "empty")
    public static void optionalModsAreHookedUp(GameTestHelper helper) {
        for (String id : List.of("structory:graveyard", "structory:abandoned_camp", "structory_towers:pillager_lookout")) {
            ResourceLocation encounter = Encounters.guarding(ResourceLocation.parse(id));
            helper.assertTrue(encounter != null, id + " is guarded");
            for (ResourceKey<LootTable> loot : Encounters.get(encounter).loot()) {
                helper.assertTrue(helper.getLevel().getServer().reloadableRegistries().getLootTable(loot) != LootTable.EMPTY, loot + " exists");
                helper.assertTrue(CoinLootModifier.isChest(loot.location()), loot + " gets coins");
            }
            helper.assertFalse(Place.name(ResourceLocation.parse(id)).getString().isEmpty(), id + " has a name");
        }
        helper.assertTrue(CoinLootModifier.isChest(ResourceLocation.parse("betterdungeons:zombie_dungeon/chests/special")), "YUNG's chests get coins");
        helper.assertTrue(CoinLootModifier.isChest(ResourceLocation.parse("structory:harvest/graveyard2")), "Structory's chests get coins");
        helper.assertTrue(CoinLootModifier.isChest(ResourceLocation.parse("minecraft:chests/simple_dungeon")), "vanilla chests still do");
        helper.assertTrue(CoinLootModifier.isChest(ResourceLocation.parse("nova_structures:chests/stray_fort_tresure")), "Dungeons and Taverns' do");
        helper.assertTrue(CoinLootModifier.isChest(ResourceLocation.parse("kaisyn:outpost/common/armory")), "Towns and Towers' outposts do");
        helper.assertTrue(CoinLootModifier.isChest(ResourceLocation.parse("kaisyn:village/village_swamp_house")), "and its villages");
        helper.assertFalse(CoinLootModifier.isChest(ResourceLocation.parse("kaisyn:archeology/forest_ruins_rare")), "but not its digging");
        helper.assertFalse(CoinLootModifier.isChest(ResourceLocation.parse("minecraft:entities/zombie")), "mobs don't");
        var structures = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        helper.assertTrue(structures.getTag(Discovery.DISCOVERABLE).orElseThrow().size() > 20, "the tag loads with the mods missing");
        helper.succeed();
    }

    /** The kinds in tools/structures.py: each tag loads without the optional mods, and nothing has two kinds. */
    @GameTest(template = "empty")
    public static void placesHaveOneKind(GameTestHelper helper) {
        var structures = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        Map<Holder<Structure>, String> kinds = new HashMap<>();
        for (String kind : List.of("dungeons", "taverns", "towers", "settlements", "ocean_structures")) {
            var tag = structures.getTag(TagKey.create(Registries.STRUCTURE, Bobquest.id(kind)));
            helper.assertTrue(tag.isPresent(), kind + " loads");
            // Only Dungeons and Taverns has taverns.
            helper.assertTrue(kind.equals("taverns") || tag.get().size() > 0, kind + " has vanilla places");
            for (Holder<Structure> structure : tag.get()) {
                String other = kinds.put(structure, kind);
                helper.assertTrue(other == null, structure + " is in both " + other + " and " + kind);
                helper.assertTrue(structure.is(Discovery.DISCOVERABLE), structure + " can be discovered");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void watchtowersNoLongerGenerate(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        helper.assertTrue(access.registryOrThrow(Registries.STRUCTURE).containsKey(WATCHTOWER), "old worlds still know the structure");
        boolean spread = access.registryOrThrow(Registries.STRUCTURE_SET).stream().flatMap(set -> set.structures().stream())
                .anyMatch(entry -> entry.structure().is(WATCHTOWER));
        helper.assertFalse(spread, "no structure set spreads it");
        helper.succeed();
    }

    // ---- Helpers ----

    interface TowerTest {
        void run(Tower tower, ServerPlayer player);
    }

    /** An intact watchtower recorded in its chunk the way world generation does, guarded by the graveyard encounter. */
    record Tower(ServerLevel level, Place place, GeneratedBuildingPiece piece, BlockPos door) {
        Site site() {
            return EncounterData.get(level.getServer()).site(place);
        }

        List<Mob> guards() {
            return level.getEntitiesOfClass(Mob.class, AABB.of(piece.getBoundingBox()).inflate(8), EncounterService::isGuard);
        }

        long living() {
            return guards().stream().filter(LivingEntity::isAlive).count();
        }

        Mob leader() {
            return site().leader() != null && level.getEntity(site().leader()) instanceof Mob mob ? mob : null;
        }

        void clean() {
            guards().forEach(Mob::discard);
            if (site() != null) {
                level.setBlockAndUpdate(site().stash(), Blocks.AIR.defaultBlockState());
                EncounterData.get(level.getServer()).forget(place);
            }
            ServerHistory.get(level.getServer()).forget(place);
        }

        float leaderHealthAt(int danger) {
            clean();
            EncounterService.setUp(level, place, GRAVEYARD, List.of(piece.getBoundingBox()), danger);
            return leader().getMaxHealth();
        }
    }

    static void inTower(GameTestHelper helper, TowerTest test) {
        helper.forEveryBlockInStructure(pos -> {
            if (pos.getY() <= 2) {
                helper.setBlock(pos, Blocks.STONE);
            }
        });
        ServerLevel level = helper.getLevel();
        BlockPos door = helper.absolutePos(new BlockPos(20, 3, 5));
        var layout = BuildingPlacer.layout(BuildingPlacer.blueprint(BuildingType.WATCHTOWER, 5, 0), door, Direction.NORTH);
        var piece = new GeneratedBuildingPiece(BuildingType.WATCHTOWER, 5, door, Direction.NORTH, 0, BuildingType.WATCHTOWER.processors(), layout);
        ChunkPos chunkPos = new ChunkPos(door);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), BoundingBox.infinite(), chunkPos, door);

        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(WATCHTOWER);
        ChunkAccess chunk = level.getChunk(chunkPos.x, chunkPos.z);
        Map<Structure, StructureStart> oldStarts = new HashMap<>(chunk.getAllStarts());
        // Every chunk the tower touches refers to it, as in a generated world; tests land anywhere on the chunk grid.
        Map<ChunkAccess, Map<Structure, LongSet>> oldReferences = new HashMap<>();
        piece.getBoundingBox().intersectingChunks().forEach(c -> {
            ChunkAccess touched = level.getChunk(c.x, c.z);
            Map<Structure, LongSet> old = new HashMap<>();
            touched.getAllReferences().forEach((s, refs) -> old.put(s, new LongOpenHashSet(refs)));
            oldReferences.put(touched, old);
        });
        Tower tower = new Tower(level, new Place(level.dimension(), WATCHTOWER, chunkPos.toLong()), piece, door);
        // Stand-ins other tests left behind would keep the place from refilling. Every test here has a batch of its own.
        List.copyOf(level.players()).stream().filter(p -> p.blockPosition().closerThan(door, 100)).forEach(ServerPlayer::discard);
        ServerPlayer player = MockPlayers.join(helper);
        try {
            chunk.setStartForStructure(structure, new StructureStart(structure, chunkPos, 0, new PiecesContainer(List.of(piece))));
            oldReferences.keySet().forEach(c -> c.addReferenceForStructure(structure, chunkPos.toLong()));
            Encounters.attach(WATCHTOWER, GRAVEYARD);
            player.setPos(door.getX() + 0.5, door.getY(), door.getZ() - 1.5);
            tower.clean();
            test.run(tower, player);
        } finally {
            Encounters.attach(WATCHTOWER, null);
            tower.clean();
            chunk.setAllStarts(oldStarts);
            oldReferences.forEach(ChunkAccess::setAllReferences);
            player.discard();
        }
    }
}
