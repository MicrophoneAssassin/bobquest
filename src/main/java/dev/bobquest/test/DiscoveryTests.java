package dev.bobquest.test;

import java.util.HashMap;
import java.util.Map;

import dev.bobquest.Bobquest;
import dev.bobquest.command.SpawnCommand;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.discovery.Place;
import dev.bobquest.encounter.EncounterData;
import dev.bobquest.encounter.EncounterService;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class DiscoveryTests {

    @GameTest(template = "empty")
    public static void enteringAStructureDiscoversItOnce(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        inStructure(helper, player, BuiltinStructures.SWAMP_HUT, () -> {
            helper.assertTrue(Discovery.check(player), "first visit discovers the hut");
            helper.assertFalse(Discovery.check(player), "second visit does not");
            Place place = Discovery.data(player).places().get(0);
            helper.assertValueEqual(place.structure(), BuiltinStructures.SWAMP_HUT.location(), "recorded structure");
            helper.assertValueEqual(place.dimension(), Level.OVERWORLD, "recorded dimension");
        });
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void smallStructuresAreNotPlaces(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        inStructure(helper, player, BuiltinStructures.BURIED_TREASURE, () ->
                helper.assertFalse(Discovery.check(player), "buried treasure isn't discoverable"));
        helper.assertTrue(Discovery.data(player).places().isEmpty(), "nothing recorded");
        helper.succeed();
    }

    /** /bobquest spawn records what it builds, so it counts as a real place, and doesn't build over the last one. */
    @GameTest(template = "empty")
    public static void spawnedPlacesAreReal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Structure camp = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Bobquest.id("bandit_camp"));
        // Away from the other tests
        BlockPos from = helper.absolutePos(BlockPos.ZERO).offset(3000, 0, 3000);
        StructureStart first = SpawnCommand.build(level, camp, from, 0);
        StructureStart second = SpawnCommand.build(level, camp, from, 0);
        try {
            helper.assertTrue(first != null && second != null, "both camps built");
            helper.assertFalse(first.getBoundingBox().intersects(second.getBoundingBox()), "camps stand apart");
            ServerPlayer player = MockPlayers.join(helper);
            BlockPos inside = first.getPieces().get(0).getBoundingBox().getCenter();
            player.setPos(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
            helper.assertTrue(Discovery.check(player), "the camp can be discovered");
            helper.assertValueEqual(Discovery.data(player).places().get(0).structure(), Bobquest.id("bandit_camp"), "recorded as a camp");

            Place place = Discovery.data(player).places().get(0);
            EncounterService.check(player);
            var site = EncounterData.get(level.getServer()).site(place);
            AABB area = AABB.of(first.getBoundingBox());
            boolean guarded = site != null && site.status() == EncounterData.Status.GUARDED
                    && !level.getEntitiesOfClass(Mob.class, area, EncounterService::isGuard).isEmpty();
            level.getEntitiesOfClass(Mob.class, area, EncounterService::isGuard).forEach(Mob::discard);
            EncounterData.get(level.getServer()).forget(place);
            player.discard();
            helper.assertTrue(guarded, "the camp gets its guards");
        } finally {
            // The test world is kept, so make room for the next run.
            for (StructureStart start : new StructureStart[]{first, second}) {
                if (start != null) {
                    start.getBoundingBox().intersectingChunks().forEach(c -> level.getChunk(c.x, c.z).setAllReferences(new HashMap<>()));
                    level.getChunk(start.getChunkPos().x, start.getChunkPos().z).setAllStarts(new HashMap<>());
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void eachVillageIsItsOwnPlace(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper);
        ResourceLocation village = BuiltinStructures.VILLAGE_PLAINS.location();
        helper.assertTrue(Discovery.discover(player, new Place(Level.OVERWORLD, village, ChunkPos.asLong(0, 0))), "first village");
        helper.assertTrue(Discovery.discover(player, new Place(Level.OVERWORLD, village, ChunkPos.asLong(40, 0))), "second village");
        helper.assertFalse(Discovery.discover(player, new Place(Level.OVERWORLD, village, ChunkPos.asLong(0, 0))), "first again");
        helper.assertValueEqual(Discovery.data(player).places().size(), 2, "two places");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void placesHaveNames(GameTestHelper helper) {
        var named = (TranslatableContents) Place.name(BuiltinStructures.SWAMP_HUT.location()).getContents();
        helper.assertValueEqual(named.getKey(), "place.minecraft.swamp_hut", "lang key");
        helper.assertValueEqual(Place.name(Bobquest.id("old_mill")).getString(), "Old Mill", "fallback name");
        helper.succeed();
    }

    /**
     * Generates a structure's layout at the test's chunk and records it in the chunk the way world
     * generation does (without placing blocks), stands the player in its first piece, runs the check,
     * and then puts the chunk's structure records back.
     */
    static void inStructure(GameTestHelper helper, ServerPlayer player, ResourceKey<Structure> key, Runnable check) {
        ServerLevel level = helper.getLevel();
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(key);
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        ChunkPos chunkPos = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        StructureStart start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(),
                level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(), chunkPos, 0, level, biome -> true);
        helper.assertTrue(start.isValid(), "structure generated");
        BlockPos inside = start.getPieces().get(0).getBoundingBox().getCenter();
        ChunkAccess startChunk = level.getChunk(chunkPos.x, chunkPos.z);
        ChunkAccess hereChunk = level.getChunk(inside);
        Map<Structure, StructureStart> oldStarts = new HashMap<>(startChunk.getAllStarts());
        Map<Structure, LongSet> oldReferences = new HashMap<>(hereChunk.getAllReferences());
        try {
            startChunk.setStartForStructure(structure, start);
            hereChunk.addReferenceForStructure(structure, chunkPos.toLong());
            player.setPos(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
            check.run();
        } finally {
            startChunk.setAllStarts(oldStarts);
            hereChunk.setAllReferences(oldReferences);
        }
    }
}
