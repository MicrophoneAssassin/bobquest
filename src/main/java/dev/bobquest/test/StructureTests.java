package dev.bobquest.test;

import java.util.List;
import java.util.Map;

import dev.bobquest.Bobquest;
import dev.bobquest.discovery.Discovery;
import dev.bobquest.structure.BiomePaletteProcessor;
import dev.bobquest.structure.BlockSwaps;
import dev.bobquest.structure.ChestLootProcessor;
import dev.bobquest.structure.WeatheringProcessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

// Run with: gradlew runGameTestServer
@GameTestHolder(Bobquest.MODID)
@PrefixGameTestTemplate(false)
public class StructureTests {
    private static final ResourceKey<Structure> WATCHTOWER = ResourceKey.create(Registries.STRUCTURE, Bobquest.id("ruined_watchtower"));
    private static final ResourceKey<LootTable> RUINS = ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id("chests/ruins"));

    @GameTest(template = "empty")
    public static void swapsKeepTheBlocksShape(GameTestHelper helper) {
        BlockState stairs = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.TOP);
        BlockState swapped = BlockSwaps.swap(stairs, Map.of("oak", "spruce"));
        helper.assertTrue(swapped.is(Blocks.SPRUCE_STAIRS), "oak stairs become spruce stairs");
        helper.assertValueEqual(swapped.getValue(StairBlock.FACING), Direction.EAST, "facing kept");
        helper.assertValueEqual(swapped.getValue(StairBlock.HALF), Half.TOP, "half kept");
        helper.assertTrue(BlockSwaps.swap(Blocks.DARK_OAK_PLANKS.defaultBlockState(), Map.of("oak", "spruce")).is(Blocks.DARK_OAK_PLANKS),
                "no dark spruce, so dark oak stays");
        helper.assertTrue(BlockSwaps.swap(Blocks.STONE_BRICK_WALL.defaultBlockState(), Map.of("stone_bricks", "cut_sandstone", "stone_brick", "sandstone"))
                .is(Blocks.SANDSTONE_WALL), "only whole words match");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void palettesFollowTheBiome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        Holder<Biome> here = level.getUncachedNoiseBiome(QuartPos.fromBlock(origin.getX()), QuartPos.fromBlock(origin.getY()),
                QuartPos.fromBlock(origin.getZ()));
        Holder<Biome> elsewhere = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID);
        helper.assertFalse(here.is(Biomes.THE_VOID), "test biome isn't the void");
        var palette = new BiomePaletteProcessor(List.of(
                new BiomePaletteProcessor.Palette(HolderSet.direct(elsewhere), Map.of("oak", "birch")),
                new BiomePaletteProcessor.Palette(HolderSet.direct(here), Map.of("oak", "spruce"))));
        List<StructureBlockInfo> placed = palette.finalizeProcessing(level, origin, origin, List.of(),
                List.of(info(origin, Blocks.OAK_PLANKS), info(origin.above(), Blocks.COBBLESTONE)), new StructurePlaceSettings());
        helper.assertTrue(placed.get(0).state().is(Blocks.SPRUCE_PLANKS), "this biome's palette applies");
        helper.assertTrue(placed.get(1).state().is(Blocks.COBBLESTONE), "blocks the palette doesn't name stay");

        var otherOnly = new BiomePaletteProcessor(List.of(new BiomePaletteProcessor.Palette(HolderSet.direct(elsewhere), Map.of("oak", "birch"))));
        helper.assertTrue(otherOnly.finalizeProcessing(level, origin, origin, List.of(), List.of(info(origin, Blocks.OAK_PLANKS)),
                new StructurePlaceSettings()).get(0).state().is(Blocks.OAK_PLANKS), "other biomes' palettes don't apply");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void weatheringAgesStoneAndBreaksWindows(GameTestHelper helper) {
        int mossy = 0;
        int broken = 0;
        RandomSource random = RandomSource.create(42);
        for (int i = 0; i < 200; i++) {
            if (WeatheringProcessor.age(Blocks.COBBLESTONE.defaultBlockState(), 1, random).is(Blocks.MOSSY_COBBLESTONE)) {
                mossy++;
            }
            if (WeatheringProcessor.age(Blocks.GLASS_PANE.defaultBlockState(), 1, random).isAir()) {
                broken++;
            }
            helper.assertTrue(WeatheringProcessor.age(Blocks.STONE_BRICKS.defaultBlockState(), 0, random).is(Blocks.STONE_BRICKS),
                    "no weathering at intensity 0");
            helper.assertTrue(WeatheringProcessor.age(Blocks.OAK_PLANKS.defaultBlockState(), 1, random).is(Blocks.OAK_PLANKS),
                    "wood doesn't weather");
        }
        helper.assertValueEqual(mossy, 200, "full weathering mosses all cobblestone");
        helper.assertTrue(broken > 60 && broken < 140, "about half the windows break at full weathering, got " + broken);

        var weathering = new WeatheringProcessor(0.2F, 0.6F);
        BlockPos a = new BlockPos(100, 64, 100);
        for (int i = 0; i < 50; i++) {
            float w = weathering.intensity(i, a.offset(i * 16, 0, 0));
            helper.assertTrue(w >= 0.2F && w <= 0.6F, "intensity in range, got " + w);
        }
        helper.assertValueEqual(weathering.intensity(7, a), weathering.intensity(7, a), "same piece, same intensity");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void emptyChestsGetLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        CompoundTag full = new CompoundTag();
        ListTag items = new ListTag();
        CompoundTag item = new CompoundTag();
        item.putString("id", "minecraft:diamond");
        items.add(item);
        full.put("Items", items);
        List<StructureBlockInfo> placed = new ChestLootProcessor(RUINS).finalizeProcessing(level, at, at, List.of(), List.of(
                new StructureBlockInfo(at, Blocks.CHEST.defaultBlockState(), new CompoundTag()),
                new StructureBlockInfo(at.above(), Blocks.BARREL.defaultBlockState(), full),
                info(at.east(), Blocks.STONE)), new StructurePlaceSettings());
        helper.assertValueEqual(placed.get(0).nbt().getString("LootTable"), "bobquest:chests/ruins", "empty chest gets the loot table");
        helper.assertFalse(placed.get(1).nbt().contains("LootTable"), "a filled barrel stays as built");
        helper.assertTrue(placed.get(2).nbt() == null, "other blocks untouched");
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void watchtowerPlacesWithLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate template = level.getStructureManager().getOrCreate(Bobquest.id("ruined_watchtower"));
        helper.assertValueEqual(template.getSize().getY(), 8, "watchtower height");
        StructureProcessorList processors = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
                .getOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, Bobquest.id("ruined_watchtower")));
        StructurePlaceSettings settings = new StructurePlaceSettings();
        processors.list().forEach(settings::addProcessor);
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1));
        template.placeInWorld(level, origin, origin, settings, level.getRandom(), 2);
        BlockPos chestPos = new BlockPos(2, 8, 2);
        helper.assertBlockPresent(Blocks.CHEST, chestPos);
        var chest = (ChestBlockEntity) helper.getBlockEntity(chestPos);
        helper.assertValueEqual(chest.getLootTable(), RUINS, "chest has the ruins loot table");
        helper.assertFalse(helper.getBlockState(new BlockPos(2, 1, 2)).isAir(), "floor placed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void watchtowerGeneratesAndIsAPlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Structure structure = registry.getOrThrow(WATCHTOWER);
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        StructureStart start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(),
                level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(),
                new ChunkPos(helper.absolutePos(BlockPos.ZERO)), 0, level, biome -> true);
        helper.assertTrue(start.isValid(), "watchtower generates");
        helper.assertValueEqual(start.getPieces().size(), 1, "one piece");
        helper.assertTrue(registry.getHolderOrThrow(WATCHTOWER).is(Discovery.DISCOVERABLE), "watchtower is a discoverable place");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void watchtowerChestsHoldCoins(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        StringBuilder values = new StringBuilder();
        int lowest = Integer.MAX_VALUE;
        for (long seed = 1; seed <= 20; seed++) {
            helper.setBlock(pos, Blocks.AIR);
            helper.setBlock(pos, Blocks.CHEST);
            var chest = (ChestBlockEntity) helper.getBlockEntity(pos);
            chest.setLootTable(RUINS, seed * 7919);
            chest.unpackLootTable(null);
            int value = 0;
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                value += dev.bobquest.economy.Coins.value(chest.getItem(slot));
            }
            values.append(value).append(' ');
            lowest = Math.min(lowest, value);
        }
        helper.assertTrue(lowest >= 4, "every watchtower chest holds 4+ copper of coins, got " + values);
        helper.succeed();
    }

    @GameTest(template = "empty_huge")
    public static void tavernHasASpawnInside(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos spawn = dev.bobquest.structure.StarterTavern.place(helper.getLevel(), origin);
        helper.assertValueEqual(spawn, origin.offset(4, 1, 6), "spawn at the data marker");
        helper.assertTrue(helper.getLevel().getBlockState(spawn).isAir(), "the marker isn't placed");
        helper.assertTrue(helper.getLevel().getBlockState(spawn.above()).isAir(), "room to stand");
        helper.assertFalse(helper.getLevel().getBlockState(spawn.below()).isAir(), "a floor to stand on");
        var chest = (ChestBlockEntity) helper.getLevel().getBlockEntity(origin.offset(3, 1, 9));
        helper.assertTrue(chest != null, "starter chest placed");
        helper.assertValueEqual(chest.getLootTable(), ResourceKey.create(Registries.LOOT_TABLE, Bobquest.id("chests/starter_tavern")),
                "starter chest loot");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void newPlayersStartInTheTavern(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spawn = helper.absolutePos(new BlockPos(1, 1, 1));
        dev.bobquest.structure.StarterTavern.setSpawn(level, spawn);
        try {
            var player = helper.makeMockServerPlayerInLevel();
            helper.assertValueEqual(player.blockPosition(), spawn, "joined inside the tavern");
            helper.assertFalse(dev.bobquest.structure.StarterTavern.welcome(player), "only on the first visit");
        } finally {
            dev.bobquest.structure.StarterTavern.setSpawn(level, null);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_tavern")
    public static void tavernIsBuiltOnTheGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos site = helper.absolutePos(new BlockPos(8, 0, 9));
        // A tree trunk right where the tavern goes.
        level.setBlockAndUpdate(site, Blocks.OAK_LOG.defaultBlockState());
        level.setBlockAndUpdate(site.above(), Blocks.OAK_LOG.defaultBlockState());
        BlockPos spawn = dev.bobquest.structure.StarterTavern.buildAt(level, site, site.getY() + 5); // below the test's barrier ceiling
        helper.assertFalse(level.getBlockState(spawn.below()).isAir(), "floor under the spawn");
        helper.assertTrue(level.getBlockState(spawn).isAir() && level.getBlockState(spawn.above()).isAir(), "room to stand");
        helper.assertValueEqual(spawn.getY(), site.getY(), "built at ground level, not on the tree");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void hamletGrowsStreetsAndHouses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ResourceKey<Structure> hamlet = ResourceKey.create(Registries.STRUCTURE, Bobquest.id("hamlet"));
        Structure structure = registry.getOrThrow(hamlet);
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        ChunkPos here = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        int mostPieces = 0, houses = 0, streets = 0;
        for (int i = 0; i < 6; i++) {
            StructureStart start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(),
                    level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(),
                    new ChunkPos(here.x + i * 16, here.z), 0, level, biome -> true);
            helper.assertTrue(start.isValid(), "hamlet generates");
            mostPieces = Math.max(mostPieces, start.getPieces().size());
            for (var piece : start.getPieces()) {
                String element = ((net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece) piece).getElement().toString();
                if (element.contains("hamlet/house")) houses++;
                if (element.contains("hamlet/street")) streets++;
            }
        }
        helper.assertTrue(mostPieces >= 8, "a hamlet has a square, streets and buildings, most pieces " + mostPieces);
        helper.assertTrue(houses > 0 && streets > 0, "hamlets have houses (" + houses + ") and streets (" + streets + ")");
        helper.assertTrue(registry.getHolderOrThrow(hamlet).is(Discovery.DISCOVERABLE), "hamlets are discoverable places");
        helper.succeed();
    }

    private static StructureBlockInfo info(BlockPos pos, net.minecraft.world.level.block.Block block) {
        return new StructureBlockInfo(pos, block.defaultBlockState(), null);
    }
}
